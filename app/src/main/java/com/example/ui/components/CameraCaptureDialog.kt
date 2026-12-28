package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Slider
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.model.AttachmentKind
import com.example.model.SitePhotoAttachment
import com.example.ui.theme.DeepTestContainer
import com.example.ui.theme.DeepTestIndigo
import com.example.ui.theme.ManualAmber
import com.example.ui.theme.ManualAmberContainer
import com.example.ui.theme.Navy800
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.roundToInt

object SitePhotoUtils {
    private const val MAX_DIMENSION_PX = 640
    private const val NOTE_SKETCH_MAX_DIMENSION_PX = 1024
    private const val JPEG_QUALITY = 68
    private const val NOTE_SKETCH_JPEG_QUALITY = 76
    const val MAX_DATA_URI_LENGTH = 142_000

    /**
     * Boosts contrast & reduces background paper glare so handwritten ink/pencil notes and
     * technical sketches remain sharp and readable in PDF reports and previews.
     */
    fun enhanceInkContrast(source: Bitmap): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val contrast = 1.45f
        val translate = (-0.5f * contrast + 0.5f) * 255f + 12f
        val matrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    fun encodeBitmapToDataUri(
        bitmap: Bitmap,
        rotationDegrees: Int = 0,
        maxDimensionPx: Int = MAX_DIMENSION_PX,
        initialQuality: Int = JPEG_QUALITY,
        enhanceContrast: Boolean = false
    ): String {
        val rotated = if (rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } else {
            bitmap
        }

        val processed = if (enhanceContrast) enhanceInkContrast(rotated) else rotated

        var targetMaxDim = maxDimensionPx.coerceAtLeast(320)
        var currentQuality = initialQuality.coerceIn(30, 92)

        while (true) {
            val maxSide = max(processed.width, processed.height)
            val scaled = if (maxSide > targetMaxDim) {
                val scale = targetMaxDim.toFloat() / maxSide.toFloat()
                val targetW = (processed.width * scale).roundToInt().coerceAtLeast(1)
                val targetH = (processed.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(processed, targetW, targetH, true)
            } else {
                processed
            }

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, currentQuality, out)
            val uri = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)

            if (scaled !== processed && scaled !== rotated && scaled !== bitmap) {
                scaled.recycle()
            }

            if (uri.length <= MAX_DATA_URI_LENGTH || (currentQuality <= 36 && targetMaxDim <= 480)) {
                if (processed !== rotated && processed !== bitmap) processed.recycle()
                if (rotated !== bitmap) rotated.recycle()
                return uri
            }

            if (currentQuality > 44) {
                currentQuality -= 10
            } else {
                targetMaxDim = (targetMaxDim * 0.78f).roundToInt().coerceAtLeast(480)
                currentQuality = 60
            }
        }
    }

    fun cropRotateEnhanceBitmap(
        source: Bitmap,
        rotationDegrees: Int = 0,
        cropInsetPct: Float = 0f,
        enhanceContrast: Boolean = false
    ): Bitmap {
        val normRot = ((rotationDegrees % 360) + 360) % 360
        val rotated = if (normRot != 0) {
            val matrix = Matrix().apply { postRotate(normRot.toFloat()) }
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } else {
            source
        }
        val pct = cropInsetPct.coerceIn(0f, 0.25f)
        val cropped = if (pct > 0.005f && rotated.width > 40 && rotated.height > 40) {
            val dx = (rotated.width * pct).roundToInt().coerceAtMost(rotated.width / 3)
            val dy = (rotated.height * pct).roundToInt().coerceAtMost(rotated.height / 3)
            val cw = (rotated.width - dx * 2).coerceAtLeast(20)
            val ch = (rotated.height - dy * 2).coerceAtLeast(20)
            Bitmap.createBitmap(rotated, dx, dy, cw, ch)
        } else {
            rotated
        }
        val finalBmp = if (enhanceContrast) enhanceInkContrast(cropped) else cropped
        if (cropped !== rotated && cropped !== finalBmp) cropped.recycle()
        if (rotated !== source && rotated !== cropped && rotated !== finalBmp) rotated.recycle()
        return finalBmp
    }

    fun encodeLogoBitmapToDataUri(source: Bitmap): String {
        val targetMax = 420
        val maxSide = max(source.width, source.height).coerceAtLeast(1)
        val scaled = if (maxSide > targetMax) {
            val scale = targetMax.toFloat() / maxSide.toFloat()
            Bitmap.createScaledBitmap(
                source,
                (source.width * scale).roundToInt().coerceAtLeast(1),
                (source.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            source
        }
        val pngOut = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 100, pngOut)
        val pngUri = "data:image/png;base64," + Base64.encodeToString(pngOut.toByteArray(), Base64.NO_WRAP)
        if (pngUri.length <= MAX_DATA_URI_LENGTH) {
            if (scaled !== source) scaled.recycle()
            return pngUri
        }
        val flat = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flat)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(scaled, 0f, 0f, null)
        if (scaled !== source) scaled.recycle()
        return encodeBitmapToDataUri(flat, rotationDegrees = 0, maxDimensionPx = 420, initialQuality = 88).also {
            flat.recycle()
        }
    }

    fun decodeUriToBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }.getOrNull()

    fun compressUriToDataUri(
        context: Context,
        uri: Uri,
        kind: AttachmentKind = AttachmentKind.SITE_PHOTO,
        enhanceContrast: Boolean = false
    ): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val decoded = BitmapFactory.decodeStream(stream) ?: return@use null
            val maxDim = if (kind == AttachmentKind.SITE_PHOTO) MAX_DIMENSION_PX else NOTE_SKETCH_MAX_DIMENSION_PX
            val quality = if (kind == AttachmentKind.SITE_PHOTO) JPEG_QUALITY else NOTE_SKETCH_JPEG_QUALITY
            encodeBitmapToDataUri(
                bitmap = decoded,
                rotationDegrees = 0,
                maxDimensionPx = maxDim,
                initialQuality = quality,
                enhanceContrast = enhanceContrast
            ).also { decoded.recycle() }
        }
    }.getOrNull()

    fun renderPdfFirstPageToDataUri(
        context: Context,
        uri: Uri,
        enhanceContrast: Boolean = false
    ): String? = runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount <= 0) return@use null
                renderer.openPage(0).use { page ->
                    val width = (page.width * 1.4f).roundToInt().coerceIn(720, 1200)
                    val height = (page.height * 1.4f).roundToInt().coerceIn(720, 1600)
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    encodeBitmapToDataUri(
                        bitmap = bmp,
                        rotationDegrees = 0,
                        maxDimensionPx = NOTE_SKETCH_MAX_DIMENSION_PX,
                        initialQuality = NOTE_SKETCH_JPEG_QUALITY,
                        enhanceContrast = enhanceContrast
                    ).also { bmp.recycle() }
                }
            }
        }
    }.getOrNull()

    data class EncodedAttachmentFile(
        val dataUri: String,
        val fileName: String,
        val mimeType: String
    )

    fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    return cursor.getString(idx) ?: "document"
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "document"
    }

    /**
     * Encodes a picked PDF or image URI for storage inside a [SitePhotoAttachment].
     * Compact PDFs (<= 105 KB) are preserved as `data:application/pdf;base64,...` so full multi-page
     * preview and original PDF download work natively; larger PDFs fall back to a high-clarity page-1
     * JPEG rendering while retaining the original PDF filename.
     */
    fun encodePickedFileForAttachment(
        context: Context,
        uri: Uri,
        mimeType: String? = null,
        kind: AttachmentKind = AttachmentKind.LAB_REPORT,
        enhanceContrast: Boolean = false
    ): EncodedAttachmentFile? {
        val fileName = resolveDisplayName(context, uri)
        val detectedMime = mimeType?.takeIf { it.isNotBlank() }
            ?: context.contentResolver.getType(uri)
            ?: if (fileName.endsWith(".pdf", ignoreCase = true)) "application/pdf" else "image/jpeg"
        val isPdf = detectedMime.contains("pdf", ignoreCase = true) || fileName.endsWith(".pdf", ignoreCase = true)

        if (isPdf) {
            val rawBytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (rawBytes != null && rawBytes.isNotEmpty() && rawBytes.size <= 105_000) {
                val dataUri = "data:application/pdf;base64," + Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                return EncodedAttachmentFile(
                    dataUri = dataUri,
                    fileName = if (fileName.endsWith(".pdf", true)) fileName else "$fileName.pdf",
                    mimeType = "application/pdf"
                )
            }
            val page1Uri = renderPdfFirstPageToDataUri(context, uri, enhanceContrast = enhanceContrast)
                ?: return null
            return EncodedAttachmentFile(
                dataUri = page1Uri,
                fileName = fileName,
                mimeType = "application/pdf"
            )
        }

        val imgUri = compressUriToDataUri(context, uri, kind = kind, enhanceContrast = enhanceContrast) ?: return null
        return EncodedAttachmentFile(
            dataUri = imgUri,
            fileName = fileName,
            mimeType = detectedMime
        )
    }
}

@Composable
fun CameraCaptureDialog(
    initialKind: AttachmentKind = AttachmentKind.SITE_PHOTO,
    allowKindSelection: Boolean = true,
    targetRecordLabel: String? = null,
    onDismiss: () -> Unit,
    onPhotoCaptured: (dataUri: String, caption: String, kind: AttachmentKind) -> Unit,
    onPickFromGallery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var selectedKind by remember(initialKind) { mutableStateOf(initialKind) }
    var showAlignmentGrid by remember(initialKind) {
        mutableStateOf(initialKind != AttachmentKind.SITE_PHOTO)
    }
    var enhanceInk by remember(initialKind) {
        mutableStateOf(initialKind != AttachmentKind.SITE_PHOTO)
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var caption by remember { mutableStateOf("") }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
        }
    }

    DisposableEffect(hasPermission, lensFacing, lifecycleOwner) {
        if (!hasPermission) {
            return@DisposableEffect onDispose {}
        }
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        cameraProviderFuture.addListener(
            {
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = CameraSelector.Builder()
                        .requireLensFacing(lensFacing)
                        .build()
                    cameraProvider.unbindAll()
                    val camera = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                    boundCamera = camera
                    hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                    if (!hasFlashUnit) torchEnabled = false
                    cameraError = null
                } catch (e: Exception) {
                    cameraError = e.localizedMessage ?: "Unable to initialize camera preview."
                }
            },
            mainExecutor
        )

        onDispose {
            boundCamera = null
            if (cameraProviderFuture.isDone) {
                runCatching { cameraProviderFuture.get().unbindAll() }
            }
        }
    }

    var capturedRawBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var reviewRotation by remember { mutableIntStateOf(0) }
    var reviewCropPct by remember { mutableFloatStateOf(0f) }
    var stampGpsWatermark by remember { mutableStateOf(true) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Gracefully continue; PhotoWatermarkHelper falls back to timestamp-only if denied */ }

    val previewDisplayBitmap = remember(capturedRawBitmap, reviewRotation, reviewCropPct, enhanceInk) {
        capturedRawBitmap?.let { src ->
            SitePhotoUtils.cropRotateEnhanceBitmap(
                source = src,
                rotationDegrees = reviewRotation,
                cropInsetPct = reviewCropPct,
                enhanceContrast = enhanceInk
            )
        }
    }

    val headerTitle = when (selectedKind) {
        AttachmentKind.SITE_PHOTO -> "Site QA/QC Photo"
        AttachmentKind.HANDWRITTEN_NOTE -> "Handwritten Field Note"
        AttachmentKind.TECHNICAL_SKETCH -> "Technical Field Sketch"
        AttachmentKind.WIR_FORM -> "Scan WIR / Request Form"
        AttachmentKind.LAB_REPORT -> "Scan Laboratory Report"
        AttachmentKind.ORIGINAL_LAB_SCAN -> "Scan Original Signed Lab Report"
    }

    val quickCaptions = remember(selectedKind) {
        when (selectedKind) {
            AttachmentKind.SITE_PHOTO -> listOf("Sand Cone Test", "Layer Surface", "Roller Compaction", "Test Pit")
            AttachmentKind.HANDWRITTEN_NOTE -> listOf("Field Note", "Moisture Calc", "Inspector Remarks", "Offset Log")
            AttachmentKind.TECHNICAL_SKETCH -> listOf("Layer Sketch", "Chainage Offset", "Trench Section", "Embankment Lift")
            AttachmentKind.WIR_FORM -> listOf("WIR Request Form", "ITR Sheet", "Signed WIR Page")
            AttachmentKind.LAB_REPORT -> listOf("Lab Density Report", "Proctor MDD Report", "Approved Lab Sheet")
            AttachmentKind.ORIGINAL_LAB_SCAN -> listOf("Original Signed Lab Report", "Stamped Hard Copy", "Lab Original Page")
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Navy800)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = targetRecordLabel ?: "CameraX QA/QC Documentation",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite.copy(alpha = 0.85f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasPermission && cameraError == null) {
                            if (hasFlashUnit) {
                                IconButton(
                                    onClick = {
                                        val next = !torchEnabled
                                        torchEnabled = next
                                        boundCamera?.cameraControl?.enableTorch(next)
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("camerax_torch_btn")
                                ) {
                                    Icon(
                                        imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                        contentDescription = if (torchEnabled) "Turn off flash torch" else "Turn on flash torch",
                                        tint = PureWhite
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showAlignmentGrid = !showAlignmentGrid },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("camerax_grid_btn")
                            ) {
                                Icon(
                                    imageVector = if (showAlignmentGrid) Icons.Default.GridOn else Icons.Default.GridOff,
                                    contentDescription = "Toggle document framing grid",
                                    tint = PureWhite
                                )
                            }
                            IconButton(
                                onClick = {
                                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                        CameraSelector.LENS_FACING_FRONT
                                    } else {
                                        CameraSelector.LENS_FACING_BACK
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("camerax_switch_lens_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cameraswitch,
                                    contentDescription = "Switch camera lens",
                                    tint = PureWhite
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("camerax_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close camera",
                                tint = PureWhite
                            )
                        }
                    }
                }

                // Capture Kind Selector
                if (allowKindSelection) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AttachmentKind.entries.forEach { kind ->
                            val icon = when (kind) {
                                AttachmentKind.SITE_PHOTO -> Icons.Default.PhotoCamera
                                AttachmentKind.HANDWRITTEN_NOTE -> Icons.Default.EditNote
                                AttachmentKind.TECHNICAL_SKETCH -> Icons.Default.Draw
                                AttachmentKind.WIR_FORM -> Icons.Default.Description
                                AttachmentKind.LAB_REPORT -> Icons.Default.Science
                                AttachmentKind.ORIGINAL_LAB_SCAN -> Icons.Default.Verified
                            }
                            FilterChip(
                                selected = selectedKind == kind,
                                onClick = {
                                    selectedKind = kind
                                    if (kind != AttachmentKind.SITE_PHOTO) {
                                        showAlignmentGrid = true
                                        enhanceInk = true
                                    } else {
                                        enhanceInk = false
                                    }
                                },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(kind.badgeLabel) },
                                modifier = Modifier.testTag("camerax_kind_${kind.name}")
                            )
                        }
                        FilterChip(
                            selected = enhanceInk,
                            onClick = { enhanceInk = !enhanceInk },
                            leadingIcon = {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Enhance Ink") },
                            modifier = Modifier.testTag("camerax_enhance_ink_chip")
                        )
                    }
                }

                // Preview or permission/fallback state
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        !hasPermission -> {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Camera permission is needed to capture site photos, handwritten notes, and technical sketches.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite
                                )
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Grant Camera Permission")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onPickFromGallery()
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Choose from Photo Picker")
                                }
                            }
                        }

                        cameraError != null -> {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = cameraError ?: "Camera unavailable",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite
                                )
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onPickFromGallery()
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pick Existing Image")
                                }
                            }
                        }

                        previewDisplayBitmap != null -> {
                            Image(
                                bitmap = previewDisplayBitmap.asImageBitmap(),
                                contentDescription = "Captured document crop and enhance preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp)
                            )
                        }

                        else -> {
                            AndroidView(
                                factory = { previewView },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (showAlignmentGrid) {
                                DocumentFramingOverlay(selectedKind = selectedKind)
                            }
                        }
                    }
                }

                // Caption & Capture Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickCaptions.forEach { preset ->
                            SuggestionChip(
                                onClick = { caption = preset },
                                label = { Text(preset) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        label = {
                            Text(
                                when (selectedKind) {
                                    AttachmentKind.SITE_PHOTO -> "Photo Caption (e.g., Sand cone test, lift surface)"
                                    AttachmentKind.HANDWRITTEN_NOTE -> "Field Note Title (e.g., Site moisture & compaction notes)"
                                    AttachmentKind.TECHNICAL_SKETCH -> "Sketch Title (e.g., Layer offset & chainage cross-section)"
                                    AttachmentKind.WIR_FORM -> "WIR Form Label (e.g., WIR-2025-0147)"
                                    AttachmentKind.LAB_REPORT -> "Lab Report Label (e.g., LAB-2025-1187)"
                                    AttachmentKind.ORIGINAL_LAB_SCAN -> "Original Signed Report Label (e.g., Signed Original LAB-01)"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("camerax_caption_input")
                    )

                    if (capturedRawBitmap != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { reviewRotation = (reviewRotation + 270) % 360 },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.RotateLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("-90°")
                                }
                                OutlinedButton(
                                    onClick = { reviewRotation = (reviewRotation + 90) % 360 },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Default.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("+90°")
                                }
                                FilterChip(
                                    selected = enhanceInk,
                                    onClick = { enhanceInk = !enhanceInk },
                                    leadingIcon = {
                                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("Enhance Ink") }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Crop ${(reviewCropPct * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.width(8.dp))
                                Slider(
                                    value = reviewCropPct,
                                    onValueChange = { reviewCropPct = it },
                                    valueRange = 0f..0.22f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (selectedKind == AttachmentKind.SITE_PHOTO) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = stampGpsWatermark,
                                        onClick = {
                                            val next = !stampGpsWatermark
                                            stampGpsWatermark = next
                                            if (next && !PhotoWatermarkHelper.hasLocationPermission(context)) {
                                                locationPermissionLauncher.launch(
                                                    arrayOf(
                                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                                        Manifest.permission.ACCESS_FINE_LOCATION
                                                    )
                                                )
                                            }
                                        },
                                        label = { Text("Stamp Date/Time & GPS") },
                                        modifier = Modifier.testTag("camerax_watermark_chip")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        capturedRawBitmap = null
                                        reviewRotation = 0
                                        reviewCropPct = 0f
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retake")
                                }
                                Button(
                                    onClick = {
                                        val baseBmp = previewDisplayBitmap ?: capturedRawBitmap ?: return@Button
                                        val kindAtSave = selectedKind
                                        val finalBmp = if (kindAtSave == AttachmentKind.SITE_PHOTO && stampGpsWatermark) {
                                            PhotoWatermarkHelper.applyWatermark(
                                                source = baseBmp,
                                                context = context,
                                                referenceLabel = targetRecordLabel,
                                                includeGps = true
                                            )
                                        } else {
                                            baseBmp
                                        }
                                        val maxDim = if (kindAtSave == AttachmentKind.SITE_PHOTO) 640 else 1024
                                        val quality = if (kindAtSave == AttachmentKind.SITE_PHOTO) 68 else 78
                                        val dataUri = SitePhotoUtils.encodeBitmapToDataUri(
                                            bitmap = finalBmp,
                                            rotationDegrees = 0,
                                            maxDimensionPx = maxDim,
                                            initialQuality = quality,
                                            enhanceContrast = false
                                        )
                                        if (finalBmp !== baseBmp) finalBmp.recycle()
                                        val resolvedCaption = caption.trim().ifBlank { kindAtSave.badgeLabel }
                                        onPhotoCaptured(dataUri, resolvedCaption, kindAtSave)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("camerax_confirm_capture_btn")
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Use Image")
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onPickFromGallery()
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("camerax_gallery_fallback_btn")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Gallery")
                            }

                            Button(
                                onClick = {
                                    if (isCapturing || !hasPermission || cameraError != null) return@Button
                                    isCapturing = true
                                    val mainExecutor = ContextCompat.getMainExecutor(context)
                                    imageCapture.takePicture(
                                        cameraExecutor,
                                        object : ImageCapture.OnImageCapturedCallback() {
                                            override fun onCaptureSuccess(image: ImageProxy) {
                                                val rotatedBmp = try {
                                                    val raw = image.toBitmap()
                                                    SitePhotoUtils.cropRotateEnhanceBitmap(
                                                        source = raw,
                                                        rotationDegrees = image.imageInfo.rotationDegrees,
                                                        cropInsetPct = 0f,
                                                        enhanceContrast = false
                                                    )
                                                } finally {
                                                    image.close()
                                                }
                                                mainExecutor.execute {
                                                    isCapturing = false
                                                    reviewRotation = 0
                                                    reviewCropPct = 0f
                                                    capturedRawBitmap = rotatedBmp
                                                }
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                mainExecutor.execute {
                                                    isCapturing = false
                                                    cameraError = exception.localizedMessage ?: "Capture failed."
                                                }
                                            }
                                        }
                                    )
                                },
                                enabled = hasPermission && cameraError == null && !isCapturing,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("camerax_capture_btn")
                            ) {
                                if (isCapturing) {
                                    CircularProgressIndicator(
                                        color = PureWhite,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Capturing...")
                                } else {
                                    Icon(Icons.Default.PhotoCamera, contentDescription = "Capture")
                                    Spacer(Modifier.width(8.dp))
                                    Text("Capture ${selectedKind.badgeLabel}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentFramingOverlay(selectedKind: AttachmentKind) {
    ComposeCanvas(modifier = Modifier.fillMaxSize()) {
        val padX = size.width * 0.08f
        val padY = size.height * 0.08f
        val boxW = size.width - padX * 2f
        val boxH = size.height - padY * 2f

        // Document frame outline
        drawRect(
            color = PureWhite.copy(alpha = 0.55f),
            topLeft = Offset(padX, padY),
            size = Size(boxW, boxH),
            style = Stroke(width = 2.5f)
        )

        // Subtle alignment grid lines for handwritten notes & technical sketches
        val divisions = if (selectedKind == AttachmentKind.TECHNICAL_SKETCH) 4 else 3
        for (i in 1 until divisions) {
            val gx = padX + boxW * (i.toFloat() / divisions)
            val gy = padY + boxH * (i.toFloat() / divisions)
            drawLine(
                color = PureWhite.copy(alpha = 0.28f),
                start = Offset(gx, padY),
                end = Offset(gx, padY + boxH),
                strokeWidth = 1.5f
            )
            drawLine(
                color = PureWhite.copy(alpha = 0.28f),
                start = Offset(padX, gy),
                end = Offset(padX + boxW, gy),
                strokeWidth = 1.5f
            )
        }
    }
}

@Composable
fun AttachmentPreviewDialog(
    attachment: SitePhotoAttachment,
    recordRef: String? = null,
    onDownloadCopy: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val kind = attachment.attachmentKindEnum
    val (bg, fg) = when (kind) {
        AttachmentKind.SITE_PHOTO -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        AttachmentKind.HANDWRITTEN_NOTE -> ManualAmberContainer to ManualAmber
        AttachmentKind.TECHNICAL_SKETCH -> DeepTestContainer to DeepTestIndigo
        AttachmentKind.WIR_FORM -> PrimaryBlueContainer to PrimaryBlue
        AttachmentKind.LAB_REPORT -> PassGreenContainer to PassGreen
        AttachmentKind.ORIGINAL_LAB_SCAN -> PassGreenContainer to PassGreen
    }

    val isPdfStream = attachment.dataUri.startsWith("data:application/pdf", ignoreCase = true)
    var pdfPageIdx by remember(attachment.photoId) { mutableIntStateOf(0) }
    var pdfPageCount by remember(attachment.photoId) { mutableIntStateOf(0) }
    var pdfBitmap by remember(attachment.photoId) { mutableStateOf<Bitmap?>(null) }

    DisposableEffect(attachment.photoId, isPdfStream, pdfPageIdx) {
        if (!isPdfStream) {
            pdfBitmap = null
            pdfPageCount = 0
            return@DisposableEffect onDispose {}
        }
        var tempFile: File? = null
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        runCatching {
            val b64 = attachment.dataUri.substringAfter("base64,", "")
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            tempFile = File(context.cacheDir, "preview_${attachment.photoId}.pdf").apply {
                writeBytes(bytes)
            }
            pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd!!)
            val total = renderer!!.pageCount
            pdfPageCount = total
            if (total > 0) {
                val safeIdx = pdfPageIdx.coerceIn(0, total - 1)
                renderer!!.openPage(safeIdx).use { page ->
                    val w = (page.width * 2).coerceIn(720, 1600)
                    val h = (page.height * 2).coerceIn(900, 2200)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pdfBitmap = bmp
                }
            }
        }
        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            runCatching { tempFile?.delete() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Navy800)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attachment.caption.ifBlank { kind.label },
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        val metaLine = buildList {
                            if (!recordRef.isNullOrBlank()) add("FDT Ref: $recordRef")
                            if (attachment.fileName.isNotBlank()) add(attachment.fileName)
                        }.joinToString(" • ")
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite.copy(alpha = 0.8f)
                            )
                        }
                    }
                    if (onDownloadCopy != null) {
                        IconButton(
                            onClick = onDownloadCopy,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("preview_download_copy_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Download copy", tint = PureWhite)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close preview", tint = PureWhite)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    val activePdfBmp = pdfBitmap
                    if (isPdfStream && activePdfBmp != null) {
                        Image(
                            bitmap = activePdfBmp.asImageBitmap(),
                            contentDescription = "PDF page ${pdfPageIdx + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = attachment.dataUri,
                            contentDescription = attachment.caption.ifBlank { kind.label },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (isPdfStream && pdfPageCount > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (pdfPageIdx > 0) pdfPageIdx-- },
                            enabled = pdfPageIdx > 0,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = null)
                            Text("Prev")
                        }
                        Text(
                            text = "Page ${pdfPageIdx + 1} / $pdfPageCount",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = { if (pdfPageIdx < pdfPageCount - 1) pdfPageIdx++ },
                            enabled = pdfPageIdx < pdfPageCount - 1,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Next")
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = if (attachment.isPdf) "${kind.label} (PDF)" else kind.label,
                            color = fg,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${attachment.capturedByName.ifBlank { "Engineer" }} • ${attachment.capturedAtDisplay}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (onDownloadCopy != null) {
                            OutlinedButton(
                                onClick = onDownloadCopy,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageCropEnhanceDialog(
    sourceBitmap: Bitmap,
    title: String,
    isLogo: Boolean = false,
    defaultEnhanceContrast: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmDataUri: (String) -> Unit
) {
    var rotation by remember { mutableIntStateOf(0) }
    var cropPct by remember { mutableFloatStateOf(0f) }
    var enhance by remember(defaultEnhanceContrast) { mutableStateOf(defaultEnhanceContrast) }

    val editedBitmap = remember(sourceBitmap, rotation, cropPct, enhance) {
        SitePhotoUtils.cropRotateEnhanceBitmap(
            source = sourceBitmap,
            rotationDegrees = rotation,
            cropInsetPct = cropPct,
            enhanceContrast = enhance
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Navy800)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel", tint = PureWhite)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(if (isLogo) MaterialTheme.colorScheme.surfaceVariant else Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = editedBitmap.asImageBitmap(),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { rotation = (rotation + 270) % 360 },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.RotateLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("-90°")
                        }
                        OutlinedButton(
                            onClick = { rotation = (rotation + 90) % 360 },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+90°")
                        }
                        if (!isLogo) {
                            FilterChip(
                                selected = enhance,
                                onClick = { enhance = !enhance },
                                leadingIcon = {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Enhance Ink") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Crop ${(cropPct * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(8.dp))
                        Slider(
                            value = cropPct,
                            onValueChange = { cropPct = it },
                            valueRange = 0f..0.22f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val dataUri = if (isLogo) {
                                    SitePhotoUtils.encodeLogoBitmapToDataUri(editedBitmap)
                                } else {
                                    SitePhotoUtils.encodeBitmapToDataUri(
                                        bitmap = editedBitmap,
                                        rotationDegrees = 0,
                                        maxDimensionPx = 1024,
                                        initialQuality = 80,
                                        enhanceContrast = false
                                    )
                                }
                                onConfirmDataUri(dataUri)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("crop_enhance_confirm_btn")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}
