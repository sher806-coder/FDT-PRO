package com.example.model

import java.util.UUID

/**
 * Soil layer classification and specification defaults matching PostgreSQL `public.layer_types`.
 */
data class SoilLayerType(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String = "",
    val layerName: String = "",
    val defaultSoilType: String? = null,
    val typicalThicknessMm: Double? = null,
    val fdtRequired: Boolean = true,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val createdBy: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    fun toSqlMap(): Map<String, Any> = buildMap {
        put("id", id)
        put("project_id", projectId)
        put("layer_name", layerName.trim().take(120))
        defaultSoilType?.trim()?.takeIf { it.isNotBlank() }?.let { put("default_soil_type", it) }
        typicalThicknessMm?.takeIf { it > 0.0 }?.let { put("typical_thickness_mm", it) }
        put("fdt_required", fdtRequired)
        put("sort_order", sortOrder)
        put("archived", archived)
        createdBy?.takeIf { it.isNotBlank() }?.let { put("created_by", it) }
        createdAt?.takeIf { it.isNotBlank() }?.let { put("created_at", it) }
        updatedAt?.takeIf { it.isNotBlank() }?.let { put("updated_at", it) }
    }
}

/**
 * Project and layer compaction acceptance criteria matching PostgreSQL `public.acceptance_criteria`.
 */
data class AcceptanceCriteria(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String = "",
    val layerTypeId: String? = null,
    val layerName: String = "",
    val minCompactionPct: Double = 95.0,
    val moistureTolerancePct: Double? = null,
    val maxLiftThicknessMm: Double? = null,
    val testingStandard: String = FdtTestingStandard.ASTM.code,
    val specClauseReference: String? = null,
    val notes: String? = null,
    val effectiveFrom: String? = null,
    val createdBy: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    val testingStandardEnum: FdtTestingStandard
        get() = FdtTestingStandard.fromRaw(testingStandard)

    fun isCompactionSatisfied(compactionPct: Double?): Boolean? {
        val clean = compactionPct?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 } ?: return null
        return clean >= minCompactionPct
    }

    fun isMoistureWithinTolerance(fieldMoisturePct: Double?, omcPct: Double?): Boolean? {
        val tol = moistureTolerancePct?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 } ?: return null
        val field = fieldMoisturePct?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 } ?: return null
        val omc = omcPct?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 } ?: return null
        return kotlin.math.abs(field - omc) <= tol + 1e-6
    }

    fun toSqlMap(): Map<String, Any> = buildMap {
        put("id", id)
        put("project_id", projectId)
        layerTypeId?.takeIf { it.isNotBlank() }?.let { put("layer_type_id", it) }
        put("layer_name", layerName.trim().take(120))
        put("min_compaction_pct", minCompactionPct.coerceIn(50.0, 120.0))
        moistureTolerancePct?.takeIf { it >= 0.0 }?.let { put("moisture_tolerance_pct", it) }
        maxLiftThicknessMm?.takeIf { it > 0.0 }?.let { put("max_lift_thickness_mm", it) }
        put("testing_standard", testingStandardEnum.code)
        specClauseReference?.trim()?.takeIf { it.isNotBlank() }?.let { put("spec_clause_reference", it) }
        notes?.trim()?.takeIf { it.isNotBlank() }?.let { put("notes", it) }
        effectiveFrom?.trim()?.takeIf { it.isNotBlank() }?.let { put("effective_from", it) }
        createdBy?.takeIf { it.isNotBlank() }?.let { put("created_by", it) }
        createdAt?.takeIf { it.isNotBlank() }?.let { put("created_at", it) }
        updatedAt?.takeIf { it.isNotBlank() }?.let { put("updated_at", it) }
    }
}

/**
 * Individual field density spot measurement matching PostgreSQL `public.fdt_test_spots`.
 */
data class FdtTestSpotRecord(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String = "",
    val fdtRecordId: String = "",
    val testNo: Int = 1,
    val spotChainage: String = "",
    val spotPosition: String? = null,
    val offsetDistance: String? = null,
    val depthMm: Double? = null,
    val zone: String? = null,
    val sheetNo: String? = null,
    val trenchNo: String? = null,
    val wetDensity: Double? = null,
    val sandWeightGrams: Double? = null,
    val moistureContentPct: Double? = null,
    val fieldDryDensity: Double? = null,
    val mddOverride: Double? = null,
    val omcOverride: Double? = null,
    val compactionPct: Double? = null,
    val result: String = FdtResult.PENDING.name,
    val manualAssessed: Boolean = false,
    val remarks: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
) {
    val resultEnum: FdtResult
        get() = FdtResult.fromRaw(result)

    fun toSqlMap(): Map<String, Any> = buildMap {
        put("id", id)
        put("project_id", projectId)
        put("fdt_record_id", fdtRecordId)
        put("test_no", testNo.coerceAtLeast(1))
        put("spot_chainage", spotChainage.trim().take(80).ifBlank { "-" })
        spotPosition?.trim()?.takeIf { it.isNotBlank() }?.let { put("spot_position", it) }
        offsetDistance?.trim()?.takeIf { it.isNotBlank() }?.let { put("offset_distance", it) }
        depthMm?.takeIf { it >= 0.0 }?.let { put("depth_mm", it) }
        zone?.trim()?.takeIf { it.isNotBlank() }?.let { put("zone", it) }
        sheetNo?.trim()?.takeIf { it.isNotBlank() }?.let { put("sheet_no", it) }
        trenchNo?.trim()?.takeIf { it.isNotBlank() }?.let { put("trench_no", it) }
        wetDensity?.takeIf { it > 0.0 }?.let { put("wet_density", it) }
        sandWeightGrams?.takeIf { it >= 0.0 }?.let { put("sand_weight_grams", it) }
        moistureContentPct?.takeIf { it in 0.0..100.0 }?.let { put("moisture_content_pct", it) }
        fieldDryDensity?.takeIf { it > 0.0 }?.let { put("field_dry_density", it) }
        mddOverride?.takeIf { it > 0.0 }?.let { put("mdd_override", it) }
        omcOverride?.takeIf { it in 0.0..100.0 }?.let { put("omc_override", it) }
        compactionPct?.takeIf { it in 0.0..200.0 }?.let { put("compaction_pct", it) }
        put("result", resultEnum.name)
        put("manual_assessed", manualAssessed)
        remarks?.trim()?.takeIf { it.isNotBlank() }?.let { put("remarks", it) }
        createdAt?.takeIf { it.isNotBlank() }?.let { put("created_at", it) }
        updatedAt?.takeIf { it.isNotBlank() }?.let { put("updated_at", it) }
    }

    fun toFdtTestSpot(): FdtTestSpot = FdtTestSpot(
        spotId = id,
        spotChainage = spotChainage,
        spotPosition = spotPosition?.ifBlank { null } ?: offsetDistance.orEmpty().ifBlank { "L" },
        mddOverride = mddOverride,
        omcOverride = omcOverride,
        fieldDryDensity = fieldDryDensity,
        compactionPct = compactionPct,
        result = resultEnum.name,
        manualAssessed = manualAssessed,
        remarks = remarks.orEmpty(),
        wetDensity = wetDensity,
        moistureContentPct = moistureContentPct,
        sandWeightGrams = sandWeightGrams,
        zone = zone.orEmpty(),
        sheetNo = sheetNo.orEmpty(),
        trenchNo = trenchNo.orEmpty(),
        testNo = testNo
    )
}

/**
 * Main FDT register record matching PostgreSQL `public.fdt_records`.
 */
data class FdtTestRecord(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String = "",
    val packageId: String? = null,
    val roadStructureId: String? = null,
    val layerTypeId: String? = null,
    val acceptanceCriteriaId: String? = null,
    val importBatchId: String? = null,
    val serialNumber: Int = 1,
    val testingDate: String = "",
    val testRequestNumber: String? = null,
    val wirNumber: String? = null,
    val senderRefNumber: String = "",
    val fdtReportNumber: String? = null,
    val laboratoryName: String? = null,
    val materialSerialLabel: String? = null,
    val qualityTestReportRef: String? = null,
    val packageName: String? = null,
    val roadStructure: String? = null,
    val chainageFrom: String? = null,
    val chainageTo: String? = null,
    val locationDisplay: String? = null,
    val side: String? = null,
    val layerRefNo: String? = null,
    val layerReference: String? = null,
    val soilType: String? = null,
    val layerThicknessMm: Double? = null,
    val testMethod: String = FdtTestingStandard.ASTM.code,
    val mdd: Double? = null,
    val omc: Double? = null,
    val acceptanceThreshold: Double = 95.0,
    val hasConfiguredCriteria: Boolean = true,
    val requiredTests: Int = 1,
    val totalTestsDone: Int = 0,
    val overallResult: String = FdtResult.PENDING.name,
    val testCategory: String = FdtTestCategory.REGULAR.name,
    val status: String = FdtStatus.SAVED.name,
    val retestCount: Int = 0,
    val remarks: String? = null,
    val labReportNumber: String? = null,
    val labReportStatus: String = LabReportStatus.PENDING.name,
    val labReportDate: String? = null,
    val labFieldDensity: Double? = null,
    val labCompactionPct: Double? = null,
    val labReportNotes: String? = null,
    val consultantApprovalStatus: String = ConsultantApprovalStatus.PENDING.name,
    val consultantApprovedBy: String? = null,
    val consultantApprovedDate: String? = null,
    val consultantApprovalRemarks: String? = null,
    val softCopyReceived: Boolean = false,
    val softCopyReceivedDate: String? = null,
    val softCopyFileName: String? = null,
    val originalHardCopyStatus: String = OriginalHardCopyStatus.NO.name,
    val originalReceivedDate: String? = null,
    val originalReceivedTimestamp: String? = null,
    val originalReceivedBy: String? = null,
    val originalReceivedByUid: String? = null,
    val originalScanFileName: String? = null,
    val originalVerificationStatus: String = OriginalVerificationStatus.NOT_APPLICABLE.name,
    val originalVerifiedBy: String? = null,
    val originalVerifiedDate: String? = null,
    val docControlStatus: String = DocumentControlStatus.MISSING_SOFT_COPY.name,
    val docControllerRemarks: String? = null,
    val archived: Boolean = false,
    val createdBy: String = "",
    val modifiedBy: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val spots: List<FdtTestSpotRecord> = emptyList()
) {
    val testingStandardEnum: FdtTestingStandard
        get() = FdtTestingStandard.fromRaw(testMethod)

    val overallResultEnum: FdtResult
        get() = FdtResult.fromRaw(overallResult)

    val testCategoryEnum: FdtTestCategory
        get() = FdtTestCategory.fromRaw(testCategory)

    val statusEnum: FdtStatus
        get() = FdtStatus.fromRaw(status)

    fun toSqlMap(): Map<String, Any> = buildMap {
        put("id", id)
        put("project_id", projectId)
        packageId?.takeIf { it.isNotBlank() }?.let { put("package_id", it) }
        roadStructureId?.takeIf { it.isNotBlank() }?.let { put("road_structure_id", it) }
        layerTypeId?.takeIf { it.isNotBlank() }?.let { put("layer_type_id", it) }
        acceptanceCriteriaId?.takeIf { it.isNotBlank() }?.let { put("acceptance_criteria_id", it) }
        importBatchId?.takeIf { it.isNotBlank() }?.let { put("import_batch_id", it) }
        put("serial_number", serialNumber.coerceAtLeast(0))
        put("testing_date", testingDate.trim().ifBlank { "1970-01-01" })
        testRequestNumber?.trim()?.takeIf { it.isNotBlank() }?.let { put("test_request_number", it) }
        wirNumber?.trim()?.takeIf { it.isNotBlank() }?.let { put("wir_number", it) }
        put("sender_ref_number", senderRefNumber.trim().take(100))
        fdtReportNumber?.trim()?.takeIf { it.isNotBlank() }?.let { put("fdt_report_number", it) }
        laboratoryName?.trim()?.takeIf { it.isNotBlank() }?.let { put("laboratory_name", it) }
        materialSerialLabel?.trim()?.takeIf { it.isNotBlank() }?.let { put("material_serial_label", it) }
        qualityTestReportRef?.trim()?.takeIf { it.isNotBlank() }?.let { put("quality_test_report_ref", it) }
        packageName?.trim()?.takeIf { it.isNotBlank() }?.let { put("package_name", it) }
        roadStructure?.trim()?.takeIf { it.isNotBlank() }?.let { put("road_structure", it) }
        chainageFrom?.trim()?.takeIf { it.isNotBlank() }?.let { put("chainage_from", it) }
        chainageTo?.trim()?.takeIf { it.isNotBlank() }?.let { put("chainage_to", it) }
        locationDisplay?.trim()?.takeIf { it.isNotBlank() }?.let { put("location_display", it) }
        side?.trim()?.takeIf { it.isNotBlank() }?.let { put("side", it) }
        layerRefNo?.trim()?.takeIf { it.isNotBlank() }?.let { put("layer_ref_no", it) }
        layerReference?.trim()?.takeIf { it.isNotBlank() }?.let { put("layer_reference", it) }
        soilType?.trim()?.takeIf { it.isNotBlank() }?.let { put("soil_type", it) }
        layerThicknessMm?.takeIf { it >= 0.0 }?.let { put("layer_thickness_mm", it) }
        put("test_method", testingStandardEnum.code)
        mdd?.takeIf { it > 0.0 && it <= 10.0 }?.let { put("mdd", it) }
        omc?.takeIf { it in 0.0..100.0 }?.let { put("omc", it) }
        put("acceptance_threshold", acceptanceThreshold.coerceIn(50.0, 120.0))
        put("has_configured_criteria", hasConfiguredCriteria)
        put("required_tests", requiredTests.coerceAtLeast(0))
        put("total_tests_done", totalTestsDone.coerceAtLeast(0))
        put("overall_result", overallResultEnum.name)
        put("test_category", testCategoryEnum.name)
        put("status", statusEnum.name)
        put("retest_count", retestCount.coerceAtLeast(0))
        remarks?.trim()?.takeIf { it.isNotBlank() }?.let { put("remarks", it) }
        labReportNumber?.trim()?.takeIf { it.isNotBlank() }?.let { put("lab_report_number", it) }
        put("lab_report_status", LabReportStatus.fromRaw(labReportStatus).name)
        labReportDate?.trim()?.takeIf { it.isNotBlank() }?.let { put("lab_report_date", it) }
        labFieldDensity?.takeIf { it > 0.0 && it <= 10.0 }?.let { put("lab_field_density", it) }
        labCompactionPct?.takeIf { it in 0.0..200.0 }?.let { put("lab_compaction_pct", it) }
        labReportNotes?.trim()?.takeIf { it.isNotBlank() }?.let { put("lab_report_notes", it) }
        put("consultant_approval_status", ConsultantApprovalStatus.fromRaw(consultantApprovalStatus).name)
        consultantApprovedBy?.trim()?.takeIf { it.isNotBlank() }?.let { put("consultant_approved_by", it) }
        consultantApprovedDate?.trim()?.takeIf { it.isNotBlank() }?.let { put("consultant_approved_date", it) }
        consultantApprovalRemarks?.trim()?.takeIf { it.isNotBlank() }?.let { put("consultant_approval_remarks", it) }
        put("soft_copy_received", softCopyReceived)
        softCopyReceivedDate?.trim()?.takeIf { it.isNotBlank() }?.let { put("soft_copy_received_date", it) }
        softCopyFileName?.trim()?.takeIf { it.isNotBlank() }?.let { put("soft_copy_file_name", it) }
        put("original_hard_copy_status", OriginalHardCopyStatus.fromRaw(originalHardCopyStatus).name)
        originalReceivedDate?.trim()?.takeIf { it.isNotBlank() }?.let { put("original_received_date", it) }
        originalReceivedTimestamp?.trim()?.takeIf { it.isNotBlank() }?.let { put("original_received_timestamp", it) }
        originalReceivedBy?.trim()?.takeIf { it.isNotBlank() }?.let { put("original_received_by", it) }
        originalReceivedByUid?.trim()?.takeIf { it.isNotBlank() }?.let { put("original_received_by_uid", it) }
        originalScanFileName?.trim()?.takeIf { it.isNotBlank() }?.let { put("original_scan_file_name", it) }
        put("original_verification_status", OriginalVerificationStatus.fromRaw(originalVerificationStatus).name)
        originalVerifiedBy?.trim()?.takeIf { it.isNotBlank() }?.let { put("original_verified_by", it) }
        originalVerifiedDate?.trim()?.takeIf { it.isNotBlank() }?.let { put("original_verified_date", it) }
        put("doc_control_status", DocumentControlStatus.fromRaw(docControlStatus).name)
        docControllerRemarks?.trim()?.takeIf { it.isNotBlank() }?.let { put("doc_controller_remarks", it) }
        put("archived", archived)
        put("created_by", createdBy)
        modifiedBy?.takeIf { it.isNotBlank() }?.let { put("modified_by", it) }
        createdAt?.takeIf { it.isNotBlank() }?.let { put("created_at", it) }
        updatedAt?.takeIf { it.isNotBlank() }?.let { put("updated_at", it) }
    }

    fun toFdtRecord(): FdtRecord = FdtRecord(
        id = id,
        projectId = projectId,
        serialNumber = serialNumber.toLong(),
        testingDate = testingDate,
        wirNumber = wirNumber,
        senderRefNumber = senderRefNumber,
        packageName = packageName,
        roadStructure = roadStructure,
        chainageFrom = chainageFrom,
        chainageTo = chainageTo,
        locationDisplay = locationDisplay,
        side = side,
        requiredTests = requiredTests.toLong(),
        totalTestsDone = totalTestsDone.toLong(),
        layerRefNo = layerRefNo,
        layerReference = layerReference,
        soilType = soilType,
        layerThicknessMm = layerThicknessMm,
        mdd = mdd,
        omc = omc,
        acceptanceThreshold = acceptanceThreshold,
        hasConfiguredCriteria = hasConfiguredCriteria,
        overallResult = overallResultEnum.name,
        testCategory = testCategoryEnum.name,
        status = statusEnum.name,
        remarks = remarks,
        spots = spots.map { it.toFdtTestSpot() },
        importBatchId = importBatchId,
        labReportNumber = labReportNumber,
        labReportStatus = labReportStatus,
        labReportDate = labReportDate,
        labFieldDensity = labFieldDensity,
        labCompactionPct = labCompactionPct,
        labReportNotes = labReportNotes,
        fdtReportNumber = fdtReportNumber,
        laboratoryName = laboratoryName,
        testMethod = testingStandardEnum.code,
        materialSerialLabel = materialSerialLabel,
        qualityTestReportRef = qualityTestReportRef,
        consultantApprovalStatus = consultantApprovalStatus,
        consultantApprovedBy = consultantApprovedBy,
        consultantApprovedDate = consultantApprovedDate,
        consultantApprovalRemarks = consultantApprovalRemarks,
        softCopyReceived = softCopyReceived,
        softCopyReceivedDate = softCopyReceivedDate,
        softCopyFileName = softCopyFileName,
        originalHardCopyStatus = originalHardCopyStatus,
        originalReceivedDate = originalReceivedDate,
        originalReceivedTimestamp = originalReceivedTimestamp,
        originalReceivedBy = originalReceivedBy,
        originalReceivedByUid = originalReceivedByUid,
        originalScanFileName = originalScanFileName,
        originalVerificationStatus = originalVerificationStatus,
        originalVerifiedBy = originalVerifiedBy,
        originalVerifiedDate = originalVerifiedDate,
        docControlStatus = docControlStatus,
        docControllerRemarks = docControllerRemarks,
        archived = archived,
        createdBy = createdBy,
        modifiedBy = modifiedBy
    )
}

fun FdtTestSpot.toFdtTestSpotRecord(
    projectId: String,
    fdtRecordId: String,
    defaultTestNo: Int = 1,
    offsetDistance: String? = null,
    depthMm: Double? = null
): FdtTestSpotRecord = FdtTestSpotRecord(
    id = spotId.ifBlank { UUID.randomUUID().toString() },
    projectId = projectId,
    fdtRecordId = fdtRecordId,
    testNo = (testNo ?: defaultTestNo).coerceAtLeast(1),
    spotChainage = spotChainage,
    spotPosition = spotPosition.takeIf { it.isNotBlank() },
    offsetDistance = offsetDistance?.takeIf { it.isNotBlank() },
    depthMm = depthMm,
    zone = zone.takeIf { it.isNotBlank() },
    sheetNo = sheetNo.takeIf { it.isNotBlank() },
    trenchNo = trenchNo.takeIf { it.isNotBlank() },
    wetDensity = wetDensity,
    sandWeightGrams = sandWeightGrams,
    moistureContentPct = moistureContentPct,
    fieldDryDensity = fieldDryDensity,
    mddOverride = mddOverride,
    omcOverride = omcOverride,
    compactionPct = compactionPct,
    result = resultEnum.name,
    manualAssessed = manualAssessed,
    remarks = remarks.takeIf { it.isNotBlank() }
)

fun FdtRecord.toFdtTestRecord(
    packageId: String? = null,
    roadStructureId: String? = null,
    layerTypeId: String? = null,
    acceptanceCriteriaId: String? = null,
    testRequestNumber: String? = null
): FdtTestRecord {
    val recordId = id.ifBlank { UUID.randomUUID().toString() }
    val mappedSpots = spots.mapIndexed { idx, spot ->
        spot.toFdtTestSpotRecord(
            projectId = projectId,
            fdtRecordId = recordId,
            defaultTestNo = idx + 1,
            offsetDistance = side,
            depthMm = layerThicknessMm
        )
    }
    return FdtTestRecord(
        id = recordId,
        projectId = projectId,
        packageId = packageId,
        roadStructureId = roadStructureId,
        layerTypeId = layerTypeId,
        acceptanceCriteriaId = acceptanceCriteriaId,
        importBatchId = importBatchId,
        serialNumber = serialNumber.toInt().coerceAtLeast(0),
        testingDate = testingDate,
        testRequestNumber = testRequestNumber,
        wirNumber = wirNumber,
        senderRefNumber = senderRefNumber,
        fdtReportNumber = fdtReportNumber,
        laboratoryName = laboratoryName,
        materialSerialLabel = materialSerialLabel,
        qualityTestReportRef = qualityTestReportRef,
        packageName = packageName,
        roadStructure = roadStructure,
        chainageFrom = chainageFrom,
        chainageTo = chainageTo,
        locationDisplay = locationDisplay,
        side = side,
        layerRefNo = layerRefNo,
        layerReference = layerReference,
        soilType = soilType,
        layerThicknessMm = layerThicknessMm,
        testMethod = resolvedTestingStandard().code,
        mdd = mdd,
        omc = omc,
        acceptanceThreshold = (acceptanceThreshold ?: 95.0).coerceIn(50.0, 120.0),
        hasConfiguredCriteria = hasConfiguredCriteria,
        requiredTests = requiredTests.toInt().coerceAtLeast(0),
        totalTestsDone = mappedSpots.size,
        overallResult = overallResultEnum.name,
        testCategory = testCategoryEnum.name,
        status = statusEnum.name,
        retestCount = retestCount.toInt().coerceAtLeast(0),
        remarks = remarks,
        labReportNumber = labReportNumber,
        labReportStatus = labReportStatus,
        labReportDate = labReportDate,
        labFieldDensity = labFieldDensity,
        labCompactionPct = labCompactionPct,
        labReportNotes = labReportNotes,
        consultantApprovalStatus = consultantApprovalStatus,
        consultantApprovedBy = consultantApprovedBy,
        consultantApprovedDate = consultantApprovedDate,
        consultantApprovalRemarks = consultantApprovalRemarks,
        softCopyReceived = softCopyReceived,
        softCopyReceivedDate = softCopyReceivedDate,
        softCopyFileName = softCopyFileName,
        originalHardCopyStatus = originalHardCopyStatus,
        originalReceivedDate = originalReceivedDate,
        originalReceivedTimestamp = originalReceivedTimestamp,
        originalReceivedBy = originalReceivedBy,
        originalReceivedByUid = originalReceivedByUid,
        originalScanFileName = originalScanFileName,
        originalVerificationStatus = originalVerificationStatus,
        originalVerifiedBy = originalVerifiedBy,
        originalVerifiedDate = originalVerifiedDate,
        docControlStatus = resolvedDocControlStatus().name,
        docControllerRemarks = docControllerRemarks,
        archived = archived,
        createdBy = createdBy,
        modifiedBy = modifiedBy,
        spots = mappedSpots
    )
}
