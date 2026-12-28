package com.example.domain

import com.example.model.AcceptanceCriteria
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtTestRecord
import com.example.model.FdtTestSpot
import com.example.model.FdtTestSpotRecord
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Civil engineering utility for Field Density Test (FDT) calculations:
 * - Wet density (mass/volume, sand cone, core cutter)
 * - Moisture content (direct soil weights and tin weights) & OMC deviation
 * - Field dry density
 * - Compaction percentage & Proctor test (MDD/OMC) specification comparison
 */
object DensityCalculator {

    data class SpotCompactionEvaluation(
        val fieldDryDensity: Double?,
        val maximumDryDensity: Double?,
        val compactionPct: Double?,
        val requiredThresholdPct: Double?,
        val status: FdtResult,
        val marginPct: Double?
    )

    data class ProctorComparisonResult(
        val wetDensityGcc: Double?,
        val moistureContentPct: Double?,
        val fieldDryDensityGcc: Double?,
        val proctorMddGcc: Double?,
        val proctorOmcPct: Double?,
        val compactionPct: Double?,
        val requiredCompactionPct: Double?,
        val compactionMarginPct: Double?,
        val moistureDeviationFromOmcPct: Double?,
        val moistureTolerancePct: Double?,
        val withinMoistureTolerance: Boolean?,
        val meetsCompactionRequirement: Boolean?,
        val status: FdtResult,
        val validationWarning: String? = null
    )

    /**
     * Wet Density (g/cc) = Wet Soil Mass (g) / Volume (cm³).
     * Rounded to 3 decimal places. Returns null when either input is missing, non-finite, or <= 0.
     */
    fun calculateWetDensity(
        wetMassGrams: Double?,
        volumeCc: Double?
    ): Double? {
        val cleanMass = FdtCalculations.validPositiveDoubleOrNull(wetMassGrams) ?: return null
        val cleanVol = FdtCalculations.validPositiveDoubleOrNull(volumeCc) ?: return null
        val raw = cleanMass / cleanVol
        return (raw * 1000.0).roundToInt() / 1000.0
    }

    /**
     * Sand Replacement / Sand Cone Wet Density (ASTM D1556 / BS 1377-9).
     */
    fun calculateWetDensitySandCone(
        wetSoilPlusTrayGrams: Double?,
        trayGrams: Double = 0.0,
        sandBeforeGrams: Double?,
        sandAfterGrams: Double?,
        sandInConeGrams: Double?,
        sandBulkDensityGcc: Double?
    ): FdtCalculations.InsideWetDensityResult =
        FdtCalculations.calculateInsideWetDensitySandReplacement(
            wetSoilPlusTrayGrams = wetSoilPlusTrayGrams,
            trayGrams = trayGrams,
            sandBeforeGrams = sandBeforeGrams,
            sandAfterGrams = sandAfterGrams,
            sandInConeGrams = sandInConeGrams,
            sandBulkDensityGcc = sandBulkDensityGcc
        )

    /**
     * Core Cutter Wet Density (BS 1377-9 / ASTM).
     */
    fun calculateWetDensityCoreCutter(
        cutterPlusWetSoilGrams: Double?,
        emptyCutterGrams: Double?,
        cutterVolumeCc: Double?
    ): FdtCalculations.InsideWetDensityResult =
        FdtCalculations.calculateInsideWetDensityCoreCutter(
            cutterPlusWetSoilGrams = cutterPlusWetSoilGrams,
            emptyCutterGrams = emptyCutterGrams,
            cutterVolumeCc = cutterVolumeCc
        )

    /**
     * Moisture Content (%) = ((Wet Soil Mass - Dry Soil Mass) / Dry Soil Mass) * 100.
     * Rounded to 1 decimal place. Returns null if inputs are non-finite, dry <= 0, or wet < dry.
     */
    fun calculateMoistureContent(
        wetSoilGrams: Double?,
        drySoilGrams: Double?
    ): Double? {
        if (wetSoilGrams == null || drySoilGrams == null ||
            wetSoilGrams.isNaN() || drySoilGrams.isNaN() ||
            wetSoilGrams.isInfinite() || drySoilGrams.isInfinite() ||
            drySoilGrams <= 0.0 || wetSoilGrams < drySoilGrams
        ) {
            return null
        }
        val raw = ((wetSoilGrams - drySoilGrams) / drySoilGrams) * 100.0
        return (raw * 10.0).roundToInt() / 10.0
    }

    /**
     * Moisture Content (%) from container/tin weights:
     *   w = ((Wet+Tin - Dry+Tin) / (Dry+Tin - Tin)) * 100
     */
    fun calculateMoistureContentFromTin(
        wetPlusTinGrams: Double?,
        dryPlusTinGrams: Double?,
        tinWeightGrams: Double = 0.0
    ): Double? {
        if (wetPlusTinGrams == null || dryPlusTinGrams == null ||
            wetPlusTinGrams.isNaN() || dryPlusTinGrams.isNaN() || tinWeightGrams.isNaN() ||
            wetPlusTinGrams.isInfinite() || dryPlusTinGrams.isInfinite() || tinWeightGrams.isInfinite() ||
            tinWeightGrams < 0.0
        ) {
            return null
        }
        val netWet = wetPlusTinGrams - tinWeightGrams
        val netDry = dryPlusTinGrams - tinWeightGrams
        return calculateMoistureContent(netWet, netDry)
    }

    /**
     * Moisture deviation relative to Proctor Optimum Moisture Content:
     *   deviation = fieldMoisturePct - optimumMoisturePct
     */
    fun calculateMoistureDeviationPct(
        fieldMoisturePct: Double?,
        optimumMoisturePct: Double?
    ): Double? {
        if (fieldMoisturePct == null || optimumMoisturePct == null ||
            fieldMoisturePct.isNaN() || optimumMoisturePct.isNaN() ||
            fieldMoisturePct.isInfinite() || optimumMoisturePct.isInfinite() ||
            fieldMoisturePct < 0.0 || optimumMoisturePct < 0.0
        ) {
            return null
        }
        val diff = fieldMoisturePct - optimumMoisturePct
        return (diff * 10.0).roundToInt() / 10.0
    }

    /**
     * Computes Compaction (%) = (Field Dry Density / Maximum Dry Density) * 100.
     * Returns null when either input is null, non-finite, or <= 0.
     */
    fun calculateCompactionPercentage(
        fieldDryDensity: Double?,
        maximumDryDensity: Double?
    ): Double? {
        if (fieldDryDensity == null || maximumDryDensity == null ||
            fieldDryDensity.isNaN() || maximumDryDensity.isNaN() ||
            fieldDryDensity.isInfinite() || maximumDryDensity.isInfinite() ||
            fieldDryDensity <= 0.0 || maximumDryDensity <= 0.0
        ) {
            return null
        }
        val raw = (fieldDryDensity / maximumDryDensity) * 100.0
        return (raw * 10.0).roundToInt() / 10.0
    }

    /**
     * Computes Field Dry Density (g/cc) = Wet Density / (1 + Moisture Content / 100).
     */
    fun calculateFieldDryDensity(
        wetDensity: Double?,
        moistureContentPct: Double?
    ): Double? = FdtCalculations.calculateDryDensity(wetDensity, moistureContentPct)

    /**
     * Compares achieved compaction percentage against project-specific threshold parameter.
     * Returns PENDING when required test data or threshold is missing/invalid.
     */
    fun evaluateCompactionStatus(
        compactionPct: Double?,
        requiredThresholdPct: Double?
    ): FdtResult {
        val cleanComp = FdtCalculations.validPositiveDoubleOrNull(compactionPct) ?: return FdtResult.PENDING
        val cleanThreshold = FdtCalculations.validPositiveDoubleOrNull(requiredThresholdPct) ?: return FdtResult.PENDING
        return if (cleanComp >= cleanThreshold) FdtResult.PASS else FdtResult.FAIL
    }

    /**
     * Full Proctor test comparison evaluating field wet density / dry density / moisture content
     * against laboratory Proctor Maximum Dry Density (MDD), Optimum Moisture Content (OMC),
     * required minimum compaction %, and optional OMC moisture tolerance (+/- %).
     */
    fun compareWithProctorTest(
        wetDensityGcc: Double?,
        moistureContentPct: Double?,
        proctorMddGcc: Double?,
        proctorOmcPct: Double? = null,
        requiredCompactionPct: Double? = null,
        moistureTolerancePct: Double? = null,
        fieldDryDensityOverrideGcc: Double? = null,
        enforceMoistureTolerance: Boolean = false
    ): ProctorComparisonResult {
        val cleanWet = FdtCalculations.validPositiveDoubleOrNull(wetDensityGcc)
        val cleanMoist = moistureContentPct?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 }
        val cleanMdd = FdtCalculations.validPositiveDoubleOrNull(proctorMddGcc)
        val cleanOmc = proctorOmcPct?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 }
        val cleanRequired = FdtCalculations.validPositiveDoubleOrNull(requiredCompactionPct)
        val cleanTol = moistureTolerancePct?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 }

        val fieldDry = FdtCalculations.validPositiveDoubleOrNull(fieldDryDensityOverrideGcc)
            ?: calculateFieldDryDensity(cleanWet, cleanMoist)
        val compactionPct = calculateCompactionPercentage(fieldDry, cleanMdd)
        val marginPct = if (compactionPct != null && cleanRequired != null) {
            ((compactionPct - cleanRequired) * 10.0).roundToInt() / 10.0
        } else null

        val moistureDev = calculateMoistureDeviationPct(cleanMoist, cleanOmc)
        val withinTol = if (moistureDev != null && cleanTol != null) {
            abs(moistureDev) <= cleanTol + 1e-6
        } else null

        val meetsCompaction = if (compactionPct != null && cleanRequired != null) {
            compactionPct >= cleanRequired
        } else null

        val status = when {
            meetsCompaction == null -> FdtResult.PENDING
            !meetsCompaction -> FdtResult.FAIL
            enforceMoistureTolerance && withinTol == false -> FdtResult.FAIL
            else -> FdtResult.PASS
        }

        val warning = FdtCalculations.validateWetDensity(cleanWet, required = false)
            ?: FdtCalculations.validateMoistureContent(cleanMoist, required = false)
            ?: FdtCalculations.validateMdd(cleanMdd)
            ?: FdtCalculations.validateOmc(cleanOmc)
            ?: FdtCalculations.validateDryDensity(fieldDry, required = false, wetDensity = cleanWet)

        return ProctorComparisonResult(
            wetDensityGcc = cleanWet,
            moistureContentPct = cleanMoist,
            fieldDryDensityGcc = fieldDry,
            proctorMddGcc = cleanMdd,
            proctorOmcPct = cleanOmc,
            compactionPct = compactionPct,
            requiredCompactionPct = cleanRequired,
            compactionMarginPct = marginPct,
            moistureDeviationFromOmcPct = moistureDev,
            moistureTolerancePct = cleanTol,
            withinMoistureTolerance = withinTol,
            meetsCompactionRequirement = meetsCompaction,
            status = status,
            validationWarning = warning
        )
    }

    /**
     * Resolves the project-specific threshold parameter for a record/layer.
     */
    fun resolveProjectThreshold(
        project: FdtProject?,
        record: FdtRecord,
        thresholdOverridePct: Double? = null
    ): Double? =
        FdtCalculations.validPositiveDoubleOrNull(thresholdOverridePct)
            ?: FdtCalculations.validPositiveDoubleOrNull(record.acceptanceThreshold)
            ?: FdtCalculations.resolveAcceptanceThreshold(project, record.layerReference ?: record.soilType)

    /**
     * Evaluates a single test spot against record MDD and project threshold.
     */
    fun evaluateSpot(
        spot: FdtTestSpot,
        recordMdd: Double?,
        requiredThresholdPct: Double?
    ): SpotCompactionEvaluation {
        val effMdd = FdtCalculations.validPositiveDoubleOrNull(spot.mddOverride ?: recordMdd)
        val effDry = FdtCalculations.validPositiveDoubleOrNull(spot.fieldDryDensity)
            ?: calculateFieldDryDensity(spot.wetDensity, spot.moistureContentPct)
        val computedComp = calculateCompactionPercentage(effDry, effMdd)
            ?: FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
        val status = if (spot.manualAssessed && FdtCalculations.validPositiveDoubleOrNull(requiredThresholdPct) == null) {
            spot.resultEnum
        } else {
            evaluateCompactionStatus(computedComp, requiredThresholdPct)
        }
        val margin = if (computedComp != null && requiredThresholdPct != null && requiredThresholdPct > 0.0) {
            ((computedComp - requiredThresholdPct) * 10.0).roundToInt() / 10.0
        } else null
        return SpotCompactionEvaluation(
            fieldDryDensity = effDry,
            maximumDryDensity = effMdd,
            compactionPct = computedComp,
            requiredThresholdPct = requiredThresholdPct,
            status = status,
            marginPct = margin
        )
    }

    /**
     * Evaluates a schema-aligned test spot against its parent [FdtTestRecord] and optional [AcceptanceCriteria].
     */
    fun evaluateSchemaSpot(
        spot: FdtTestSpotRecord,
        record: FdtTestRecord,
        criteria: AcceptanceCriteria? = null,
        enforceMoistureTolerance: Boolean = false
    ): ProctorComparisonResult {
        val effMdd = spot.mddOverride ?: record.mdd
        val effOmc = spot.omcOverride ?: record.omc
        val reqPct = criteria?.minCompactionPct ?: record.acceptanceThreshold
        return compareWithProctorTest(
            wetDensityGcc = spot.wetDensity,
            moistureContentPct = spot.moistureContentPct,
            proctorMddGcc = effMdd,
            proctorOmcPct = effOmc,
            requiredCompactionPct = reqPct,
            moistureTolerancePct = criteria?.moistureTolerancePct,
            fieldDryDensityOverrideGcc = spot.fieldDryDensity,
            enforceMoistureTolerance = enforceMoistureTolerance
        )
    }

    /**
     * Recalculates all spots of a schema-aligned [FdtTestRecord] against [AcceptanceCriteria]
     * and returns the updated [FdtTestRecord] with evaluated spot & overall statuses.
     */
    fun evaluateSchemaRecord(
        record: FdtTestRecord,
        criteria: AcceptanceCriteria? = null,
        enforceMoistureTolerance: Boolean = false
    ): FdtTestRecord {
        val threshold = criteria?.minCompactionPct ?: record.acceptanceThreshold
        val updatedSpots = record.spots.map { spot ->
            val eval = evaluateSchemaSpot(spot, record, criteria, enforceMoistureTolerance)
            val resolvedStatus = if (spot.manualAssessed && criteria == null) {
                spot.resultEnum
            } else {
                eval.status
            }
            spot.copy(
                fieldDryDensity = eval.fieldDryDensityGcc ?: spot.fieldDryDensity,
                compactionPct = eval.compactionPct ?: spot.compactionPct,
                result = resolvedStatus.name
            )
        }
        val overall = FdtCalculations.evaluateOverallResult(
            spots = updatedSpots.map { it.toFdtTestSpot() },
            requiredTests = record.requiredTests.coerceAtLeast(1),
            status = record.statusEnum,
            hasConfiguredCriteria = record.hasConfiguredCriteria || criteria != null
        )
        return record.copy(
            acceptanceCriteriaId = criteria?.id ?: record.acceptanceCriteriaId,
            acceptanceThreshold = threshold,
            hasConfiguredCriteria = record.hasConfiguredCriteria || criteria != null,
            spots = updatedSpots,
            totalTestsDone = updatedSpots.size,
            overallResult = overall.name
        )
    }

    /**
     * Recalculates compaction percentages for every spot in [record] and updates
     * spot and overall PASS / FAIL / PENDING status based on project-specific threshold parameters.
     */
    fun evaluateAndApplyToRecord(
        project: FdtProject?,
        record: FdtRecord,
        thresholdOverridePct: Double? = null
    ): FdtRecord {
        val threshold = resolveProjectThreshold(project, record, thresholdOverridePct)
        val updatedSpots = record.spots.map { spot ->
            val eval = evaluateSpot(spot, record.mdd, threshold)
            spot.copy(
                fieldDryDensity = eval.fieldDryDensity ?: spot.fieldDryDensity,
                compactionPct = eval.compactionPct,
                result = eval.status.name
            )
        }
        val overall = FdtCalculations.evaluateOverallResult(
            spots = updatedSpots,
            requiredTests = record.requiredTests.toInt().coerceAtLeast(1),
            status = record.statusEnum,
            hasConfiguredCriteria = threshold != null
        )
        return record.copy(
            acceptanceThreshold = threshold ?: record.acceptanceThreshold,
            hasConfiguredCriteria = threshold != null || record.hasConfiguredCriteria,
            spots = updatedSpots,
            totalTestsDone = updatedSpots.size.toLong(),
            overallResult = overall.name
        )
    }
}

