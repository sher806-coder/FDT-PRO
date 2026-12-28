package com.example.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class ParsedVoiceReading(
    val wetDensity: Double? = null,
    val moistureContentPct: Double? = null,
    val dryDensity: Double? = null,
    val mdd: Double? = null,
    val rawTranscript: String = ""
) {
    val hasAnyValue: Boolean
        get() = wetDensity != null || moistureContentPct != null || dryDensity != null || mdd != null
}

/**
 * Pure helpers for rapid field workflows: chainage auto-increment and spoken reading parsing.
 */
object FieldWorkflowHelpers {

    private val PLUS_CHAINAGE_REGEX = Regex("""(\d+)\+(\d+(?:\.\d+)?)""")
    private val NUMERIC_SUFFIX_REGEX = Regex("""(\d+(?:\.\d+)?)\s*m?\b""", RegexOption.IGNORE_CASE)

    /**
     * Increments a road chainage string (e.g. "0+100" -> "0+125", "Ch 1+980 CL" -> "Ch 2+005 CL").
     * Falls back cleanly if no numeric chainage token is found.
     */
    fun incrementChainage(raw: String, stepMeters: Double = 25.0): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val plusMatch = PLUS_CHAINAGE_REGEX.find(trimmed)
        if (plusMatch != null) {
            val km = plusMatch.groupValues[1].toLongOrNull() ?: return trimmed
            val meters = plusMatch.groupValues[2].toDoubleOrNull() ?: return trimmed
            val totalMeters = (km * 1000.0 + meters + stepMeters).coerceAtLeast(0.0)
            val newKm = (totalMeters / 1000.0).toLong()
            val rem = totalMeters - newKm * 1000.0
            val formattedRem = if (abs(rem - rem.roundToLong()) < 0.001) {
                String.format(Locale.US, "%03d", rem.roundToLong())
            } else {
                String.format(Locale.US, "%05.1f", rem)
            }
            val replacement = "$newKm+$formattedRem"
            return trimmed.replaceRange(plusMatch.range, replacement)
        }

        val numMatch = NUMERIC_SUFFIX_REGEX.find(trimmed)
        if (numMatch != null) {
            val valueGroup = numMatch.groups[1] ?: return trimmed
            val value = valueGroup.value.toDoubleOrNull() ?: return trimmed
            val updated = (value + stepMeters).coerceAtLeast(0.0)
            val replacement = if (abs(updated - updated.roundToLong()) < 0.001) {
                updated.roundToLong().toString()
            } else {
                String.format(Locale.US, "%.1f", updated)
            }
            return trimmed.replaceRange(valueGroup.range, replacement)
        }

        return trimmed
    }

    /**
     * Parses spoken phrases such as:
     * - "wet 2.28 moisture 7.5"
     * - "wet density 2.310 water 6.4 mdd 2.20"
     * - "dry 2.12 moisture 8.1"
     * - "2.28 7.5" (first number treated as wet density, second as moisture %)
     */
    fun parseVoiceDensityReading(transcript: String): ParsedVoiceReading {
        val cleaned = normalizeSpokenNumbers(transcript.lowercase(Locale.US))
            .replace("%", " ")
            .replace("percent", " ")
            .replace(",", " ")
            .replace(";", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (cleaned.isEmpty()) return ParsedVoiceReading(rawTranscript = transcript)

        fun findAfter(vararg keywords: String): Double? {
            for (kw in keywords) {
                val pattern = Regex("""\b$kw(?:\s+density|\s+content)?\s*(?:is|of|at|:|=)?\s*(\d+(?:\.\d+)?)""")
                val match = pattern.find(cleaned)
                if (match != null) {
                    val v = match.groupValues[1].toDoubleOrNull()
                    if (v != null && v.isFinite()) return v
                }
            }
            return null
        }

        var wet = findAfter("wet")
        var moist = findAfter("moisture", "moist", "water", "wc", "mc")
        var dry = findAfter("dry", "fdd")
        val mdd = findAfter("mdd", "proctor")

        if (wet == null && moist == null && dry == null && mdd == null) {
            val allNums = Regex("""\d+(?:\.\d+)?""").findAll(cleaned)
                .mapNotNull { it.value.toDoubleOrNull() }
                .filter { it.isFinite() }
                .toList()
            if (allNums.isNotEmpty()) {
                val first = allNums[0]
                if (first in 1.0..3.5) {
                    wet = first
                    if (allNums.size >= 2 && allNums[1] in 0.0..50.0) {
                        moist = allNums[1]
                    }
                } else if (first in 0.0..50.0) {
                    moist = first
                }
            }
        }

        return ParsedVoiceReading(
            wetDensity = wet?.takeIf { it in 0.8..3.8 },
            moistureContentPct = moist?.takeIf { it in 0.0..60.0 },
            dryDensity = dry?.takeIf { it in 0.8..3.5 },
            mdd = mdd?.takeIf { it in 0.8..3.5 },
            rawTranscript = transcript
        )
    }

    private fun normalizeSpokenNumbers(input: String): String {
        val wordDigits = mapOf(
            "zero" to "0", "oh" to "0",
            "one" to "1", "two" to "2", "three" to "3",
            "four" to "4", "five" to "5", "six" to "6",
            "seven" to "7", "eight" to "8", "nine" to "9"
        )
        var s = input.replace(Regex("""\bpoint\b"""), ".")
        wordDigits.forEach { (w, d) ->
            s = s.replace(Regex("""\b$w\b"""), d)
        }
        // Join digit sequences separated by a spoken decimal point like "2 . 2 8" -> "2.28"
        s = s.replace(Regex("""(\d)\s*\.\s*(\d)"""), "$1.$2")
        s = s.replace(Regex("""(\d+\.\d)\s+(\d)(?!\.\d)"""), "$1$2")
        s = s.replace(Regex("""(\d+\.\d{2})\s+(\d)(?!\.\d)"""), "$1$2")
        return s
    }
}
