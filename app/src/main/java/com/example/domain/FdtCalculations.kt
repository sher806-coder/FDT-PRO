package com.example.domain

import com.example.model.AttachmentKind
import com.example.model.ConsultantApprovalStatus
import com.example.model.DashboardMetrics
import com.example.model.DocumentControlStatus
import com.example.model.FdtAlertItem
import com.example.model.FdtAlertSeverity
import com.example.model.FdtAlertType
import com.example.model.FdtFilters
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtStatus
import com.example.model.FdtTestCategory
import com.example.model.FdtTestSpot
import com.example.model.FieldDensityTest
import com.example.model.LabReportStatus
import com.example.model.LocationStat
import com.example.model.MoistureDensityOutlier
import com.example.model.MonthlyTrendPoint
import com.example.model.OriginalHardCopyStatus
import com.example.model.OriginalPhysicalVisibilityStatus
import com.example.model.OriginalVerificationStatus
import com.example.model.OverallDocumentStatus
import com.example.model.PackageStat
import com.example.model.RegisterDocVisibilityFilter
import com.example.model.SitePhotoAttachment
import com.example.model.SoftCopyVisibilityStatus
import com.example.model.SpotTrendPoint
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

object FdtCalculations {

    /**
     * Field Dry Density (g/cc) = Wet Density / (1 + Moisture Content (%) / 100)
     */
    fun calculateDryDensity(wetDensity: Double?, moistureContentPct: Double?): Double? {
        if (wetDensity == null || moistureContentPct == null || wetDensity <= 0.0 || moistureContentPct < 0.0) {
            return null
        }
        val raw = wetDensity / (1.0 + moistureContentPct / 100.0)
        return (raw * 1000.0).roundToInt() / 1000.0
    }

    val DEFAULT_SOIL_TYPES = listOf(
        "Clayey Sand (SC)",
        "Silty Sand (SM)",
        "Well-Graded Gravel (GW)",
        "Poorly-Graded Sand (SP)",
        "Sandy Clay (CL)",
        "Granular Subbase",
        "Crushed Aggregate Base",
        "Select Embankment Fill",
        "Silty Clay (CL-ML)"
    )

    private val NON_SOIL_LAYER_LABELS = setOf(
        "embankment",
        "formation",
        "emb fdn",
        "subgrade",
        "backfilling",
        "back filling",
        "3rd",
        "5th",
        "5th final",
        "6th",
        "7th",
        "8th",
        "sb",
        "subbase",
        "road base",
        "wet mix road base"
    )

    /**
     * Returns only soil-type classification options for Layer Reference & Soil Type pickers,
     * excluding non-soil lift/structural layer names like "Embankment", "Formation", "5th Final".
     */
    fun filterSoilTypeOptions(
        projectLayerOptions: List<String> = emptyList(),
        extraSoilType: String? = null
    ): List<String> {
        val extra = extraSoilType?.trim()?.takeIf { it.isNotBlank() }
        val soilFromProject = projectLayerOptions
            .map { it.trim() }
            .filter { it.isNotBlank() && !NON_SOIL_LAYER_LABELS.contains(it.lowercase()) }
        return (DEFAULT_SOIL_TYPES + soilFromProject + listOfNotNull(extra))
            .distinctBy { it.lowercase() }
    }

    /**
     * Helper function to calculate percentage of compaction from field dry density
     * versus laboratory Maximum Dry Density (MDD):
     *   Compaction (%) = (fieldDensity / labMaxDensity) * 100
     * Returns null when either input is missing, non-finite, or <= 0.
     */
    fun calculateCompactionPercentage(
        fieldDensity: Double?,
        labMaxDensity: Double?
    ): Double? {
        if (fieldDensity == null || labMaxDensity == null ||
            fieldDensity.isNaN() || labMaxDensity.isNaN() ||
            fieldDensity.isInfinite() || labMaxDensity.isInfinite() ||
            fieldDensity <= 0.0 || labMaxDensity <= 0.0
        ) {
            return null
        }
        val raw = (fieldDensity / labMaxDensity) * 100.0
        return (raw * 10.0).roundToInt() / 10.0
    }

    /**
     * Compaction (%) = (Field Dry Density / MDD) * 100
     * Only calculated when both Field Dry Density and approved MDD are positive numbers.
     */
    fun calculateCompactionPct(fieldDryDensity: Double?, mdd: Double?): Double? =
        calculateCompactionPercentage(fieldDryDensity, mdd)

    /**
     * Mass of calibration sand filling the test hole (g) = Before (g) - After (g) - Cone Sand (g)
     */
    fun calculateSandInHoleGrams(
        sandBeforeGrams: Double?,
        sandAfterGrams: Double?,
        sandInConeGrams: Double?
    ): Double? {
        if (sandBeforeGrams == null || sandAfterGrams == null || sandInConeGrams == null) return null
        if (sandBeforeGrams <= 0.0 || sandAfterGrams < 0.0 || sandInConeGrams < 0.0) return null
        val inHole = sandBeforeGrams - sandAfterGrams - sandInConeGrams
        if (inHole <= 0.0) return null
        return (inHole * 10.0).roundToInt() / 10.0
    }

    /**
     * Volume of Test Hole (cm³) = Mass of Sand in Hole (g) / Bulk Density of Calibration Sand (g/cc)
     */
    fun calculateHoleVolumeFromSandCone(
        sandInHoleGrams: Double?,
        sandBulkDensityGcc: Double?
    ): Double? {
        if (sandInHoleGrams == null || sandBulkDensityGcc == null ||
            sandInHoleGrams <= 0.0 || sandBulkDensityGcc <= 0.0
        ) {
            return null
        }
        val raw = sandInHoleGrams / sandBulkDensityGcc
        return (raw * 10.0).roundToInt() / 10.0
    }

    /**
     * Wet Density (g/cc) = Wet Mass of Excavated Soil (g) / Volume of Test Hole (cm³)
     */
    fun calculateWetDensityFromMassVolume(wetMassGrams: Double?, holeVolumeCc: Double?): Double? {
        if (wetMassGrams == null || holeVolumeCc == null || wetMassGrams <= 0.0 || holeVolumeCc <= 0.0) {
            return null
        }
        val raw = wetMassGrams / holeVolumeCc
        return (raw * 1000.0).roundToInt() / 1000.0
    }

    /**
     * Moisture Content (%) = ((Wet Soil Mass - Dry Soil Mass) / Dry Soil Mass) * 100
     */
    fun calculateMoistureFromWeights(wetSoilGrams: Double?, drySoilGrams: Double?): Double? {
        if (wetSoilGrams == null || drySoilGrams == null || drySoilGrams <= 0.0 || wetSoilGrams < drySoilGrams) {
            return null
        }
        val raw = ((wetSoilGrams - drySoilGrams) / drySoilGrams) * 100.0
        return (raw * 10.0).roundToInt() / 10.0
    }

    /**
     * Moisture Content (%) from container/tin weights:
     *   w = ((Wet+Tin - Dry+Tin) / (Dry+Tin - Tin)) * 100
     */
    fun calculateMoistureFromTinWeights(
        wetPlusTinGrams: Double?,
        dryPlusTinGrams: Double?,
        tinWeightGrams: Double = 0.0
    ): Double? {
        if (wetPlusTinGrams == null || dryPlusTinGrams == null || tinWeightGrams < 0.0) return null
        val netDry = dryPlusTinGrams - tinWeightGrams
        val netWet = wetPlusTinGrams - tinWeightGrams
        return calculateMoistureFromWeights(netWet, netDry)
    }

    data class InsideWetDensityResult(
        val netWetSoilGrams: Double?,
        val sandInHoleGrams: Double?,
        val holeVolumeCc: Double?,
        val wetDensityGcc: Double?,
        val validationError: String? = null
    )

    /**
     * Inside (In-Situ) Wet Density Calculation for Sand Replacement (ASTM D1556 / BS 1377-9):
     *   - Net Wet Soil (g) = Wet Soil + Tray (g) - Tray (g)
     *   - Sand in Hole (g) = Sand+Cyl Before (g) - Sand+Cyl After (g) - Cone Sand (g)
     *   - Hole Volume (cm³) = Sand in Hole (g) / Sand Bulk Density (g/cc)
     *   - Inside Wet Density (g/cc) = Net Wet Soil (g) / Hole Volume (cm³)
     */
    fun calculateInsideWetDensitySandReplacement(
        wetSoilPlusTrayGrams: Double?,
        trayGrams: Double = 0.0,
        sandBeforeGrams: Double?,
        sandAfterGrams: Double?,
        sandInConeGrams: Double?,
        sandBulkDensityGcc: Double?
    ): InsideWetDensityResult {
        if (trayGrams < 0.0) {
            return InsideWetDensityResult(null, null, null, null, "Tray weight cannot be negative.")
        }
        val netWet = if (wetSoilPlusTrayGrams != null) {
            val diff = wetSoilPlusTrayGrams - trayGrams
            if (diff > 0.0) (diff * 10.0).roundToInt() / 10.0 else null
        } else null

        val sandInHole = calculateSandInHoleGrams(sandBeforeGrams, sandAfterGrams, sandInConeGrams)
        val holeVol = calculateHoleVolumeFromSandCone(sandInHole, sandBulkDensityGcc)
        val wetDensity = calculateWetDensityFromMassVolume(netWet, holeVol)
        val err = when {
            wetSoilPlusTrayGrams != null && netWet == null -> "Excavated wet soil mass must exceed tray weight."
            sandBeforeGrams != null && sandAfterGrams != null && sandInConeGrams != null && sandInHole == null ->
                "Sand in hole must be positive (Before − After − Cone > 0)."
            else -> validateWetDensity(wetDensity, required = false)
        }
        return InsideWetDensityResult(
            netWetSoilGrams = netWet,
            sandInHoleGrams = sandInHole,
            holeVolumeCc = holeVol,
            wetDensityGcc = wetDensity,
            validationError = err
        )
    }

    /**
     * Core Cutter Volume (cm³) from internal diameter (mm) and height (mm).
     */
    fun calculateCutterVolumeCc(diameterMm: Double?, heightMm: Double?): Double? {
        if (diameterMm == null || heightMm == null || diameterMm <= 0.0 || heightMm <= 0.0) return null
        val rCm = diameterMm / 20.0
        val hCm = heightMm / 10.0
        val vol = kotlin.math.PI * rCm * rCm * hCm
        return (vol * 10.0).roundToInt() / 10.0
    }

    /**
     * Inside (In-Situ) Wet Density Calculation for Core Cutter (BS 1377-9 / ASTM):
     *   - Net Wet Soil (g) = (Cutter + Wet Soil) - Empty Cutter
     *   - Inside Wet Density (g/cc) = Net Wet Soil (g) / Cutter Volume (cm³)
     */
    fun calculateInsideWetDensityCoreCutter(
        cutterPlusWetSoilGrams: Double?,
        emptyCutterGrams: Double?,
        cutterVolumeCc: Double?
    ): InsideWetDensityResult {
        if (cutterPlusWetSoilGrams == null || emptyCutterGrams == null || cutterVolumeCc == null) {
            return InsideWetDensityResult(null, null, cutterVolumeCc, null)
        }
        val netWet = ((cutterPlusWetSoilGrams - emptyCutterGrams) * 10.0).roundToInt() / 10.0
        if (netWet <= 0.0 || cutterVolumeCc <= 0.0) {
            return InsideWetDensityResult(
                netWetSoilGrams = null,
                sandInHoleGrams = null,
                holeVolumeCc = cutterVolumeCc,
                wetDensityGcc = null,
                validationError = "Cutter + wet soil must exceed empty cutter mass and volume must be > 0."
            )
        }
        val wetDensity = calculateWetDensityFromMassVolume(netWet, cutterVolumeCc)
        return InsideWetDensityResult(
            netWetSoilGrams = netWet,
            sandInHoleGrams = null,
            holeVolumeCc = cutterVolumeCc,
            wetDensityGcc = wetDensity,
            validationError = validateWetDensity(wetDensity, required = false)
        )
    }

    data class SiteWetDensityCalcResult(
        val wetDensity: Double?,
        val moistureContentPct: Double?,
        val fieldDryDensity: Double?,
        val compactionPct: Double?,
        val thresholdPct: Double?,
        val marginPct: Double?,
        val result: FdtResult,
        val validationWarning: String? = null
    )

    /**
     * Full on-site FDT evaluation from Wet Density, Moisture Content %, Lab MDD, and acceptance threshold.
     */
    fun evaluateSiteFdtFromWetDensity(
        wetDensity: Double?,
        moistureContentPct: Double?,
        mdd: Double?,
        acceptanceThresholdPct: Double?
    ): SiteWetDensityCalcResult {
        val wetErr = validateWetDensity(wetDensity)
        val moistErr = validateMoistureContent(moistureContentPct, required = false)
        val mddErr = validateMdd(mdd)
        val dry = calculateDryDensity(wetDensity, moistureContentPct)
        val dryErr = validateDryDensity(dry, required = false, wetDensity = wetDensity)
        val comp = calculateCompactionPct(dry, mdd)
        val (evalRes, _) = evaluateSpotResult(comp, acceptanceThresholdPct, null)
        val margin = if (comp != null && acceptanceThresholdPct != null) {
            ((comp - acceptanceThresholdPct) * 10.0).roundToInt() / 10.0
        } else null
        val warning = wetErr ?: moistErr ?: mddErr ?: dryErr
        return SiteWetDensityCalcResult(
            wetDensity = wetDensity,
            moistureContentPct = moistureContentPct,
            fieldDryDensity = dry,
            compactionPct = comp,
            thresholdPct = acceptanceThresholdPct,
            marginPct = margin,
            result = evalRes,
            validationWarning = warning
        )
    }

    /**
     * Looks up minimum required compaction percentage by layer type first, then project default.
     * Returns null if not configured (no invented defaults).
     */
    fun resolveAcceptanceThreshold(project: FdtProject?, layerReference: String?): Double? {
        if (project == null) return null
        val normalizedLayer = layerReference?.trim().orEmpty()
        if (normalizedLayer.isNotEmpty()) {
            val matched = project.layerAcceptanceCriteria.entries.firstOrNull {
                it.key.equals(normalizedLayer, ignoreCase = true)
            }?.value
            if (matched != null && matched > 0.0) return matched
        }
        return project.defaultAcceptanceCriteria?.takeIf { it > 0.0 }
    }

    fun validPositiveDoubleOrNull(value: Double?): Double? =
        value?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }

    /**
     * Evaluates an individual test spot against the configured acceptance threshold.
     * Unmeasured or non-positive compaction values (e.g. 0.0 before lab results) remain PENDING.
     * If no threshold is configured, requires explicit authorized manual assessment.
     */
    fun evaluateSpotResult(
        compactionPct: Double?,
        acceptanceThreshold: Double?,
        manualSelection: FdtResult?
    ): Pair<FdtResult, Boolean> {
        val validCompaction = validPositiveDoubleOrNull(compactionPct)
        return if (acceptanceThreshold != null && acceptanceThreshold > 0.0) {
            if (validCompaction == null) {
                FdtResult.PENDING to false
            } else {
                val res = if (validCompaction >= acceptanceThreshold) FdtResult.PASS else FdtResult.FAIL
                res to false
            }
        } else {
            val resolved = when (manualSelection) {
                FdtResult.PASS, FdtResult.FAIL -> manualSelection
                else -> FdtResult.PENDING
            }
            resolved to (resolved == FdtResult.PASS || resolved == FdtResult.FAIL)
        }
    }

    /**
     * Evaluates parent FDT overall result.
     * Incomplete tests (done < required) are NEVER marked as PASS.
     */
    fun evaluateOverallResult(
        spots: List<FdtTestSpot>,
        requiredTests: Int,
        status: FdtStatus,
        hasConfiguredCriteria: Boolean
    ): FdtResult {
        if (status == FdtStatus.CANCELLED) return FdtResult.CANCELLED
        if (spots.isEmpty()) return FdtResult.PENDING

        val spotResults = spots.map { it.resultEnum }
        if (spotResults.any { it == FdtResult.FAIL }) return FdtResult.FAIL
        if (spots.size < requiredTests.coerceAtLeast(1)) return FdtResult.PENDING
        if (spotResults.any { it == FdtResult.PENDING }) return FdtResult.PENDING
        if (!hasConfiguredCriteria && spots.any { it.manualAssessed }) {
            return if (spotResults.all { it == FdtResult.PASS }) FdtResult.PASS else FdtResult.MANUAL
        }
        return FdtResult.PASS
    }

    fun formatReferenceNumber(prefix: String, sequence: Long): String {
        val cleanPrefix = prefix.trim().ifBlank { "FDT-" }
        return "$cleanPrefix$sequence"
    }

    private val REV_SUFFIX_REGEX = Regex("\\s*-\\s*Rev(?:ision)?\\s*(\\d+)\\s*$", RegexOption.IGNORE_CASE)
    private val PLUS_CHAINAGE_REGEX = Regex("(\\d+)\\s*\\+\\s*(\\d+(?:\\.\\d+)?)")

    fun extractRootFdtRef(ref: String): String =
        ref.trim().replace(REV_SUFFIX_REGEX, "").trim()

    /**
     * Connects a retest FDT to its parent FDT reference with sequential Revision numbering:
     * e.g. `GTL-EW-FDT-1540 - Rev 01`, `GTL-EW-FDT-1540 - Rev 02`, ...
     */
    fun formatRetestRevisionRef(
        parentRef: String,
        existingRecords: List<FdtRecord>,
        parentId: String? = null
    ): Pair<String, Int> {
        val root = extractRootFdtRef(parentRef).ifBlank { parentRef.trim().ifBlank { "FDT-1" } }
        val active = existingRecords.filter { !it.archived }
        var maxRev = 0
        var linkedCount = 0

        active.forEach { rec ->
            val recParentRoot = rec.parentFdtRef?.let { extractRootFdtRef(it) }
            val isLinked = (parentId != null && rec.parentFdtId == parentId) ||
                (recParentRoot != null && recParentRoot.equals(root, ignoreCase = true)) ||
                extractRootFdtRef(rec.senderRefNumber).equals(root, ignoreCase = true) && rec.id != parentId
            if (isLinked) {
                val match = REV_SUFFIX_REGEX.find(rec.senderRefNumber.trim())
                val parsed = match?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (parsed != null && parsed > maxRev) {
                    maxRev = parsed
                }
                if (rec.testCategoryEnum == FdtTestCategory.RETEST || match != null) {
                    linkedCount++
                }
            }
        }

        val nextRev = maxOf(maxRev, linkedCount) + 1
        val revPadded = nextRev.toString().padStart(2, '0')
        return "$root - Rev $revPadded" to nextRev
    }

    /**
     * Parses civil engineering chainage strings like `0+010`, `10+150.5`, `Ch. 0+150`, or `150` into meters.
     */
    fun parseChainageMeters(raw: String?): Double? {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return null
        val plusMatch = PLUS_CHAINAGE_REGEX.find(clean)
        if (plusMatch != null) {
            val kmPart = plusMatch.groupValues[1].toDoubleOrNull() ?: return null
            val mPart = plusMatch.groupValues[2].toDoubleOrNull() ?: return null
            return kmPart * 1000.0 + mPart
        }
        val cleanedNum = clean
            .replace(Regex("(?i)(ch\\.?|km|m|station|stn)"), "")
            .trim()
        return cleanedNum.toDoubleOrNull()
    }

    /**
     * Computes length in meters between start and end chainages (absolute difference rounded to 1 decimal).
     */
    fun computeChainageLengthMeters(start: String?, end: String?): Double? {
        val s = parseChainageMeters(start) ?: return null
        val e = parseChainageMeters(end) ?: return null
        val diff = kotlin.math.abs(e - s)
        return (diff * 10.0).roundToInt() / 10.0
    }

    /**
     * Formats both Start Chainage and Last Chainage together with total length, e.g.:
     * `0+010 to 0+150 (140 m)`. Optionally appends Trench No if provided.
     */
    fun formatChainageSpanAndLength(
        start: String?,
        end: String?,
        fallbackLocation: String? = null,
        trenchNo: String? = null
    ): String {
        val s = start?.trim().orEmpty()
        val e = end?.trim().orEmpty()
        val span = when {
            s.isNotEmpty() && e.isNotEmpty() -> {
                val len = computeChainageLengthMeters(s, e)
                if (len != null && len > 0.0) {
                    val lenLabel = if (len % 1.0 == 0.0) "${len.toInt()} m" else "${formatNumber(len, 1)} m"
                    "$s to $e ($lenLabel)"
                } else {
                    "$s to $e"
                }
            }
            s.isNotEmpty() -> s
            e.isNotEmpty() -> e
            else -> fallbackLocation?.trim()?.takeIf { it.isNotBlank() && it != "-" } ?: "-"
        }
        val cleanTrench = trenchNo?.trim()?.takeIf { it.isNotBlank() }
        return if (cleanTrench != null && !span.contains(cleanTrench, ignoreCase = true)) {
            "$span • Trench $cleanTrench"
        } else {
            span
        }
    }

    /**
     * Formats full chainage range (e.g. `0+000 to 0+150`) and/or Trial Trench No for the FDT Register column.
     */
    fun formatFullChainageOrTrench(
        chainageFrom: String?,
        chainageTo: String?,
        fallbackLocation: String? = null,
        trenchNo: String? = null
    ): String {
        val start = chainageFrom?.trim().orEmpty()
        val end = chainageTo?.trim().orEmpty()
        val fullSpan = when {
            start.isNotEmpty() && end.isNotEmpty() -> {
                if (start.equals(end, ignoreCase = true)) start else "$start to $end"
            }
            start.isNotEmpty() -> start
            end.isNotEmpty() -> end
            else -> fallbackLocation?.trim()?.takeIf { it.isNotBlank() && it != "-" }.orEmpty()
        }
        val cleanTrench = trenchNo?.trim().orEmpty()
        return when {
            cleanTrench.isNotEmpty() && fullSpan.isNotEmpty() && !fullSpan.equals(cleanTrench, ignoreCase = true) -> {
                if (cleanTrench.equals(start, ignoreCase = true) && end.isNotEmpty()) {
                    fullSpan
                } else if (cleanTrench.contains(" to ", ignoreCase = true)) {
                    cleanTrench
                } else {
                    "$fullSpan / $cleanTrench"
                }
            }
            cleanTrench.isNotEmpty() -> cleanTrench
            fullSpan.isNotEmpty() -> fullSpan
            else -> "-"
        }
    }

    fun applyFilters(
        records: List<FdtRecord>,
        filters: FdtFilters,
        projectName: String? = null,
        contractNumber: String? = null
    ): List<FdtRecord> {
        val q = filters.searchQuery.trim().lowercase()
        val locFilter = filters.locationFilter?.trim()?.takeIf { it.isNotBlank() }?.lowercase()
        val projLower = projectName?.trim()?.lowercase().orEmpty()
        val contractLower = contractNumber?.trim()?.lowercase().orEmpty()

        return records.filter { rec ->
            if (rec.archived) return@filter false

            if (q.isNotEmpty()) {
                val combinedProjectRef = if (projLower.isNotEmpty()) {
                    "$projLower • ${rec.senderRefNumber.lowercase()}"
                } else {
                    rec.senderRefNumber.lowercase()
                }
                val spotMatch = rec.spots.any {
                    it.spotChainage.lowercase().contains(q) ||
                        it.remarks.lowercase().contains(q) ||
                        it.trenchNo.lowercase().contains(q) ||
                        it.zone.lowercase().contains(q) ||
                        it.sheetNo.lowercase().contains(q)
                }
                val match = rec.senderRefNumber.lowercase().contains(q) ||
                    rec.resolvedFdtReportNumber().lowercase().contains(q) ||
                    combinedProjectRef.contains(q) ||
                    (projLower.isNotEmpty() && projLower.contains(q)) ||
                    (contractLower.isNotEmpty() && contractLower.contains(q)) ||
                    (rec.wirNumber ?: "").lowercase().contains(q) ||
                    (rec.labReportNumber ?: "").lowercase().contains(q) ||
                    (rec.laboratoryName ?: "").lowercase().contains(q) ||
                    (rec.testMethod ?: "").lowercase().contains(q) ||
                    (rec.materialSerialLabel ?: "").lowercase().contains(q) ||
                    (rec.qualityTestReportRef ?: "").lowercase().contains(q) ||
                    (rec.packageName ?: "").lowercase().contains(q) ||
                    (rec.roadStructure ?: "").lowercase().contains(q) ||
                    rec.resolvedLocation().lowercase().contains(q) ||
                    (rec.chainageFrom ?: "").lowercase().contains(q) ||
                    (rec.chainageTo ?: "").lowercase().contains(q) ||
                    (rec.locationDisplay ?: "").lowercase().contains(q) ||
                    (rec.layerReference ?: "").lowercase().contains(q) ||
                    (rec.layerRefNo ?: "").lowercase().contains(q) ||
                    (rec.soilType ?: "").lowercase().contains(q) ||
                    rec.testingDate.lowercase().contains(q) ||
                    formatRegisterDateDot(rec.testingDate).lowercase().contains(q) ||
                    (rec.labReportDate ?: "").lowercase().contains(q) ||
                    (rec.softCopyReceivedDate ?: "").lowercase().contains(q) ||
                    (rec.originalReceivedDate ?: "").lowercase().contains(q) ||
                    (rec.originalReceivedBy ?: "").lowercase().contains(q) ||
                    rec.resolvedSoftCopyVisibility().label.lowercase().contains(q) ||
                    rec.resolvedOriginalVisibility().label.lowercase().contains(q) ||
                    rec.resolvedOverallDocumentStatus().fullDescription.lowercase().contains(q) ||
                    rec.resolvedDocControlStatus().label.lowercase().contains(q) ||
                    rec.consultantApprovalStatusEnum.label.lowercase().contains(q) ||
                    (rec.remarks ?: "").lowercase().contains(q) ||
                    spotMatch
                if (!match) return@filter false
            }

            if (locFilter != null) {
                val locMatch = rec.resolvedLocation().lowercase().contains(locFilter) ||
                    (rec.roadStructure ?: "").lowercase().contains(locFilter) ||
                    (rec.locationDisplay ?: "").lowercase().contains(locFilter) ||
                    (rec.chainageFrom ?: "").lowercase().contains(locFilter) ||
                    rec.spots.any { it.spotChainage.lowercase().contains(locFilter) }
                if (!locMatch) return@filter false
            }

            if (!filters.packageFilter.isNullOrBlank() &&
                !rec.packageName.equals(filters.packageFilter, ignoreCase = true)
            ) return@filter false

            if (!filters.roadFilter.isNullOrBlank() &&
                !rec.roadStructure.equals(filters.roadFilter, ignoreCase = true)
            ) return@filter false

            if (!filters.layerFilter.isNullOrBlank() &&
                !rec.layerReference.equals(filters.layerFilter, ignoreCase = true)
            ) return@filter false

            if (!filters.laboratoryFilter.isNullOrBlank() &&
                !(rec.laboratoryName ?: "").contains(filters.laboratoryFilter, ignoreCase = true)
            ) return@filter false

            if (filters.resultFilter != null && rec.overallResultEnum != filters.resultFilter) {
                return@filter false
            }

            if (filters.categoryFilter != null && rec.testCategoryEnum != filters.categoryFilter) {
                return@filter false
            }

            if (filters.docControlStatusFilter != null &&
                rec.resolvedDocControlStatus() != filters.docControlStatusFilter
            ) {
                return@filter false
            }

            when (filters.docVisibilityFilter) {
                RegisterDocVisibilityFilter.ALL_REPORTS -> Unit
                RegisterDocVisibilityFilter.SOFT_COPY_PENDING ->
                    if (rec.resolvedSoftCopyVisibility() != SoftCopyVisibilityStatus.PENDING) return@filter false
                RegisterDocVisibilityFilter.ORIGINAL_HARD_COPY_PENDING ->
                    if (rec.originalHardCopyStatusEnum == OriginalHardCopyStatus.YES) return@filter false
                RegisterDocVisibilityFilter.ORIGINAL_RECEIVED ->
                    if (rec.originalHardCopyStatusEnum != OriginalHardCopyStatus.YES) return@filter false
                RegisterDocVisibilityFilter.VERIFICATION_PENDING ->
                    if (rec.resolvedOverallDocumentStatus() != OverallDocumentStatus.VERIFICATION_PENDING) return@filter false
                RegisterDocVisibilityFilter.FULLY_COMPLETED ->
                    if (rec.resolvedOverallDocumentStatus() != OverallDocumentStatus.COMPLETE) return@filter false
            }

            if (filters.consultantApprovalFilter != null &&
                rec.consultantApprovalStatusEnum != filters.consultantApprovalFilter
            ) {
                return@filter false
            }

            val engFilter = filters.testedByFilter?.trim()?.takeIf { it.isNotBlank() }
            if (engFilter != null) {
                val recEngineer = rec.createdByName?.takeIf { it.isNotBlank() } ?: rec.createdBy
                if (!recEngineer.equals(engFilter, ignoreCase = true) &&
                    !rec.createdBy.equals(engFilter, ignoreCase = true)
                ) {
                    return@filter false
                }
            }

            if (filters.dateFrom.isNotBlank() && rec.testingDate < filters.dateFrom) {
                return@filter false
            }
            if (filters.dateTo.isNotBlank() && rec.testingDate > filters.dateTo) {
                return@filter false
            }

            true
        }
    }

    fun extractDistinctEngineers(records: List<FdtRecord>): List<String> =
        records
            .asSequence()
            .filter { !it.archived }
            .map { it.createdByName?.trim()?.takeIf { n -> n.isNotBlank() } ?: it.createdBy.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
            .toList()

    fun filterFieldDensityTests(
        tests: List<FieldDensityTest>,
        searchQuery: String = "",
        locationFilter: String? = null,
        resultFilter: FdtResult? = null
    ): List<FieldDensityTest> {
        val q = searchQuery.trim().lowercase()
        val loc = locationFilter?.trim()?.takeIf { it.isNotBlank() }?.lowercase()
        return tests.filter { test ->
            if (q.isNotEmpty()) {
                val matchesQuery = test.projectReference.lowercase().contains(q) ||
                    test.location.lowercase().contains(q) ||
                    (test.soilType ?: "").lowercase().contains(q) ||
                    test.testingDate.lowercase().contains(q)
                if (!matchesQuery) return@filter false
            }
            if (loc != null && !test.location.lowercase().contains(loc)) {
                return@filter false
            }
            if (resultFilter != null && test.resultEnum != resultFilter) {
                return@filter false
            }
            true
        }
    }

    fun extractDistinctLocations(records: List<FdtRecord>): List<String> =
        records.filter { !it.archived }
            .map { it.resolvedLocation().trim() }
            .filter { it.isNotBlank() && it != "-" }
            .distinctBy { it.lowercase() }
            .sorted()
            .take(20)

    fun computeDashboardMetrics(records: List<FdtRecord>): DashboardMetrics {
        val active = records.filter { !it.archived }
        var totalSpots = 0
        var passSpots = 0
        var failSpots = 0
        var pendingSpots = 0

        val pkgMap = linkedMapOf<String, MutableList<FdtRecord>>()
        val locMap = linkedMapOf<String, MutableList<FdtRecord>>()
        val monthMap = sortedMapOf<String, IntArray>() // [pass, fail, pending]

        active.forEach { rec ->
            val monthKey = rec.testingDate.take(7).ifBlank { "Unknown" }
            val monthCounts = monthMap.getOrPut(monthKey) { IntArray(3) }

            val pkgKey = rec.packageName?.takeIf { it.isNotBlank() } ?: "Unassigned"
            pkgMap.getOrPut(pkgKey) { mutableListOf() }.add(rec)

            val locKey = rec.resolvedLocation().takeIf { it != "-" } ?: (rec.roadStructure ?: "Unspecified")
            locMap.getOrPut(locKey) { mutableListOf() }.add(rec)

            if (rec.spots.isEmpty()) {
                if (rec.overallResultEnum == FdtResult.PENDING || rec.statusEnum == FdtStatus.DRAFT) {
                    pendingSpots++
                    monthCounts[2]++
                }
            } else {
                rec.spots.forEach { spot ->
                    totalSpots++
                    when (spot.resultEnum) {
                        FdtResult.PASS -> {
                            passSpots++
                            monthCounts[0]++
                        }
                        FdtResult.FAIL -> {
                            failSpots++
                            monthCounts[1]++
                        }
                        else -> {
                            pendingSpots++
                            monthCounts[2]++
                        }
                    }
                }
            }
        }

        val evaluatedSpots = passSpots + failSpots
        val passPct = if (evaluatedSpots > 0) (passSpots.toDouble() / evaluatedSpots) * 100.0 else 0.0

        val pkgStats = pkgMap.entries.map { (pkg, recs) ->
            val spots = recs.flatMap { it.spots }
            PackageStat(
                packageName = pkg,
                totalFdtRefs = recs.size,
                totalSpots = spots.size,
                passSpots = spots.count { it.resultEnum == FdtResult.PASS },
                failSpots = spots.count { it.resultEnum == FdtResult.FAIL }
            )
        }.sortedByDescending { it.totalSpots }

        val locStats = locMap.entries.map { (loc, recs) ->
            val spots = recs.flatMap { it.spots }
            val effectiveTotal = if (spots.isNotEmpty()) spots.size else recs.size
            LocationStat(
                locationLabel = loc,
                totalSpots = effectiveTotal,
                passSpots = spots.count { it.resultEnum == FdtResult.PASS },
                failSpots = spots.count { it.resultEnum == FdtResult.FAIL }
            )
        }.sortedByDescending { it.totalSpots }.take(6)

        val monthlyTrends = monthMap.entries.map { (m, counts) ->
            MonthlyTrendPoint(
                monthKey = m,
                passCount = counts[0],
                failCount = counts[1],
                pendingCount = counts[2]
            )
        }.takeLast(8)

        val failedAlerts = active
            .filter { it.overallResultEnum == FdtResult.FAIL }
            .sortedByDescending { it.testingDate }

        val recent = active
            .sortedWith(compareByDescending<FdtRecord> { it.testingDate }.thenByDescending { it.serialNumber })
            .take(8)

        val pendingLab = active.count { it.labReportStatusEnum == LabReportStatus.PENDING }
        val receivedLab = active.count { it.labReportStatusEnum == LabReportStatus.RECEIVED }
        val underReviewLab = active.count { it.labReportStatusEnum == LabReportStatus.UNDER_REVIEW }
        val approvedLab = active.count { it.labReportStatusEnum == LabReportStatus.APPROVED }
        val rejectedLab = active.count { it.labReportStatusEnum == LabReportStatus.REJECTED }

        val nonCancelled = active.filter { it.statusEnum != FdtStatus.CANCELLED && it.overallResultEnum != FdtResult.CANCELLED }
        val softCopiesReceived = nonCancelled.count { it.hasSoftCopyAttachmentOrFlag() }
        val originalsReceived = nonCancelled.count { it.originalHardCopyStatusEnum == OriginalHardCopyStatus.YES }
        val originalsPending = nonCancelled.count { it.originalHardCopyStatusEnum != OriginalHardCopyStatus.YES }
        val originalsAwaitingVerification = nonCancelled.count {
            it.originalHardCopyStatusEnum == OriginalHardCopyStatus.YES &&
                it.originalVerificationStatusEnum == OriginalVerificationStatus.AWAITING_VERIFICATION
        }
        val consultantApprovalPending = nonCancelled.count {
            it.consultantApprovalStatusEnum == ConsultantApprovalStatus.PENDING
        }

        return DashboardMetrics(
            totalFdtReferences = active.size,
            totalIndividualTests = totalSpots,
            totalPassTests = passSpots,
            totalFailTests = failSpots,
            retestReferences = active.count { it.testCategoryEnum == FdtTestCategory.RETEST },
            deepTestReferences = active.count { it.testCategoryEnum == FdtTestCategory.DEEP_TEST },
            pendingTests = pendingSpots,
            pendingLabReports = pendingLab,
            receivedLabReports = receivedLab,
            underReviewLabReports = underReviewLab,
            approvedLabReports = approvedLab,
            rejectedLabReports = rejectedLab,
            softCopiesReceivedCount = softCopiesReceived,
            originalReportsPendingCount = originalsPending,
            originalReportsReceivedCount = originalsReceived,
            originalAwaitingVerificationCount = originalsAwaitingVerification,
            consultantApprovalPendingCount = consultantApprovalPending,
            passPercentage = (passPct * 10.0).roundToInt() / 10.0,
            packageStats = pkgStats,
            locationStats = locStats,
            monthlyTrends = monthlyTrends,
            failedAlerts = failedAlerts,
            recentEntries = recent
        )
    }

    /**
     * Generates all 7 automatic QA/QC & Document Control alerts across active FDT records.
     */
    fun computeAutomaticAlerts(records: List<FdtRecord>): List<FdtAlertItem> {
        val active = records.filter { !it.archived && it.statusEnum != FdtStatus.CANCELLED && it.overallResultEnum != FdtResult.CANCELLED }
        val alerts = mutableListOf<FdtAlertItem>()

        // Detect duplicate Laboratory Report numbers
        val labReportGroups = active
            .mapNotNull { rec ->
                val num = rec.labReportNumber?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                num.lowercase() to rec
            }
            .groupBy({ it.first }, { it.second })

        labReportGroups.values
            .filter { it.size > 1 }
            .forEach { dupList ->
                val refs = dupList.joinToString(", ") { it.senderRefNumber }
                dupList.forEach { rec ->
                    alerts.add(
                        FdtAlertItem(
                            id = "dup_${rec.id}",
                            type = FdtAlertType.DUPLICATE_LAB_REPORT_NO,
                            severity = FdtAlertSeverity.CRITICAL,
                            title = "Duplicate Lab Report #${rec.labReportNumber}",
                            message = "${rec.senderRefNumber} shares Lab Report No. ${rec.labReportNumber} with: $refs",
                            recordId = rec.id,
                            senderRefNumber = rec.senderRefNumber,
                            labReportNumber = rec.labReportNumber
                        )
                    )
                }
            }

        active.forEach { rec ->
            if (rec.overallResultEnum == FdtResult.FAIL) {
                alerts.add(
                    FdtAlertItem(
                        id = "fail_${rec.id}",
                        type = FdtAlertType.FAILED_FDT_RESULT,
                        severity = FdtAlertSeverity.CRITICAL,
                        title = "Failed Compaction — ${rec.senderRefNumber}",
                        message = "${rec.resolvedSoilType()} at ${rec.resolvedLocation()} requires retest / corrective action.",
                        recordId = rec.id,
                        senderRefNumber = rec.senderRefNumber,
                        labReportNumber = rec.labReportNumber
                    )
                )
            }

            if (rec.originalHardCopyStatusEnum == OriginalHardCopyStatus.YES && !rec.hasOriginalScan()) {
                alerts.add(
                    FdtAlertItem(
                        id = "orig_noscan_${rec.id}",
                        type = FdtAlertType.ORIGINAL_RECEIVED_NOT_SCANNED,
                        severity = FdtAlertSeverity.CRITICAL,
                        title = "Original Received Without Scan — ${rec.senderRefNumber}",
                        message = "Physical original is marked received (${rec.originalReceivedDate ?: "-"}), but no signed scan is attached.",
                        recordId = rec.id,
                        senderRefNumber = rec.senderRefNumber,
                        labReportNumber = rec.labReportNumber
                    )
                )
            }

            if (!rec.hasSoftCopyAttachmentOrFlag()) {
                alerts.add(
                    FdtAlertItem(
                        id = "missing_soft_${rec.id}",
                        type = FdtAlertType.MISSING_SOFT_COPY,
                        severity = FdtAlertSeverity.WARNING,
                        title = "Missing Soft Copy — ${rec.senderRefNumber}",
                        message = "Soft copy PDF laboratory report has not been uploaded yet.",
                        recordId = rec.id,
                        senderRefNumber = rec.senderRefNumber,
                        labReportNumber = rec.labReportNumber
                    )
                )
            }

            if (rec.originalHardCopyStatusEnum != OriginalHardCopyStatus.YES) {
                alerts.add(
                    FdtAlertItem(
                        id = "orig_pending_${rec.id}",
                        type = FdtAlertType.ORIGINAL_REPORT_PENDING,
                        severity = if (rec.hasSoftCopyAttachmentOrFlag()) FdtAlertSeverity.WARNING else FdtAlertSeverity.INFO,
                        title = "Original Report Pending — ${rec.senderRefNumber}",
                        message = if (rec.hasSoftCopyAttachmentOrFlag()) {
                            "Soft copy received (${rec.softCopyReceivedDate ?: "-"}), awaiting physical signed original."
                        } else {
                            "Original signed hard copy laboratory report pending physical receipt."
                        },
                        recordId = rec.id,
                        senderRefNumber = rec.senderRefNumber,
                        labReportNumber = rec.labReportNumber
                    )
                )
            }

            if (rec.consultantApprovalStatusEnum == ConsultantApprovalStatus.PENDING) {
                alerts.add(
                    FdtAlertItem(
                        id = "cons_pending_${rec.id}",
                        type = FdtAlertType.AWAITING_CONSULTANT_APPROVAL,
                        severity = FdtAlertSeverity.INFO,
                        title = "Awaiting Consultant Approval — ${rec.senderRefNumber}",
                        message = "Test result (${rec.overallResult}) is awaiting consultant sign-off.",
                        recordId = rec.id,
                        senderRefNumber = rec.senderRefNumber,
                        labReportNumber = rec.labReportNumber
                    )
                )
            }

            val reqSpots = rec.requiredTests.toInt().coerceAtLeast(1)
            val missingMeasured = rec.spots.isEmpty() ||
                rec.spots.size < reqSpots ||
                rec.mdd == null ||
                rec.spots.any { it.compactionPct == null && it.fieldDryDensity == null }
            if (missingMeasured) {
                alerts.add(
                    FdtAlertItem(
                        id = "incomplete_${rec.id}",
                        type = FdtAlertType.INCOMPLETE_FDT_RECORD,
                        severity = FdtAlertSeverity.WARNING,
                        title = "Incomplete FDT Record — ${rec.senderRefNumber}",
                        message = "Spots logged: ${rec.spots.size}/$reqSpots • MDD=${rec.mdd?.let { formatNumber(it, 3) } ?: "Missing"}",
                        recordId = rec.id,
                        senderRefNumber = rec.senderRefNumber,
                        labReportNumber = rec.labReportNumber
                    )
                )
            }
        }

        return alerts.sortedWith(
            compareBy<FdtAlertItem> { it.severity.ordinal }
                .thenBy { it.type.ordinal }
                .thenBy { it.senderRefNumber }
        )
    }

    /**
     * Detects statistical & specification moisture-density outliers from trend points.
     */
    fun detectMoistureDensityOutliers(
        points: List<SpotTrendPoint>,
        defaultThresholdPct: Double? = null
    ): List<MoistureDensityOutlier> {
        val valid = points.filter { it.moistureContentPct != null && it.fieldDryDensity != null }
        if (valid.isEmpty()) return emptyList()

        val moistList = valid.mapNotNull { it.moistureContentPct }
        val dryList = valid.mapNotNull { it.fieldDryDensity }

        val moistMean = moistList.average()
        val dryMean = dryList.average()
        val moistStd = if (moistList.size >= 4) {
            sqrt(moistList.sumOf { (it - moistMean).pow(2) } / moistList.size)
        } else 0.0
        val dryStd = if (dryList.size >= 4) {
            sqrt(dryList.sumOf { (it - dryMean).pow(2) } / dryList.size)
        } else 0.0

        val outliers = mutableListOf<MoistureDensityOutlier>()
        valid.forEach { pt ->
            val moist = pt.moistureContentPct ?: return@forEach
            val dry = pt.fieldDryDensity ?: return@forEach
            val reasons = mutableListOf<String>()
            var score = 0.0

            val comp = pt.compactionPct ?: calculateCompactionPct(dry, pt.mdd)
            val threshold = defaultThresholdPct
            if (pt.result == FdtResult.FAIL || (comp != null && threshold != null && comp < threshold)) {
                reasons.add("Low Compaction (${formatPercent(comp)})")
                score += 3.0 + ((threshold ?: 95.0) - (comp ?: 90.0)).coerceAtLeast(0.0) * 0.2
            }

            pt.omc?.let { omcVal ->
                val diff = moist - omcVal
                if (abs(diff) > 2.5) {
                    val sign = if (diff > 0) "+" else ""
                    reasons.add("Moisture ${sign}${formatNumber(diff, 1)}% vs OMC (${formatNumber(omcVal, 1)}%)")
                    score += abs(diff)
                }
            }

            pt.mdd?.let { mddVal ->
                if (dry > mddVal * 1.03) {
                    reasons.add("Dry Density > 103% MDD (${formatNumber(dry, 3)} vs ${formatNumber(mddVal, 3)})")
                    score += 2.2
                } else if (dry < mddVal * 0.90) {
                    reasons.add("Severe Under-Compaction (<90% MDD)")
                    score += 3.5
                }
            }

            if (moistStd > 0.15) {
                val zMoist = abs(moist - moistMean) / moistStd
                if (zMoist >= 2.0) {
                    reasons.add("Moisture Statistical Outlier (z=${formatNumber(zMoist, 1)})")
                    score += zMoist
                }
            }
            if (dryStd > 0.015) {
                val zDry = abs(dry - dryMean) / dryStd
                if (zDry >= 2.0) {
                    reasons.add("Density Statistical Outlier (z=${formatNumber(zDry, 1)})")
                    score += zDry
                }
            }

            if (reasons.isNotEmpty()) {
                outliers.add(
                    MoistureDensityOutlier(
                        senderRefNumber = pt.senderRefNumber,
                        testingDate = pt.testingDate,
                        spotChainage = pt.spotChainage,
                        spotPosition = pt.spotPosition,
                        moistureContentPct = moist,
                        fieldDryDensity = dry,
                        mdd = pt.mdd,
                        omc = pt.omc,
                        compactionPct = comp,
                        reasons = reasons.distinct(),
                        severityScore = (score * 10.0).roundToInt() / 10.0
                    )
                )
            }
        }
        return outliers.sortedByDescending { it.severityScore }
    }

    fun extractDensityMoistureTrends(
        records: List<FdtRecord>,
        layerFilter: String? = null
    ): List<SpotTrendPoint> {
        val active = records
            .filter { !it.archived }
            .filter { layerFilter.isNullOrBlank() || it.layerReference.equals(layerFilter, ignoreCase = true) }
            .sortedWith(compareBy<FdtRecord> { it.testingDate }.thenBy { it.serialNumber })

        val points = mutableListOf<SpotTrendPoint>()
        active.forEach { rec ->
            val layerLabel = rec.layerReference ?: "Unspecified"
            rec.spots.forEach { spot ->
                val effMdd = spot.mddOverride ?: rec.mdd
                val effOmc = spot.omcOverride ?: rec.omc
                val dry = spot.fieldDryDensity ?: calculateDryDensity(spot.wetDensity, spot.moistureContentPct)
                if (dry != null || spot.wetDensity != null || spot.moistureContentPct != null || effOmc != null || effMdd != null) {
                    points.add(
                        SpotTrendPoint(
                            senderRefNumber = rec.senderRefNumber,
                            testingDate = rec.testingDate,
                            layerReference = layerLabel,
                            spotChainage = spot.spotChainage.ifBlank { rec.resolvedLocation() },
                            spotPosition = spot.spotPosition,
                            wetDensity = spot.wetDensity,
                            moistureContentPct = spot.moistureContentPct,
                            fieldDryDensity = dry,
                            mdd = effMdd,
                            omc = effOmc,
                            compactionPct = spot.compactionPct ?: calculateCompactionPct(dry, effMdd),
                            result = spot.resultEnum
                        )
                    )
                }
            }
        }
        return points
    }

    fun formatPercent(value: Double?): String =
        if (value == null) "-" else String.format("%.1f%%", value)

    fun formatNumber(value: Double?, decimals: Int = 2): String =
        if (value == null) "-" else String.format("%.${decimals}f", value)

    // --- Civil Engineering Validation Bounds (ASTM D1556 / D6938 Soil FDT) ---
    const val MIN_MOISTURE_PCT = 0.0
    const val MAX_MOISTURE_PCT = 50.0
    const val MIN_DRY_DENSITY_GCC = 1.10
    const val MAX_DRY_DENSITY_GCC = 2.65
    const val MIN_WET_DENSITY_GCC = 1.20
    const val MAX_WET_DENSITY_GCC = 2.90
    const val MIN_SAND_WEIGHT_G = 50.0
    const val MAX_SAND_WEIGHT_G = 15000.0
    const val MIN_MDD_GCC = 1.20
    const val MAX_MDD_GCC = 2.65
    const val MIN_OMC_PCT = 0.5
    const val MAX_OMC_PCT = 40.0

    fun formatRegisterDateDot(rawDate: String): String {
        val clean = rawDate.trim()
        if (clean.isBlank() || clean == "1970-01-01" || clean.equals("Unknown", ignoreCase = true)) return "-"
        val isoMatch = Regex("^(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})$").find(clean)
        if (isoMatch != null) {
            val (yyyy, mm, dd) = isoMatch.destructured
            return "${dd.padStart(2, '0')}.${mm.padStart(2, '0')}.$yyyy"
        }
        val dotMatch = Regex("^(\\d{1,2})[./-](\\d{1,2})[./-](\\d{4})$").find(clean)
        if (dotMatch != null) {
            val (dd, mm, yyyy) = dotMatch.destructured
            return "${dd.padStart(2, '0')}.${mm.padStart(2, '0')}.$yyyy"
        }
        return clean
    }

    fun parseFlexibleDateMillis(raw: String?): Long? {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank() || clean == "1970-01-01" || clean == "-" || clean.equals("Unknown", ignoreCase = true)) {
            return null
        }
        val dateToken = clean.substringBefore(' ').substringBefore('T').trim()
        val formats = listOf("yyyy-MM-dd", "yyyy/MM/dd", "dd.MM.yyyy", "dd/MM/yyyy", "dd-MM-yyyy")
        formats.forEach { pattern ->
            val fmt = java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply {
                isLenient = false
            }
            val parsed = runCatching { fmt.parse(dateToken) }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }

    fun computePendingDays(
        record: FdtRecord,
        referenceTimeMillis: Long = System.currentTimeMillis()
    ): Int {
        if (record.archived ||
            record.statusEnum == FdtStatus.CANCELLED ||
            record.overallResultEnum == FdtResult.CANCELLED ||
            record.resolvedOverallDocumentStatus() == OverallDocumentStatus.COMPLETE
        ) {
            return 0
        }
        val softMillis = if (record.resolvedSoftCopyVisibility() == SoftCopyVisibilityStatus.RECEIVED) {
            parseFlexibleDateMillis(record.softCopyReceivedDate)
        } else {
            null
        }
        val baseMillis = softMillis
            ?: parseFlexibleDateMillis(record.testingDate)
            ?: record.createdAt?.toDate()?.time
            ?: return 0
        val diffDays = (referenceTimeMillis - baseMillis) / 86_400_000L
        return diffDays.toInt().coerceAtLeast(0)
    }

    fun latestReceivingDateMillis(record: FdtRecord): Long {
        val origMs = parseFlexibleDateMillis(record.originalReceivedDate) ?: 0L
        val softMs = parseFlexibleDateMillis(record.softCopyReceivedDate) ?: 0L
        return maxOf(origMs, softMs)
    }

    fun latestReceivingDateDisplay(record: FdtRecord): String =
        record.originalReceivedDate?.takeIf { it.isNotBlank() }
            ?: record.softCopyReceivedDate?.takeIf { it.isNotBlank() }
            ?: "-"

    data class SpotValidationErrors(
        val moistureError: String? = null,
        val dryDensityError: String? = null,
        val wetDensityError: String? = null,
        val sandWeightError: String? = null
    ) {
        val hasErrors: Boolean
            get() = moistureError != null ||
                dryDensityError != null ||
                wetDensityError != null ||
                sandWeightError != null
    }

    data class EntryValidationResult(
        val projectNameError: String? = null,
        val testLocationError: String? = null,
        val senderRefError: String? = null,
        val mddError: String? = null,
        val omcError: String? = null,
        val acceptanceThresholdError: String? = null,
        val spotErrors: Map<String, SpotValidationErrors> = emptyMap()
    ) {
        val isValid: Boolean
            get() = projectNameError == null &&
                testLocationError == null &&
                senderRefError == null &&
                mddError == null &&
                omcError == null &&
                acceptanceThresholdError == null &&
                spotErrors.values.none { it.hasErrors }

        fun firstErrorSummary(): String? = listOfNotNull(
            projectNameError,
            testLocationError,
            senderRefError,
            mddError,
            omcError,
            acceptanceThresholdError,
            spotErrors.values.firstNotNullOfOrNull {
                it.wetDensityError ?: it.sandWeightError ?: it.moistureError ?: it.dryDensityError
            }
        ).firstOrNull()
    }

    fun validateAcceptanceThreshold(value: Double?): String? = when {
        value == null -> null
        value.isNaN() || value.isInfinite() -> "Enter a valid numeric acceptance %."
        value < 50.0 || value > 105.0 -> "Acceptance criteria must be 50% – 105%."
        else -> null
    }

    fun validateProjectName(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Project name is required."
            trimmed.length < 2 -> "Project name must be at least 2 characters."
            trimmed.length > 200 -> "Project name cannot exceed 200 characters."
            else -> null
        }
    }

    fun validateTestLocation(location: String): String? {
        val trimmed = location.trim()
        return when {
            trimmed.isEmpty() -> "Test location / chainage is required."
            trimmed.length < 2 -> "Enter a valid test location (min 2 chars)."
            trimmed.length > 160 -> "Test location cannot exceed 160 characters."
            else -> null
        }
    }

    fun validateMoistureContent(value: Double?, required: Boolean): String? = when {
        value == null -> if (required) "Moisture content is required." else null
        value.isNaN() || value.isInfinite() -> "Enter a valid numeric moisture content."
        value < MIN_MOISTURE_PCT || value > MAX_MOISTURE_PCT ->
            "Moisture must be $MIN_MOISTURE_PCT% – $MAX_MOISTURE_PCT%."
        else -> null
    }

    fun validateDryDensity(
        value: Double?,
        required: Boolean,
        wetDensity: Double? = null
    ): String? = when {
        value == null -> if (required) "Dry density is required." else null
        value.isNaN() || value.isInfinite() -> "Enter a valid numeric dry density."
        value < MIN_DRY_DENSITY_GCC || value > MAX_DRY_DENSITY_GCC ->
            "Dry density must be $MIN_DRY_DENSITY_GCC – $MAX_DRY_DENSITY_GCC g/cc."
        wetDensity != null && value > wetDensity + 0.001 ->
            "Dry density cannot exceed wet density (${formatNumber(wetDensity, 3)} g/cc)."
        else -> null
    }

    fun validateWetDensity(value: Double?, required: Boolean = false): String? = when {
        value == null -> if (required) "Wet density is required." else null
        value.isNaN() || value.isInfinite() -> "Enter a valid numeric wet density."
        value < MIN_WET_DENSITY_GCC || value > MAX_WET_DENSITY_GCC ->
            "Wet density must be $MIN_WET_DENSITY_GCC – $MAX_WET_DENSITY_GCC g/cc."
        else -> null
    }

    fun validateSandWeight(value: Double?, required: Boolean = false): String? = when {
        value == null -> if (required) "Sand weight is required." else null
        value.isNaN() || value.isInfinite() -> "Enter a valid numeric sand weight."
        value < MIN_SAND_WEIGHT_G || value > MAX_SAND_WEIGHT_G ->
            "Sand weight must be ${MIN_SAND_WEIGHT_G.toInt()} – ${MAX_SAND_WEIGHT_G.toInt()} g."
        else -> null
    }

    fun validateMdd(value: Double?): String? = when {
        value == null -> null
        value.isNaN() || value.isInfinite() -> "Enter a valid numeric MDD."
        value < MIN_MDD_GCC || value > MAX_MDD_GCC ->
            "MDD must be $MIN_MDD_GCC – $MAX_MDD_GCC g/cc."
        else -> null
    }

    fun validateOmc(value: Double?): String? = when {
        value == null -> null
        value.isNaN() || value.isInfinite() -> "Enter a valid numeric OMC."
        value < MIN_OMC_PCT || value > MAX_OMC_PCT ->
            "OMC must be $MIN_OMC_PCT% – $MAX_OMC_PCT%."
        else -> null
    }

    fun validateEntryFields(
        projectName: String,
        testLocation: String,
        senderRefNumber: String,
        mddRaw: String,
        omcRaw: String,
        spots: List<FdtTestSpot>,
        requireCompletedMeasurements: Boolean,
        acceptanceThresholdRaw: String = ""
    ): EntryValidationResult {
        val mddTrim = mddRaw.trim()
        val mddParsed = mddTrim.toDoubleOrNull()
        val mddErr = when {
            mddTrim.isNotEmpty() && mddParsed == null -> "Enter a valid numeric MDD."
            else -> validateMdd(mddParsed)
        }

        val omcTrim = omcRaw.trim()
        val omcParsed = omcTrim.toDoubleOrNull()
        val omcErr = when {
            omcTrim.isNotEmpty() && omcParsed == null -> "Enter a valid numeric OMC."
            else -> validateOmc(omcParsed)
        }

        val threshTrim = acceptanceThresholdRaw.trim()
        val threshParsed = threshTrim.toDoubleOrNull()
        val threshErr = when {
            threshTrim.isNotEmpty() && threshParsed == null -> "Enter a valid numeric acceptance %."
            else -> validateAcceptanceThreshold(threshParsed)
        }

        // Wet density, moisture content, dry density, and sand weight are removed from the
        // FDT raise form (computed separately in the Wet Density Calculator / Lab Reports),
        // so they are never mandatory when raising or saving an FDT record.
        val spotErrors = spots.associate { spot ->
            val effectiveDry = spot.fieldDryDensity
                ?: calculateDryDensity(spot.wetDensity, spot.moistureContentPct)
            spot.spotId to SpotValidationErrors(
                moistureError = validateMoistureContent(
                    value = spot.moistureContentPct,
                    required = false
                ),
                dryDensityError = validateDryDensity(
                    value = effectiveDry,
                    required = false,
                    wetDensity = spot.wetDensity
                ),
                wetDensityError = validateWetDensity(
                    value = spot.wetDensity,
                    required = false
                ),
                sandWeightError = validateSandWeight(
                    value = spot.sandWeightGrams,
                    required = false
                )
            )
        }

        return EntryValidationResult(
            projectNameError = validateProjectName(projectName),
            testLocationError = if (requireCompletedMeasurements) validateTestLocation(testLocation) else null,
            senderRefError = if (senderRefNumber.trim().isEmpty()) "Sender's Reference Number is required." else null,
            mddError = mddErr,
            omcError = omcErr,
            acceptanceThresholdError = threshErr,
            spotErrors = spotErrors
        )
    }

    /**
     * Automatically collects OCR-extracted Laboratory Test Report parameters into an FDT Register
     * record (updating MDD, OMC, field dry density, moisture, compaction %, spot PASS/FAIL verdicts,
     * overallResult, and lab report tracking fields).
     */
    fun applyLabReportToRecord(
        project: FdtProject?,
        record: FdtRecord,
        labReportNumber: String?,
        labReportStatus: LabReportStatus,
        labReportDate: String?,
        labFieldDensity: Double?,
        labCompactionPct: Double?,
        labReportNotes: String?,
        mdd: Double? = null,
        omc: Double? = null,
        wetDensity: Double? = null,
        moistureContentPct: Double? = null,
        applyToRegister: Boolean = true
    ): FdtRecord {
        val cleanNum = labReportNumber?.trim()?.ifBlank { null }
        val cleanDate = labReportDate?.trim()?.ifBlank { null }
        val cleanNotes = labReportNotes?.trim()?.ifBlank { null }

        val cleanDryInput = validPositiveDoubleOrNull(labFieldDensity)
        val cleanCompInput = validPositiveDoubleOrNull(labCompactionPct)

        if (!applyToRegister) {
            return record.copy(
                labReportNumber = cleanNum,
                labReportStatus = labReportStatus.name,
                labReportDate = cleanDate,
                labFieldDensity = cleanDryInput,
                labCompactionPct = cleanCompInput,
                labReportNotes = cleanNotes
            )
        }

        val effMdd = validPositiveDoubleOrNull(mdd ?: record.mdd)
        val effOmc = (omc ?: record.omc)?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 }
        val effWet = validPositiveDoubleOrNull(wetDensity)
        val effMoist = moistureContentPct?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 }
        val effDry = cleanDryInput ?: calculateDryDensity(effWet, effMoist)
        val effComp = cleanCompInput ?: calculateCompactionPct(effDry, effMdd)
        val threshold = validPositiveDoubleOrNull(record.acceptanceThreshold)
            ?: resolveAcceptanceThreshold(project, record.layerReference)

        val baseSpots = if (record.spots.isEmpty()) {
            listOf(
                FdtTestSpot(
                    spotChainage = record.resolvedLocation().takeIf { it != "-" }.orEmpty(),
                    spotPosition = record.side?.takeIf { it.isNotBlank() } ?: "CL",
                    testNo = 1
                )
            )
        } else {
            record.spots
        }

        val updatedSpots = baseSpots.mapIndexed { idx, spot ->
            val spotMdd = validPositiveDoubleOrNull(spot.mddOverride) ?: effMdd
            val nextWet = validPositiveDoubleOrNull(spot.wetDensity) ?: effWet
            val nextMoist = spot.moistureContentPct?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 } ?: effMoist
            val existingDry = validPositiveDoubleOrNull(spot.fieldDryDensity)
            val nextDry = if (idx == 0 && effDry != null) {
                effDry
            } else {
                existingDry ?: effDry ?: calculateDryDensity(nextWet, nextMoist)
            }
            val existingComp = validPositiveDoubleOrNull(spot.compactionPct)
            val nextComp = if (idx == 0 && effComp != null) {
                effComp
            } else {
                existingComp ?: calculateCompactionPct(nextDry, spotMdd) ?: effComp
            }
            val manualHint = if (spot.manualAssessed) spot.resultEnum else FdtResult.PENDING
            val (evalRes, manual) = evaluateSpotResult(nextComp, threshold, manualHint)
            spot.copy(
                wetDensity = nextWet,
                moistureContentPct = nextMoist,
                fieldDryDensity = nextDry,
                compactionPct = nextComp,
                result = evalRes.name,
                manualAssessed = manual
            )
        }

        val reqCount = record.requiredTests.toInt().coerceAtLeast(1)
        val overall = evaluateOverallResult(
            spots = updatedSpots,
            requiredTests = reqCount,
            status = record.statusEnum,
            hasConfiguredCriteria = threshold != null
        )

        return record.copy(
            mdd = effMdd,
            omc = effOmc,
            acceptanceThreshold = threshold ?: record.acceptanceThreshold,
            hasConfiguredCriteria = threshold != null || record.hasConfiguredCriteria,
            spots = updatedSpots,
            totalTestsDone = updatedSpots.size.toLong(),
            overallResult = overall.name,
            labReportNumber = cleanNum,
            labReportStatus = labReportStatus.name,
            labReportDate = cleanDate,
            labFieldDensity = effDry,
            labCompactionPct = effComp,
            labReportNotes = cleanNotes
        )
    }

    /**
     * Uploading a Soft Copy PDF/scan automatically sets status to
     * `SOFT COPY RECEIVED – ORIGINAL PENDING` and NEVER confirms physical original receipt.
     */
    fun applySoftCopyUploadToRecord(
        record: FdtRecord,
        attachment: SitePhotoAttachment,
        receivedDate: String,
        labReportNumber: String? = null,
        laboratoryName: String? = null,
        remarks: String? = null
    ): FdtRecord {
        val cleanLabNum = labReportNumber?.trim()?.takeIf { it.isNotBlank() } ?: record.labReportNumber
        val cleanLabName = laboratoryName?.trim()?.takeIf { it.isNotBlank() } ?: record.laboratoryName
        val mergedPhotos = (record.sitePhotos.filterNot { it.photoId == attachment.photoId } + attachment).take(20)
        val hasAlreadyOriginal = record.originalHardCopyStatusEnum == OriginalHardCopyStatus.YES && record.hasOriginalScan()
        val nextDocStatus = if (hasAlreadyOriginal) {
            if (record.originalVerificationStatusEnum == OriginalVerificationStatus.VERIFIED) {
                DocumentControlStatus.VERIFIED_ARCHIVED
            } else {
                DocumentControlStatus.ORIGINAL_RECEIVED_SCANNED_RECORDED
            }
        } else {
            DocumentControlStatus.SOFT_COPY_RECEIVED_ORIGINAL_PENDING
        }
        val nextOrigStatus = if (hasAlreadyOriginal) OriginalHardCopyStatus.YES.name else OriginalHardCopyStatus.PENDING.name
        val nextLabStatus = if (record.labReportStatusEnum == LabReportStatus.PENDING) {
            LabReportStatus.RECEIVED.name
        } else {
            record.labReportStatus
        }
        return record.copy(
            labReportNumber = cleanLabNum,
            laboratoryName = cleanLabName,
            labReportStatus = nextLabStatus,
            softCopyReceived = true,
            softCopyReceivedDate = receivedDate.trim(),
            softCopyFileName = attachment.fileName.ifBlank { attachment.caption.ifBlank { "SoftCopy_LabReport.pdf" } },
            softCopyAttachmentId = attachment.photoId,
            originalHardCopyStatus = nextOrigStatus,
            docControlStatus = nextDocStatus.name,
            docControllerRemarks = remarks?.trim()?.takeIf { it.isNotBlank() } ?: record.docControllerRemarks,
            sitePhotos = mergedPhotos
        )
    }

    /**
     * Physical Original Hard Copy receipt workflow:
     * Requires a scanned document/photo of the signed original AND confirmation by employee.
     * Records employee name, date & timestamp and sets `ORIGINAL RECEIVED – SCANNED & RECORDED`.
     */
    fun applyReceiveOriginalReportToRecord(
        record: FdtRecord,
        scanAttachment: SitePhotoAttachment,
        receivedByName: String,
        receivedByUid: String,
        receivedDate: String,
        receivedTimestamp: String,
        labReportNumber: String? = null,
        laboratoryName: String? = null,
        remarks: String? = null
    ): Result<FdtRecord> {
        if (scanAttachment.dataUri.isBlank()) {
            return Result.failure(IllegalArgumentException("A scan or photograph of the signed original laboratory report is required."))
        }
        if (receivedByName.isBlank()) {
            return Result.failure(IllegalArgumentException("Receiving employee name is required."))
        }
        val origAttachment = scanAttachment.copy(attachmentType = AttachmentKind.ORIGINAL_LAB_SCAN.name)
        val mergedPhotos = (record.sitePhotos.filterNot { it.photoId == origAttachment.photoId } + origAttachment).take(20)
        val cleanLabNum = labReportNumber?.trim()?.takeIf { it.isNotBlank() } ?: record.labReportNumber
        val cleanLabName = laboratoryName?.trim()?.takeIf { it.isNotBlank() } ?: record.laboratoryName
        return Result.success(
            record.copy(
                labReportNumber = cleanLabNum,
                laboratoryName = cleanLabName,
                originalHardCopyStatus = OriginalHardCopyStatus.YES.name,
                originalReceivedDate = receivedDate.trim(),
                originalReceivedTimestamp = receivedTimestamp.trim(),
                originalReceivedBy = receivedByName.trim(),
                originalReceivedByUid = receivedByUid.trim(),
                originalScanFileName = origAttachment.fileName.ifBlank { origAttachment.caption.ifBlank { "Original_Signed_Scan.jpg" } },
                originalScanAttachmentId = origAttachment.photoId,
                originalVerificationStatus = OriginalVerificationStatus.AWAITING_VERIFICATION.name,
                docControlStatus = DocumentControlStatus.ORIGINAL_RECEIVED_SCANNED_RECORDED.name,
                docControllerRemarks = remarks?.trim()?.takeIf { it.isNotBlank() } ?: record.docControllerRemarks,
                sitePhotos = mergedPhotos
            )
        )
    }

    fun applyOriginalVerificationToRecord(
        record: FdtRecord,
        verificationStatus: OriginalVerificationStatus,
        verifiedByName: String,
        verifiedDate: String,
        remarks: String? = null
    ): FdtRecord {
        val updated = record.copy(
            originalVerificationStatus = verificationStatus.name,
            originalVerifiedBy = verifiedByName.trim(),
            originalVerifiedDate = verifiedDate.trim(),
            docControllerRemarks = remarks?.trim()?.takeIf { it.isNotBlank() } ?: record.docControllerRemarks
        )
        return updated.copy(docControlStatus = updated.resolvedDocControlStatus().name)
    }

    fun applyConsultantApprovalToRecord(
        record: FdtRecord,
        approvalStatus: ConsultantApprovalStatus,
        approvedByName: String,
        approvedDate: String,
        remarks: String? = null
    ): FdtRecord {
        val nextRecordStatus = if (
            approvalStatus == ConsultantApprovalStatus.APPROVED &&
            (record.statusEnum == FdtStatus.SAVED || record.statusEnum == FdtStatus.SUBMITTED)
        ) {
            FdtStatus.REVIEWED.name
        } else {
            record.status
        }
        return record.copy(
            consultantApprovalStatus = approvalStatus.name,
            consultantApprovedBy = approvedByName.trim(),
            consultantApprovedDate = approvedDate.trim(),
            consultantApprovalRemarks = remarks?.trim()?.takeIf { it.isNotBlank() } ?: record.consultantApprovalRemarks,
            status = nextRecordStatus
        )
    }

    data class MaterialSerialAssignment(
        val categoryKey: String,
        val prefix: String,
        val nextNumber: Long,
        val formattedLabel: String
    )

    fun normalizeMaterialGroupLabel(materialOrLayer: String?): String {
        val raw = materialOrLayer?.trim().orEmpty()
        val lower = raw.lowercase()
        return when {
            lower.isBlank() -> "Embankment"
            lower.contains("wet mix") || lower.contains("wmm") -> "Wet Mix Macadam"
            lower.contains("road base") || lower.contains("aggregate base") -> "Road Base"
            lower.contains("subbase") || lower == "sb" || lower.contains("granular subbase") -> "Subbase"
            lower.contains("backfill") || lower.contains("back fill") -> "Backfilling"
            lower.contains("subgrade") -> "Subgrade"
            lower.contains("formation") -> "Formation"
            lower.contains("embankment") || lower.contains("emb") -> "Embankment"
            else -> raw
        }
    }

    fun materialCategoryKeyAndPrefix(materialOrLayer: String?): Pair<String, String> {
        val raw = materialOrLayer?.trim().orEmpty()
        val lower = raw.lowercase()
        return when {
            lower.contains("wet mix") || lower.contains("wmm") -> "WET_MIX" to "WMM"
            lower.contains("road base") || lower.contains("aggregate base") -> "ROAD_BASE" to "RB"
            lower.contains("subbase") || lower == "sb" || lower.contains("granular subbase") -> "SUBBASE" to "SB"
            lower.contains("backfill") || lower.contains("back fill") -> "BACKFILLING" to "BF"
            lower.contains("subgrade") -> "SUBGRADE" to "SG"
            lower.contains("formation") -> "FORMATION" to "FRM"
            lower.contains("embankment") || lower.contains("emb") || lower.isBlank() -> "EMBANKMENT" to "EMB"
            else -> {
                val letters = raw.uppercase().filter { it.isLetterOrDigit() }
                val key = letters.take(24).ifBlank { "GENERAL" }
                val prefix = letters.take(3).ifBlank { "MAT" }
                key to prefix
            }
        }
    }

    fun computeNextMaterialSerial(
        project: FdtProject?,
        existingRecords: List<FdtRecord>,
        materialOrLayer: String?
    ): MaterialSerialAssignment {
        val (key, prefix) = materialCategoryKeyAndPrefix(materialOrLayer)
        val projectMax = project?.materialSerialCounters?.get(key) ?: 0L
        val recordMax = existingRecords
            .filter { !it.archived }
            .mapNotNull { rec ->
                val (recKey, _) = materialCategoryKeyAndPrefix(rec.layerReference ?: rec.soilType)
                if (recKey != key) null
                else rec.materialSerialNumber ?: rec.materialSerialLabel
                    ?.substringAfterLast('-', "")
                    ?.toLongOrNull()
            }
            .maxOrNull() ?: 0L
        val nextNum = maxOf(projectMax, recordMax) + 1L
        val formatted = "$prefix-${nextNum.toString().padStart(3, '0')}"
        return MaterialSerialAssignment(
            categoryKey = key,
            prefix = prefix,
            nextNumber = nextNum,
            formattedLabel = formatted
        )
    }

    data class MoistureTinCalcResult(
        val waterMassGrams: Double?,
        val drySoilMassGrams: Double?,
        val moistureContentPct: Double?,
        val validationError: String? = null
    )

    fun calculateMoistureTinResult(
        wetSoilPlusTinGrams: Double?,
        drySoilPlusTinGrams: Double?,
        emptyTinGrams: Double?
    ): MoistureTinCalcResult {
        if (wetSoilPlusTinGrams == null && drySoilPlusTinGrams == null) {
            return MoistureTinCalcResult(null, null, null, null)
        }
        val tin = emptyTinGrams ?: 0.0
        if (tin < 0.0) {
            return MoistureTinCalcResult(null, null, null, "Empty tin mass cannot be negative.")
        }
        if (wetSoilPlusTinGrams == null || drySoilPlusTinGrams == null) {
            return MoistureTinCalcResult(null, null, null, null)
        }
        val water = ((wetSoilPlusTinGrams - drySoilPlusTinGrams) * 100.0).roundToInt() / 100.0
        val drySoil = ((drySoilPlusTinGrams - tin) * 100.0).roundToInt() / 100.0
        if (drySoil <= 0.0) {
            return MoistureTinCalcResult(water, null, null, "Dry soil + tin must exceed empty tin mass.")
        }
        if (water < 0.0) {
            return MoistureTinCalcResult(null, drySoil, null, "Wet soil + tin cannot be less than dry soil + tin.")
        }
        val moisturePct = calculateMoistureFromWeights(wetSoilPlusTinGrams - tin, drySoil)
        val err = validateMoistureContent(moisturePct, required = false)
        return MoistureTinCalcResult(
            waterMassGrams = water,
            drySoilMassGrams = drySoil,
            moistureContentPct = moisturePct,
            validationError = err
        )
    }

    /**
     * Generates theoretical Proctor compaction curve points (Moisture %, Dry Density g/cc)
     * using a parabolic model peaking at (OMC, MDD) suitable for visual QA/QC comparison.
     */
    fun generateProctorCurvePoints(
        mdd: Double,
        omc: Double,
        pointsCount: Int = 25
    ): List<Pair<Double, Double>> {
        if (mdd <= 0.0 || omc < 0.0 || mdd.isNaN() || omc.isNaN()) return emptyList()
        val steps = pointsCount.coerceAtLeast(5)
        val halfSpan = (omc * 0.65).coerceIn(4.0, 10.0)
        val startM = (omc - halfSpan).coerceAtLeast(0.5)
        val endM = (omc + halfSpan).coerceAtMost(45.0)
        if (endM <= startM) return listOf(omc to mdd)
        // Curvature so density drops ~0.16 to ~0.22 g/cc at +/- halfSpan from OMC
        val curvature = (0.18 / (halfSpan * halfSpan)).coerceAtLeast(0.002)
        return (0 until steps).map { idx ->
            val t = idx.toDouble() / (steps - 1).toDouble()
            val w = startM + t * (endM - startM)
            val diff = w - omc
            val gammaD = (mdd - curvature * diff * diff).coerceAtLeast(0.8)
            val roundedW = (w * 100.0).roundToInt() / 100.0
            val roundedD = (gammaD * 1000.0).roundToInt() / 1000.0
            roundedW to roundedD
        }
    }

    fun extractPerMaterialTrends(records: List<FdtRecord>): Map<String, List<SpotTrendPoint>> {
        val active = records
            .filter { !it.archived }
            .sortedWith(compareBy<FdtRecord> { it.testingDate }.thenBy { it.serialNumber })

        val grouped = linkedMapOf<String, MutableList<SpotTrendPoint>>()
        active.forEach { rec ->
            val materialLabel = normalizeMaterialGroupLabel(rec.layerReference ?: rec.soilType)
            rec.spots.forEach { spot ->
                val effMdd = spot.mddOverride ?: rec.mdd
                val effOmc = spot.omcOverride ?: rec.omc
                val dry = spot.fieldDryDensity ?: calculateDryDensity(spot.wetDensity, spot.moistureContentPct)
                if (dry != null || spot.wetDensity != null || spot.moistureContentPct != null || effOmc != null || effMdd != null) {
                    grouped.getOrPut(materialLabel) { mutableListOf() }.add(
                        SpotTrendPoint(
                            senderRefNumber = rec.senderRefNumber,
                            testingDate = rec.testingDate,
                            layerReference = materialLabel,
                            spotChainage = spot.spotChainage.ifBlank { rec.resolvedLocation() },
                            spotPosition = spot.spotPosition,
                            wetDensity = spot.wetDensity,
                            moistureContentPct = spot.moistureContentPct,
                            fieldDryDensity = dry,
                            mdd = effMdd,
                            omc = effOmc,
                            compactionPct = spot.compactionPct ?: calculateCompactionPct(dry, effMdd),
                            result = spot.resultEnum
                        )
                    )
                }
            }
        }
        return grouped
    }
}
