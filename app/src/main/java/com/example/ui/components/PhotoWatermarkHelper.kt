package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Stamps a crisp engineering timestamp, reference label, and optional GPS coordinates
 * onto the bottom edge of captured site photos without blocking capture if location is unavailable.
 */
object PhotoWatermarkHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun readBestLastKnownLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
            val providers = lm.getProviders(true)
            providers.mapNotNull { provider ->
                runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
            }.minByOrNull { loc ->
                // Prefer more accurate, recent fixes
                loc.accuracy.takeIf { it > 0f } ?: Float.MAX_VALUE
            }
        }.getOrNull()
    }

    fun applyWatermark(
        source: Bitmap,
        context: Context,
        referenceLabel: String? = null,
        includeGps: Boolean = true
    ): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)

        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val location = if (includeGps) readBestLastKnownLocation(context) else null
        val gpsText = location?.let {
            String.format(Locale.US, "GPS: %.5f, %.5f (±%.0fm)", it.latitude, it.longitude, it.accuracy)
        } ?: if (includeGps) "GPS: Not available" else ""

        val lines = buildList {
            val head = listOfNotNull(
                referenceLabel?.takeIf { it.isNotBlank() },
                timestamp
            ).joinToString("  •  ")
            add(head)
            if (gpsText.isNotBlank()) add(gpsText)
        }

        val scale = (w / 640f).coerceIn(0.65f, 3.0f)
        val fontPx = 15f * scale
        val padH = 12f * scale
        val padV = 8f * scale
        val lineGap = 4f * scale
        val stripH = padV * 2f + lines.size * fontPx + (lines.size - 1) * lineGap

        val bgPaint = Paint().apply {
            color = Color.argb(178, 13, 37, 63)
            style = Paint.Style.FILL
        }
        val accentPaint = Paint().apply {
            color = Color.rgb(29, 95, 167)
            style = Paint.Style.FILL
        }
        val textPaint = Paint().apply {
            color = Color.WHITE
            textSize = fontPx
            isAntiAlias = true
            typeface = Typeface.DEFAULT_BOLD
        }
        val subTextPaint = Paint(textPaint).apply {
            textSize = fontPx * 0.9f
            typeface = Typeface.DEFAULT
            color = Color.rgb(225, 236, 248)
        }

        val topY = (h - stripH).coerceAtLeast(0f)
        canvas.drawRect(RectF(0f, topY, w.toFloat(), h.toFloat()), bgPaint)
        canvas.drawRect(RectF(0f, topY, w.toFloat(), topY + 2.5f * scale), accentPaint)

        var cy = topY + padV + fontPx * 0.85f
        lines.forEachIndexed { idx, line ->
            val paint = if (idx == 0) textPaint else subTextPaint
            canvas.drawText(line, padH, cy, paint)
            cy += fontPx + lineGap
        }

        return output
    }
}
