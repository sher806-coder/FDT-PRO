package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

enum class ProjectRole(val displayName: String) {
    Administrator("Administrator"),
    QA_QC_Manager("QA/QC Manager"),
    QA_QC_Engineer("QA/QC Engineer"),
    Laboratory_Coordinator("Laboratory Coordinator"),
    Document_Controller("Document Controller"),
    Site_Engineer("Site Engineer"),
    Viewer("Viewer");

    val canEditFdt: Boolean
        get() = this == Administrator || this == QA_QC_Manager || this == QA_QC_Engineer || this == Site_Engineer

    val canRaiseFdtRequest: Boolean
        get() = canEditFdt || this == Laboratory_Coordinator

    val canManageQuality: Boolean
        get() = this == Administrator || this == QA_QC_Manager || this == QA_QC_Engineer

    val canManageLabReports: Boolean
        get() = this == Administrator || this == QA_QC_Manager || this == QA_QC_Engineer || this == Laboratory_Coordinator

    val canUploadSoftCopy: Boolean
        get() = this == Administrator || this == QA_QC_Manager || this == QA_QC_Engineer ||
            this == Laboratory_Coordinator || this == Document_Controller

    val canReceiveOriginalReport: Boolean
        get() = this == Administrator || this == QA_QC_Manager || this == QA_QC_Engineer || this == Document_Controller

    val canVerifyOriginalReport: Boolean
        get() = this == Administrator || this == QA_QC_Manager || this == QA_QC_Engineer || this == Document_Controller

    val canApproveConsultant: Boolean
        get() = this == Administrator || this == QA_QC_Manager || this == QA_QC_Engineer

    val canDeleteProtectedDocs: Boolean
        get() = this == Administrator

    val canAdminProject: Boolean
        get() = this == Administrator

    companion object {
        fun fromRaw(raw: String?): ProjectRole =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.displayName.equals(raw, ignoreCase = true)
            } ?: Viewer
    }
}

enum class FdtResult(val label: String) {
    PASS("PASS"),
    FAIL("FAIL"),
    PENDING("PENDING"),
    CANCELLED("CANCELLED"),
    MANUAL("MANUAL");

    companion object {
        fun fromRaw(raw: String?): FdtResult =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class FdtTestCategory(val label: String) {
    REGULAR("Regular Test"),
    RETEST("Retest"),
    DEEP_TEST("Deep Test");

    companion object {
        fun fromRaw(raw: String?): FdtTestCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: REGULAR
    }
}

enum class FdtStatus(val label: String) {
    DRAFT("Draft"),
    SAVED("Saved"),
    SUBMITTED("Submitted for Review"),
    REVIEWED("Reviewed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): FdtStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SAVED
    }
}

enum class WirStatus(val label: String) {
    PENDING_FDT("Pending FDT"),
    FDT_LOGGED("FDT Logged"),
    NOT_REQUIRED("Not Required");

    companion object {
        fun fromRaw(raw: String?): WirStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING_FDT
    }
}

enum class AttachmentKind(val label: String, val badgeLabel: String) {
    SITE_PHOTO("Site Photo", "Site Photo"),
    HANDWRITTEN_NOTE("Handwritten Note", "Field Note"),
    TECHNICAL_SKETCH("Technical Sketch", "Tech Sketch"),
    WIR_FORM("WIR Request Form", "WIR Form"),
    LAB_REPORT("Soft Copy Lab Report", "Soft Copy PDF"),
    ORIGINAL_LAB_SCAN("Original Hard Copy Scan", "Original Scan");

    companion object {
        fun fromRaw(raw: String?): AttachmentKind =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SITE_PHOTO
    }
}

enum class LabReportStatus(val label: String) {
    PENDING("Pending"),
    RECEIVED("Received"),
    UNDER_REVIEW("Under Review"),
    APPROVED("Approved"),
    REJECTED("Reject");

    companion object {
        fun fromRaw(raw: String?): LabReportStatus =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: PENDING
    }
}

enum class OriginalHardCopyStatus(val label: String) {
    NO("NO"),
    PENDING("PENDING"),
    YES("YES");

    companion object {
        fun fromRaw(raw: String?): OriginalHardCopyStatus =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: PENDING
    }
}

enum class OriginalVerificationStatus(val label: String) {
    NOT_APPLICABLE("Not Uploaded"),
    AWAITING_VERIFICATION("Awaiting Verification"),
    VERIFIED("Verified"),
    REJECTED("Rejected / Re-Scan");

    companion object {
        fun fromRaw(raw: String?): OriginalVerificationStatus =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: NOT_APPLICABLE
    }
}

enum class DocumentControlStatus(val label: String) {
    MISSING_SOFT_COPY("Soft Copy Missing"),
    SOFT_COPY_RECEIVED_ORIGINAL_PENDING("SOFT COPY RECEIVED – ORIGINAL PENDING"),
    ORIGINAL_RECEIVED_SCANNED_RECORDED("ORIGINAL RECEIVED – SCANNED & RECORDED"),
    VERIFIED_ARCHIVED("VERIFIED & ARCHIVED");

    companion object {
        fun fromRaw(raw: String?): DocumentControlStatus =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: MISSING_SOFT_COPY
    }
}

enum class SoftCopyVisibilityStatus(val label: String) {
    RECEIVED("Received"),
    PENDING("Pending")
}

enum class OriginalPhysicalVisibilityStatus(val label: String) {
    ORIGINAL_RECEIVED("Original Received"),
    ORIGINAL_PENDING("Original Pending"),
    NOT_RECEIVED("Not Received"),
    RECEIVED_VERIFICATION_PENDING("Received – Verification Pending")
}

enum class OverallDocumentStatus(val shortLabel: String, val fullDescription: String) {
    COMPLETE("COMPLETE", "COMPLETE – Both documents received."),
    INCOMPLETE("INCOMPLETE", "INCOMPLETE – One or both documents pending."),
    VERIFICATION_PENDING("VERIFICATION PENDING", "VERIFICATION PENDING – Documents received but not verified.")
}

enum class RegisterDocVisibilityFilter(val label: String) {
    ALL_REPORTS("All Reports"),
    SOFT_COPY_PENDING("Soft Copy Pending"),
    ORIGINAL_HARD_COPY_PENDING("Original Hard Copy Pending"),
    ORIGINAL_RECEIVED("Original Received"),
    VERIFICATION_PENDING("Verification Pending"),
    FULLY_COMPLETED("Fully Completed")
}

enum class ConsultantApprovalStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    REVISE_RESUBMIT("Revise & Resubmit");

    companion object {
        fun fromRaw(raw: String?): ConsultantApprovalStatus =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: PENDING
    }
}

enum class FdtAlertType(val label: String) {
    MISSING_SOFT_COPY("Missing Soft Copy"),
    ORIGINAL_REPORT_PENDING("Original Pending Receipt"),
    ORIGINAL_RECEIVED_NOT_SCANNED("Original Received Without Scan"),
    FAILED_FDT_RESULT("Failed FDT Result"),
    AWAITING_CONSULTANT_APPROVAL("Awaiting Consultant Approval"),
    DUPLICATE_LAB_REPORT_NO("Duplicate Lab Report No."),
    INCOMPLETE_FDT_RECORD("Incomplete FDT Record")
}

enum class FdtAlertSeverity { CRITICAL, WARNING, INFO }

data class FdtAlertItem(
    val id: String,
    val type: FdtAlertType,
    val severity: FdtAlertSeverity,
    val title: String,
    val message: String,
    val recordId: String,
    val senderRefNumber: String,
    val labReportNumber: String? = null
)

enum class ReportType(val title: String, val subtitle: String) {
    COMPLETE_REGISTER("Complete FDT Register", "Full register matching Summary of FDT Test Location layout"),
    DAILY("Daily Report", "Tests conducted on a specific date"),
    WEEKLY("Weekly Report", "7-day QA/QC compaction testing summary"),
    MONTHLY("Monthly Report", "Monthly testing performance and trend breakdown"),
    PROJECT_WISE("Project-Wise Report", "Complete contract-level statistics and register"),
    PACKAGE_WISE("Package-Wise Report", "Filtered by construction package"),
    ROAD_WISE("Road / Structure-Wise Report", "Grouped by road alignment or structure"),
    LAYER_WISE("Layer-Wise Report", "Grouped by Embankment, Formation, Subgrade, Backfilling"),
    FAILED_TESTS("Failed FDT Report", "Failed tests, corrective actions, and retest tracking"),
    RETEST_REGISTER("Retest Report", "Linked retest references and original failed links"),
    DEEP_TEST_REGISTER("Deep Test Report", "Deep embankment / multi-lift verification tests"),
    PASS_FAIL_SUMMARY("PASS / FAIL Summary", "Executive QA/QC acceptance percentage breakdown")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val roleTitle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "displayName" to displayName.take(120).ifBlank { "Civil Engineer" },
        "email" to email.take(200),
        "photoUrl" to photoUrl?.take(500),
        "roleTitle" to (roleTitle?.take(80) ?: "QA/QC Engineer"),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ProjectDocumentAttachment(
    val docId: String = UUID.randomUUID().toString().take(12),
    val title: String = "",
    val category: String = "Specification",
    val fileName: String = "",
    val mimeType: String = "",
    val summaryNotes: String = "",
    val uploadedByName: String = "",
    val uploadedAtDisplay: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "docId" to docId.take(64),
        "title" to title.trim().take(160),
        "category" to category.trim().take(60),
        "fileName" to fileName.trim().take(200),
        "mimeType" to mimeType.trim().take(120),
        "summaryNotes" to summaryNotes.trim().take(600),
        "uploadedByName" to uploadedByName.trim().take(120),
        "uploadedAtDisplay" to uploadedAtDisplay.trim().take(40)
    )
}

@Keep
@IgnoreExtraProperties
data class FdtProject(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerEmail: String? = null,
    val memberUids: List<String> = emptyList(),
    val memberEmails: List<String> = emptyList(),
    val memberRoles: Map<String, String> = emptyMap(),
    val projectName: String = "",
    val contractNumber: String = "",
    val employer: String? = null,
    val consultant: String? = null,
    val contractor: String? = null,
    val subContractor: String? = null,
    val location: String? = null,
    val startDate: String? = null,
    val completionDate: String? = null,
    val description: String? = null,
    val active: Boolean = true,
    val logoDataUri: String? = null,
    val employerLogoDataUri: String? = null,
    val consultantLogoDataUri: String? = null,
    val contractorLogoDataUri: String? = null,
    val subContractorLogoDataUri: String? = null,
    val consultantRequestTemplateFileName: String? = null,
    val consultantRequestTemplateMimeType: String? = null,
    val consultantRequestTemplateDataUri: String? = null,
    val consultantRequestTemplateNotes: String? = null,
    val preparedByName: String? = null,
    val preparedBySignatureDataUri: String? = null,
    val checkedByName: String? = null,
    val approvedByName: String? = null,
    val materialSerialCounters: Map<String, Long> = emptyMap(),
    val projectDocuments: List<ProjectDocumentAttachment> = emptyList(),
    val refPrefix: String = "GTL-EW-FDT-",
    val nextRefSequence: Long = 1539L,
    val defaultAcceptanceCriteria: Double? = null,
    val layerAcceptanceCriteria: Map<String, Double> = emptyMap(),
    val packageOptions: List<String> = listOf("Pkg-1", "Pkg-2", "Pkg-3", "Pkg-4"),
    val roadOptions: List<String> = listOf("Main Carriageway", "Service Road", "Ramp A", "Bridge Approach", "Culvert Backfill"),
    val layerOptions: List<String> = listOf(
        "Embankment", "Formation", "Emb FDN", "Subgrade", "Backfilling", "Back Filling",
        "Subbase", "Road Base", "Wet Mix Road Base", "3rd", "5th", "5th Final", "6th", "7th", "8th", "SB"
    ),
    val sideOptions: List<String> = listOf("LHS", "RHS", "LHS & RHS", "CL", "Median", "N/A"),
    val spotPositionOptions: List<String> = listOf("CL", "L", "C", "R", "LHS", "RHS"),
    val chainageAssignments: Map<String, String> = emptyMap(),
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isOwner(uid: String): Boolean = uid == ownerUid

    fun roleFor(uid: String): ProjectRole {
        if (uid == ownerUid) return ProjectRole.Administrator
        return ProjectRole.fromRaw(memberRoles[uid])
    }

    fun roleDisplayLabelFor(uid: String): String =
        if (uid == ownerUid) "QA/QC Engineer (Lead)" else "QA/QC Engineer"

    fun resolvedEmployerLogo(): String? = employerLogoDataUri?.takeIf { it.isNotBlank() } ?: logoDataUri?.takeIf { it.isNotBlank() }
    fun resolvedConsultantLogo(): String? = consultantLogoDataUri?.takeIf { it.isNotBlank() }
    fun resolvedContractorLogo(): String? = contractorLogoDataUri?.takeIf { it.isNotBlank() }
    fun resolvedSubContractorLogo(): String? = subContractorLogoDataUri?.takeIf { it.isNotBlank() }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "ownerUid" to ownerUid,
        "ownerEmail" to ownerEmail?.trim()?.lowercase()?.take(200)?.ifBlank { null },
        "memberUids" to memberUids.distinct().take(25),
        "memberEmails" to memberEmails.map { it.trim().lowercase() }.filter { it.contains("@") }.distinct().take(25),
        "memberRoles" to memberRoles,
        "projectName" to projectName.trim().take(200),
        "contractNumber" to contractNumber.trim().take(100),
        "employer" to employer?.trim()?.take(200),
        "consultant" to consultant?.trim()?.take(200),
        "contractor" to contractor?.trim()?.take(200),
        "subContractor" to subContractor?.trim()?.take(200),
        "location" to location?.trim()?.take(200),
        "startDate" to startDate?.trim()?.take(40),
        "completionDate" to completionDate?.trim()?.take(40),
        "description" to description?.trim()?.take(1000),
        "active" to active,
        "logoDataUri" to logoDataUri?.take(150000),
        "employerLogoDataUri" to employerLogoDataUri?.take(150000),
        "consultantLogoDataUri" to consultantLogoDataUri?.take(150000),
        "contractorLogoDataUri" to contractorLogoDataUri?.take(150000),
        "subContractorLogoDataUri" to subContractorLogoDataUri?.take(150000),
        "consultantRequestTemplateFileName" to consultantRequestTemplateFileName?.trim()?.take(200),
        "consultantRequestTemplateMimeType" to consultantRequestTemplateMimeType?.trim()?.take(120),
        "consultantRequestTemplateDataUri" to consultantRequestTemplateDataUri?.take(150000),
        "consultantRequestTemplateNotes" to consultantRequestTemplateNotes?.trim()?.take(1000),
        "preparedByName" to preparedByName?.trim()?.take(120),
        "preparedBySignatureDataUri" to preparedBySignatureDataUri?.take(150000),
        "checkedByName" to checkedByName?.trim()?.take(120),
        "approvedByName" to approvedByName?.trim()?.take(120),
        "materialSerialCounters" to materialSerialCounters.filterKeys { it.isNotBlank() },
        "projectDocuments" to projectDocuments.take(25).map { it.toMap() },
        "refPrefix" to refPrefix.trim().take(40).ifBlank { "FDT-" },
        "nextRefSequence" to nextRefSequence.coerceAtLeast(1L),
        "defaultAcceptanceCriteria" to defaultAcceptanceCriteria,
        "layerAcceptanceCriteria" to layerAcceptanceCriteria,
        "packageOptions" to packageOptions.take(50),
        "roadOptions" to roadOptions.take(50),
        "layerOptions" to layerOptions.take(50),
        "sideOptions" to sideOptions.take(20),
        "spotPositionOptions" to spotPositionOptions.take(20),
        "chainageAssignments" to chainageAssignments.filterKeys { it.isNotBlank() },
        "archived" to archived,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class FdtTestSpot(
    val spotId: String = UUID.randomUUID().toString().take(12),
    val spotChainage: String = "",
    val spotPosition: String = "L",
    val mddOverride: Double? = null,
    val omcOverride: Double? = null,
    val fieldDryDensity: Double? = null,
    val compactionPct: Double? = null,
    val result: String = FdtResult.PENDING.name,
    val manualAssessed: Boolean = false,
    val remarks: String = "",
    val wetDensity: Double? = null,
    val moistureContentPct: Double? = null,
    val sandWeightGrams: Double? = null,
    val wetSoilPlusTrayGrams: Double? = null,
    val trayWeightGrams: Double? = null,
    val sandBeforeGrams: Double? = null,
    val sandAfterGrams: Double? = null,
    val coneSandGrams: Double? = null,
    val sandBulkDensityGcc: Double? = null,
    val holeVolumeCc: Double? = null,
    val moistureTinId: String? = null,
    val wetSoilPlusTinGrams: Double? = null,
    val drySoilPlusTinGrams: Double? = null,
    val emptyTinGrams: Double? = null,
    val zone: String = "",
    val sheetNo: String = "",
    val trenchNo: String = "",
    val testNo: Int? = null
) {
    val resultEnum: FdtResult
        get() = FdtResult.fromRaw(result)

    fun toMap(): Map<String, Any> = mapOf(
        "spotId" to spotId,
        "spotChainage" to spotChainage.trim().take(80),
        "spotPosition" to spotPosition.trim().take(40),
        "mddOverride" to mddOverride,
        "omcOverride" to omcOverride,
        "wetDensity" to wetDensity,
        "moistureContentPct" to moistureContentPct,
        "sandWeightGrams" to sandWeightGrams,
        "wetSoilPlusTrayGrams" to wetSoilPlusTrayGrams,
        "trayWeightGrams" to trayWeightGrams,
        "sandBeforeGrams" to sandBeforeGrams,
        "sandAfterGrams" to sandAfterGrams,
        "coneSandGrams" to coneSandGrams,
        "sandBulkDensityGcc" to sandBulkDensityGcc,
        "holeVolumeCc" to holeVolumeCc,
        "moistureTinId" to moistureTinId?.trim()?.take(40),
        "wetSoilPlusTinGrams" to wetSoilPlusTinGrams,
        "drySoilPlusTinGrams" to drySoilPlusTinGrams,
        "emptyTinGrams" to emptyTinGrams,
        "fieldDryDensity" to fieldDryDensity,
        "compactionPct" to compactionPct,
        "result" to result,
        "manualAssessed" to manualAssessed,
        "remarks" to remarks.trim().take(300),
        "zone" to zone.trim().take(80),
        "sheetNo" to sheetNo.trim().take(60),
        "trenchNo" to trenchNo.trim().take(80),
        "testNo" to testNo
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class SitePhotoAttachment(
    val photoId: String = UUID.randomUUID().toString().take(12),
    val dataUri: String = "",
    val caption: String = "",
    val attachmentType: String = AttachmentKind.SITE_PHOTO.name,
    val capturedByUid: String = "",
    val capturedByName: String = "",
    val capturedAtDisplay: String = "",
    val fileName: String = "",
    val mimeType: String = ""
) {
    val attachmentKindEnum: AttachmentKind
        get() = AttachmentKind.fromRaw(attachmentType)

    val isPdf: Boolean
        get() = mimeType.equals("application/pdf", ignoreCase = true) ||
            dataUri.startsWith("data:application/pdf", ignoreCase = true) ||
            fileName.endsWith(".pdf", ignoreCase = true)

    fun toMap(): Map<String, Any> = mapOf(
        "photoId" to photoId.take(64),
        "dataUri" to dataUri.take(150000),
        "caption" to caption.trim().take(200),
        "attachmentType" to attachmentType.take(40),
        "capturedByUid" to capturedByUid.take(128),
        "capturedByName" to capturedByName.trim().take(120),
        "capturedAtDisplay" to capturedAtDisplay.trim().take(40),
        "fileName" to fileName.trim().take(200),
        "mimeType" to mimeType.trim().take(120)
    )
}

@Keep
@IgnoreExtraProperties
data class FdtRecord(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val serialNumber: Long = 1L,
    val testingDate: String = "",
    val wirNumber: String? = null,
    val senderRefNumber: String = "",
    val packageName: String? = null,
    val roadStructure: String? = null,
    val chainageFrom: String? = null,
    val chainageTo: String? = null,
    val locationDisplay: String? = null,
    val side: String? = null,
    val requiredTests: Long = 1L,
    val totalTestsDone: Long = 0L,
    val layerRefNo: String? = null,
    val layerReference: String? = null,
    val soilType: String? = null,
    val layerThicknessMm: Double? = null,
    val mdd: Double? = null,
    val omc: Double? = null,
    val acceptanceThreshold: Double? = null,
    val hasConfiguredCriteria: Boolean = false,
    val overallResult: String = FdtResult.PENDING.name,
    val testCategory: String = FdtTestCategory.REGULAR.name,
    val status: String = FdtStatus.SAVED.name,
    val parentFdtId: String? = null,
    val parentFdtRef: String? = null,
    val retestCount: Long = 0L,
    val correctiveAction: String? = null,
    val remarks: String? = null,
    val spots: List<FdtTestSpot> = emptyList(),
    val sitePhotos: List<SitePhotoAttachment> = emptyList(),
    val importBatchId: String? = null,
    val sourceFileName: String? = null,
    val labReportNumber: String? = null,
    val labReportStatus: String = LabReportStatus.PENDING.name,
    val labReportDate: String? = null,
    val labFieldDensity: Double? = null,
    val labCompactionPct: Double? = null,
    val labReportNotes: String? = null,
    val fdtReportNumber: String? = null,
    val laboratoryName: String? = null,
    val testMethod: String? = null,
    val materialSerialNumber: Long? = null,
    val materialSerialLabel: String? = null,
    val qualityTestReportRef: String? = null,
    val consultantApprovalStatus: String = ConsultantApprovalStatus.PENDING.name,
    val consultantApprovedBy: String? = null,
    val consultantApprovedDate: String? = null,
    val consultantApprovalRemarks: String? = null,
    val softCopyReceived: Boolean = false,
    val softCopyReceivedDate: String? = null,
    val softCopyFileName: String? = null,
    val softCopyAttachmentId: String? = null,
    val originalHardCopyStatus: String = OriginalHardCopyStatus.PENDING.name,
    val originalReceivedDate: String? = null,
    val originalReceivedTimestamp: String? = null,
    val originalReceivedBy: String? = null,
    val originalReceivedByUid: String? = null,
    val originalScanFileName: String? = null,
    val originalScanAttachmentId: String? = null,
    val originalVerificationStatus: String = OriginalVerificationStatus.NOT_APPLICABLE.name,
    val originalVerifiedBy: String? = null,
    val originalVerifiedDate: String? = null,
    val docControlStatus: String = DocumentControlStatus.MISSING_SOFT_COPY.name,
    val docControllerRemarks: String? = null,
    val archived: Boolean = false,
    val createdBy: String = "",
    val createdByName: String? = null,
    val modifiedBy: String? = null,
    val modifiedByName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @get:Exclude val pendingSync: Boolean = false
) {
    val overallResultEnum: FdtResult get() = FdtResult.fromRaw(overallResult)
    val testCategoryEnum: FdtTestCategory get() = FdtTestCategory.fromRaw(testCategory)
    val statusEnum: FdtStatus get() = FdtStatus.fromRaw(status)
    val labReportStatusEnum: LabReportStatus get() = LabReportStatus.fromRaw(labReportStatus)
    val originalHardCopyStatusEnum: OriginalHardCopyStatus get() = OriginalHardCopyStatus.fromRaw(originalHardCopyStatus)
    val originalVerificationStatusEnum: OriginalVerificationStatus get() = OriginalVerificationStatus.fromRaw(originalVerificationStatus)
    val consultantApprovalStatusEnum: ConsultantApprovalStatus get() = ConsultantApprovalStatus.fromRaw(consultantApprovalStatus)

    fun resolvedLocation(): String =
        locationDisplay?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(chainageFrom?.takeIf { it.isNotBlank() }, chainageTo?.takeIf { it.isNotBlank() })
                .joinToString(" to ")
                .ifBlank { "-" }

    fun resolvedSoilType(): String =
        soilType?.takeIf { it.isNotBlank() }
            ?: layerReference?.takeIf { it.isNotBlank() }
            ?: "-"

    fun resolvedFdtReportNumber(): String =
        fdtReportNumber?.takeIf { it.isNotBlank() } ?: senderRefNumber

    fun resolvedTestingStandard(): FdtTestingStandard =
        FdtTestingStandard.fromRaw(testMethod)

    fun resolvedTestMethodLabel(): String =
        resolvedTestingStandard().code

    fun softCopyAttachments(): List<SitePhotoAttachment> =
        sitePhotos.filter { it.attachmentKindEnum == AttachmentKind.LAB_REPORT }

    fun originalScanAttachments(): List<SitePhotoAttachment> =
        sitePhotos.filter { it.attachmentKindEnum == AttachmentKind.ORIGINAL_LAB_SCAN }

    fun hasOriginalScan(): Boolean =
        originalScanAttachments().isNotEmpty() || !originalScanAttachmentId.isNullOrBlank() || !originalScanFileName.isNullOrBlank()

    fun hasSoftCopyAttachmentOrFlag(): Boolean =
        softCopyReceived || softCopyAttachments().isNotEmpty() || !softCopyAttachmentId.isNullOrBlank()

    fun resolvedDocControlStatus(): DocumentControlStatus {
        val origYes = originalHardCopyStatusEnum == OriginalHardCopyStatus.YES
        val verif = originalVerificationStatusEnum
        return when {
            origYes && hasOriginalScan() && verif == OriginalVerificationStatus.VERIFIED ->
                DocumentControlStatus.VERIFIED_ARCHIVED
            origYes && hasOriginalScan() ->
                DocumentControlStatus.ORIGINAL_RECEIVED_SCANNED_RECORDED
            hasSoftCopyAttachmentOrFlag() ->
                DocumentControlStatus.SOFT_COPY_RECEIVED_ORIGINAL_PENDING
            else -> DocumentControlStatus.fromRaw(docControlStatus)
        }
    }

    fun resolvedSoftCopyVisibility(): SoftCopyVisibilityStatus =
        if (hasSoftCopyAttachmentOrFlag()) SoftCopyVisibilityStatus.RECEIVED
        else SoftCopyVisibilityStatus.PENDING

    fun resolvedOriginalVisibility(): OriginalPhysicalVisibilityStatus {
        val orig = originalHardCopyStatusEnum
        val verif = originalVerificationStatusEnum
        val hasScan = hasOriginalScan()
        return when {
            orig == OriginalHardCopyStatus.YES && hasScan && verif == OriginalVerificationStatus.VERIFIED ->
                OriginalPhysicalVisibilityStatus.ORIGINAL_RECEIVED
            orig == OriginalHardCopyStatus.YES ->
                OriginalPhysicalVisibilityStatus.RECEIVED_VERIFICATION_PENDING
            orig == OriginalHardCopyStatus.NO ->
                OriginalPhysicalVisibilityStatus.NOT_RECEIVED
            !hasSoftCopyAttachmentOrFlag() && softCopyReceivedDate.isNullOrBlank() && labReportNumber.isNullOrBlank() ->
                OriginalPhysicalVisibilityStatus.NOT_RECEIVED
            else -> OriginalPhysicalVisibilityStatus.ORIGINAL_PENDING
        }
    }

    fun resolvedOverallDocumentStatus(): OverallDocumentStatus {
        val softReceived = resolvedSoftCopyVisibility() == SoftCopyVisibilityStatus.RECEIVED
        val orig = originalHardCopyStatusEnum
        val hasScan = hasOriginalScan()
        val verif = originalVerificationStatusEnum
        return when {
            softReceived && orig == OriginalHardCopyStatus.YES && hasScan && verif == OriginalVerificationStatus.VERIFIED ->
                OverallDocumentStatus.COMPLETE
            orig == OriginalHardCopyStatus.YES && (!hasScan || verif != OriginalVerificationStatus.VERIFIED) ->
                OverallDocumentStatus.VERIFICATION_PENDING
            else -> OverallDocumentStatus.INCOMPLETE
        }
    }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "projectId" to projectId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(25),
        "serialNumber" to serialNumber.coerceAtLeast(0L),
        "testingDate" to testingDate.trim().take(40).ifBlank { "1970-01-01" },
        "wirNumber" to wirNumber?.trim()?.take(100),
        "senderRefNumber" to senderRefNumber.trim().take(100),
        "packageName" to packageName?.trim()?.take(100),
        "roadStructure" to roadStructure?.trim()?.take(160),
        "chainageFrom" to chainageFrom?.trim()?.take(80),
        "chainageTo" to chainageTo?.trim()?.take(80),
        "locationDisplay" to resolvedLocation().take(160),
        "side" to side?.trim()?.take(40),
        "requiredTests" to requiredTests.coerceIn(0L, 100L),
        "totalTestsDone" to spots.size.toLong().coerceIn(0L, 100L),
        "layerRefNo" to layerRefNo?.trim()?.take(80),
        "layerReference" to layerReference?.trim()?.take(100),
        "soilType" to soilType?.trim()?.take(100),
        "layerThicknessMm" to layerThicknessMm,
        "mdd" to mdd,
        "omc" to omc,
        "acceptanceThreshold" to acceptanceThreshold,
        "hasConfiguredCriteria" to hasConfiguredCriteria,
        "overallResult" to overallResult,
        "testCategory" to testCategory,
        "status" to status,
        "parentFdtId" to parentFdtId?.take(128),
        "parentFdtRef" to parentFdtRef?.take(100),
        "retestCount" to retestCount.coerceIn(0L, 100L),
        "correctiveAction" to correctiveAction?.trim()?.take(1000),
        "remarks" to remarks?.trim()?.take(1000),
        "spots" to spots.take(50).map { it.toMap() },
        "sitePhotos" to sitePhotos.take(20).map { it.toMap() },
        "importBatchId" to importBatchId?.take(128),
        "sourceFileName" to sourceFileName?.take(200),
        "labReportNumber" to labReportNumber?.trim()?.take(100),
        "labReportStatus" to labReportStatus,
        "labReportDate" to labReportDate?.trim()?.take(40),
        "labFieldDensity" to labFieldDensity,
        "labCompactionPct" to labCompactionPct,
        "labReportNotes" to labReportNotes?.trim()?.take(500),
        "fdtReportNumber" to fdtReportNumber?.trim()?.take(100),
        "laboratoryName" to laboratoryName?.trim()?.take(140),
        "testMethod" to testMethod?.trim()?.take(100),
        "materialSerialNumber" to materialSerialNumber?.coerceAtLeast(1L),
        "materialSerialLabel" to materialSerialLabel?.trim()?.take(60),
        "qualityTestReportRef" to qualityTestReportRef?.trim()?.take(120),
        "consultantApprovalStatus" to consultantApprovalStatus,
        "consultantApprovedBy" to consultantApprovedBy?.trim()?.take(120),
        "consultantApprovedDate" to consultantApprovedDate?.trim()?.take(40),
        "consultantApprovalRemarks" to consultantApprovalRemarks?.trim()?.take(500),
        "softCopyReceived" to softCopyReceived,
        "softCopyReceivedDate" to softCopyReceivedDate?.trim()?.take(40),
        "softCopyFileName" to softCopyFileName?.trim()?.take(200),
        "softCopyAttachmentId" to softCopyAttachmentId?.trim()?.take(64),
        "originalHardCopyStatus" to originalHardCopyStatus,
        "originalReceivedDate" to originalReceivedDate?.trim()?.take(40),
        "originalReceivedTimestamp" to originalReceivedTimestamp?.trim()?.take(60),
        "originalReceivedBy" to originalReceivedBy?.trim()?.take(120),
        "originalReceivedByUid" to originalReceivedByUid?.trim()?.take(128),
        "originalScanFileName" to originalScanFileName?.trim()?.take(200),
        "originalScanAttachmentId" to originalScanAttachmentId?.trim()?.take(64),
        "originalVerificationStatus" to originalVerificationStatus,
        "originalVerifiedBy" to originalVerifiedBy?.trim()?.take(120),
        "originalVerifiedDate" to originalVerifiedDate?.trim()?.take(40),
        "docControlStatus" to resolvedDocControlStatus().name,
        "docControllerRemarks" to docControllerRemarks?.trim()?.take(600),
        "archived" to archived,
        "createdBy" to createdBy,
        "createdByName" to createdByName?.take(120),
        "modifiedBy" to modifiedBy?.take(128),
        "modifiedByName" to modifiedByName?.take(120),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val entityType: String = "FDT",
    val entityId: String = "",
    val entityRef: String? = null,
    val action: String = "",
    val actorUid: String = "",
    val actorName: String? = null,
    val actorRole: String? = null,
    val previousSummary: String? = null,
    val newSummary: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    @get:Exclude
    val timestampDisplay: String
        get() = createdAt?.toDate()?.let {
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(it)
        } ?: "-"

    @get:Exclude
    val details: String
        get() = listOfNotNull(
            entityRef?.takeIf { it.isNotBlank() },
            newSummary?.takeIf { it.isNotBlank() },
            notes?.takeIf { it.isNotBlank() }
        ).joinToString(" • ").ifBlank { previousSummary ?: action }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "projectId" to projectId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(25),
        "entityType" to entityType.take(60),
        "entityId" to entityId.take(128),
        "entityRef" to entityRef?.take(120),
        "action" to action.take(60),
        "actorUid" to actorUid,
        "actorName" to actorName?.take(120),
        "actorRole" to actorRole?.take(40),
        "previousSummary" to previousSummary?.take(1000),
        "newSummary" to newSummary?.take(1000),
        "notes" to notes?.take(500),
        "createdAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ImportBatch(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val fileName: String = "",
    val fileType: String = "",
    val importKind: String = "FDT_REGISTER",
    val totalRowsParsed: Long = 0L,
    val importedCount: Long = 0L,
    val skippedBlankCount: Long = 0L,
    val flaggedCount: Long = 0L,
    val duplicateCount: Long = 0L,
    val importedBy: String = "",
    val importedByName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "projectId" to projectId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(25),
        "fileName" to fileName.take(200),
        "fileType" to fileType.take(30),
        "importKind" to importKind.take(40),
        "totalRowsParsed" to totalRowsParsed.coerceAtLeast(0L),
        "importedCount" to importedCount.coerceAtLeast(0L),
        "skippedBlankCount" to skippedBlankCount.coerceAtLeast(0L),
        "flaggedCount" to flaggedCount.coerceAtLeast(0L),
        "duplicateCount" to duplicateCount.coerceAtLeast(0L),
        "importedBy" to importedBy,
        "importedByName" to importedByName?.take(120),
        "createdAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class WirEntry(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val wirNumber: String = "",
    val packageName: String? = null,
    val roadStructure: String? = null,
    val location: String? = null,
    val materialCategory: String = "",
    val fdtRequired: Boolean = true,
    val linkedFdtId: String? = null,
    val linkedFdtRef: String? = null,
    val status: String = WirStatus.PENDING_FDT.name,
    val notes: String? = null,
    val sourceFileName: String? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: WirStatus get() = WirStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "projectId" to projectId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(25),
        "wirNumber" to wirNumber.trim().take(100),
        "packageName" to packageName?.trim()?.take(100),
        "roadStructure" to roadStructure?.trim()?.take(160),
        "location" to location?.trim()?.take(160),
        "materialCategory" to materialCategory.trim().take(80),
        "fdtRequired" to fdtRequired,
        "linkedFdtId" to linkedFdtId?.take(128),
        "linkedFdtRef" to linkedFdtRef?.take(100),
        "status" to status,
        "notes" to notes?.trim()?.take(500),
        "sourceFileName" to sourceFileName?.take(200),
        "createdBy" to createdBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

data class FdtFilters(
    val searchQuery: String = "",
    val packageFilter: String? = null,
    val roadFilter: String? = null,
    val layerFilter: String? = null,
    val locationFilter: String? = null,
    val laboratoryFilter: String? = null,
    val resultFilter: FdtResult? = null,
    val categoryFilter: FdtTestCategory? = null,
    val docControlStatusFilter: DocumentControlStatus? = null,
    val docVisibilityFilter: RegisterDocVisibilityFilter = RegisterDocVisibilityFilter.ALL_REPORTS,
    val consultantApprovalFilter: ConsultantApprovalStatus? = null,
    val testedByFilter: String? = null,
    val dateFrom: String = "",
    val dateTo: String = ""
) {
    fun hasActiveFilters(): Boolean =
        searchQuery.isNotBlank() ||
            !packageFilter.isNullOrBlank() ||
            !roadFilter.isNullOrBlank() ||
            !layerFilter.isNullOrBlank() ||
            !locationFilter.isNullOrBlank() ||
            !laboratoryFilter.isNullOrBlank() ||
            resultFilter != null ||
            categoryFilter != null ||
            docControlStatusFilter != null ||
            docVisibilityFilter != RegisterDocVisibilityFilter.ALL_REPORTS ||
            consultantApprovalFilter != null ||
            !testedByFilter.isNullOrBlank() ||
            dateFrom.isNotBlank() ||
            dateTo.isNotBlank()
}

data class PackageStat(
    val packageName: String,
    val totalFdtRefs: Int,
    val totalSpots: Int,
    val passSpots: Int,
    val failSpots: Int
)

data class MonthlyTrendPoint(
    val monthKey: String,
    val passCount: Int,
    val failCount: Int,
    val pendingCount: Int
)

data class LocationStat(
    val locationLabel: String,
    val totalSpots: Int,
    val passSpots: Int,
    val failSpots: Int
)

data class DashboardMetrics(
    val totalFdtReferences: Int = 0,
    val totalIndividualTests: Int = 0,
    val totalPassTests: Int = 0,
    val totalFailTests: Int = 0,
    val retestReferences: Int = 0,
    val deepTestReferences: Int = 0,
    val pendingTests: Int = 0,
    val pendingLabReports: Int = 0,
    val receivedLabReports: Int = 0,
    val underReviewLabReports: Int = 0,
    val approvedLabReports: Int = 0,
    val rejectedLabReports: Int = 0,
    val softCopiesReceivedCount: Int = 0,
    val originalReportsPendingCount: Int = 0,
    val originalReportsReceivedCount: Int = 0,
    val originalAwaitingVerificationCount: Int = 0,
    val consultantApprovalPendingCount: Int = 0,
    val passPercentage: Double = 0.0,
    val packageStats: List<PackageStat> = emptyList(),
    val locationStats: List<LocationStat> = emptyList(),
    val monthlyTrends: List<MonthlyTrendPoint> = emptyList(),
    val failedAlerts: List<FdtRecord> = emptyList(),
    val recentEntries: List<FdtRecord> = emptyList()
)

data class SpotTrendPoint(
    val senderRefNumber: String,
    val testingDate: String,
    val layerReference: String,
    val spotChainage: String,
    val spotPosition: String,
    val wetDensity: Double?,
    val moistureContentPct: Double?,
    val fieldDryDensity: Double?,
    val mdd: Double?,
    val omc: Double?,
    val compactionPct: Double?,
    val result: FdtResult
)

data class MoistureDensityOutlier(
    val senderRefNumber: String,
    val testingDate: String,
    val spotChainage: String,
    val spotPosition: String,
    val moistureContentPct: Double,
    val fieldDryDensity: Double,
    val mdd: Double?,
    val omc: Double?,
    val compactionPct: Double?,
    val reasons: List<String>,
    val severityScore: Double
)

enum class FdtTestingStandard(
    val code: String,
    val label: String,
    val subtitle: String,
    val defaultMethod: String,
    val methods: List<String>
) {
    ASTM(
        code = "ASTM",
        label = "ASTM",
        subtitle = "ASTM Standard (FDT)",
        defaultMethod = "ASTM",
        methods = listOf("ASTM")
    ),
    BS_EN(
        code = "BSEN",
        label = "BSEN",
        subtitle = "BSEN Standard (FDT)",
        defaultMethod = "BSEN",
        methods = listOf("BSEN")
    );

    companion object {
        fun fromRaw(raw: String?): FdtTestingStandard {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return if (
                clean.contains("bs") ||
                clean.contains("1377") ||
                clean.contains("bsen") ||
                clean.contains("en ") ||
                clean.endsWith("en")
            ) {
                BS_EN
            } else {
                ASTM
            }
        }
    }
}

enum class DensityTestMethod(
    val label: String,
    val standardCode: String,
    val shortLabel: String
) {
    SAND_CONE("Sand Cone (ASTM)", "ASTM", "Sand Cone"),
    NUCLEAR_GAUGE("Nuclear Gauge (ASTM)", "ASTM", "Nuclear Gauge");

    fun labelFor(standard: FdtTestingStandard): String = when (this) {
        SAND_CONE -> "Sand Cone (${standard.code})"
        NUCLEAR_GAUGE -> "Nuclear Gauge (${standard.code})"
    }

    fun standardCodeFor(standard: FdtTestingStandard): String = standard.code

    companion object {
        fun fromRaw(raw: String?): DensityTestMethod {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return if (clean.contains("nuclear") || clean.contains("d6938") || clean.contains("gauge")) {
                NUCLEAR_GAUGE
            } else {
                SAND_CONE
            }
        }
    }
}

data class DataSyncStatus(
    val isCloudBacked: Boolean = false,
    val isOnline: Boolean = true,
    val pendingUploads: Int = 0,
    val pendingMaterialReports: Int = 0,
    val syncedRecords: Int = 0,
    val lastSyncedAtDisplay: String? = null,
    val lastBackupAtDisplay: String? = null,
    val lastBackupTarget: String? = null,
    val isSyncing: Boolean = false,
    val lastError: String? = null
)

@Keep
@IgnoreExtraProperties
data class FieldDensityTest(
    @DocumentId val id: String = "",
    val location: String = "",
    val station: String = "",
    val offset: String = "",
    val depth: String = "",
    val moistureContent: Double = 0.0,
    val dryDensity: Double = 0.0,
    val projectReference: String = "",
    val wetDensity: Double? = null,
    val maxDryDensity: Double? = null,
    val compactionPct: Double? = null,
    val soilType: String? = null,
    val testingDate: String = "",
    val result: String = FdtResult.PENDING.name,
    val compliant: Boolean? = null,
    val remarks: String? = null,
    val archived: Boolean = false,
    val projectId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val testMethod: String = DensityTestMethod.SAND_CONE.label,
    val omc: Double? = null,
    val sandWeightGrams: Double? = null,
    val wetSoilPlusTrayGrams: Double? = null,
    val trayWeightGrams: Double? = null,
    val sandBeforeGrams: Double? = null,
    val sandAfterGrams: Double? = null,
    val coneSandGrams: Double? = null,
    val sandBulkDensityGcc: Double? = null,
    val holeVolumeCc: Double? = null,
    val moistureTinId: String? = null,
    val wetSoilPlusTinGrams: Double? = null,
    val drySoilPlusTinGrams: Double? = null,
    val emptyTinGrams: Double? = null,
    val materialSerialLabel: String? = null,
    val qualityTestReportRef: String? = null,
    val sitePhotos: List<SitePhotoAttachment> = emptyList(),
    @get:Exclude val pendingSync: Boolean = false
) {
    @get:Exclude
    val resultEnum: FdtResult get() = FdtResult.fromRaw(result)

    @get:Exclude
    val testMethodEnum: DensityTestMethod get() = DensityTestMethod.fromRaw(testMethod)

    @get:Exclude
    val testingStandardEnum: FdtTestingStandard get() = FdtTestingStandard.fromRaw(testMethod)

    @get:Exclude
    val siteLocation: String get() = location.ifBlank { station }

    @get:Exclude
    val timestamp: Timestamp? get() = updatedAt ?: createdAt

    @get:Exclude
    val timestampDisplay: String
        get() {
            val ts = timestamp
            if (ts != null) {
                return java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(ts.toDate())
            }
            return testingDate.trim()
        }

    fun resolvedCompliance(): Boolean? = when {
        compliant != null -> compliant
        resultEnum == FdtResult.PASS -> true
        resultEnum == FdtResult.FAIL -> false
        else -> null
    }

    fun toFirestoreMap(includeCreatedAt: Boolean = true): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "location" to location.trim().take(160),
            "station" to station.trim().take(80).ifBlank { null },
            "offset" to offset.trim().take(40).ifBlank { null },
            "depth" to depth.trim().take(40).ifBlank { null },
            "moistureContent" to moistureContent,
            "dryDensity" to dryDensity,
            "projectReference" to projectReference.trim().take(160),
            "wetDensity" to wetDensity,
            "maxDryDensity" to maxDryDensity,
            "omc" to omc,
            "sandWeightGrams" to sandWeightGrams,
            "testMethod" to testMethod.trim().take(100),
            "materialSerialLabel" to materialSerialLabel?.trim()?.take(60),
            "qualityTestReportRef" to qualityTestReportRef?.trim()?.take(120),
            "sitePhotos" to sitePhotos.take(20).map { it.toMap() },
            "compactionPct" to compactionPct,
            "soilType" to soilType?.trim()?.take(100),
            "testingDate" to testingDate.trim().take(40),
            "result" to resultEnum.name,
            "compliant" to resolvedCompliance(),
            "remarks" to remarks?.trim()?.take(1000),
            "archived" to archived,
            "projectId" to projectId,
            "ownerUid" to ownerUid,
            "memberUids" to memberUids.distinct().take(25),
            "createdBy" to createdBy,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map.filterValues { it != null }.mapValues { it.value!! }
    }
}

data class FieldDensityTestSummary(
    val totalCount: Int = 0,
    val compliantCount: Int = 0,
    val nonCompliantCount: Int = 0,
    val pendingCount: Int = 0,
    val compliancePercentage: Double = 0.0,
    val recentTests: List<FieldDensityTest> = emptyList()
)

fun FdtRecord.toFieldDensityTest(projectName: String? = null): FieldDensityTest {
    val moistValues = spots.mapNotNull { it.moistureContentPct }
    val dryValues = spots.mapNotNull { spot ->
        spot.fieldDryDensity ?: spot.wetDensity?.let { wet ->
            spot.moistureContentPct?.let { moist ->
                val raw = wet / (1.0 + moist / 100.0)
                kotlin.math.round(raw * 1000.0) / 1000.0
            }
        }
    }
    val wetValues = spots.mapNotNull { it.wetDensity?.takeIf { v -> !v.isNaN() && !v.isInfinite() && v > 0.0 } }
    val compValues = spots.mapNotNull { it.compactionPct?.takeIf { v -> !v.isNaN() && !v.isInfinite() && v > 0.0 } }
    val sandValues = spots.mapNotNull { it.sandWeightGrams?.takeIf { v -> !v.isNaN() && !v.isInfinite() && v > 0.0 } }
    val avgMoist = if (moistValues.isNotEmpty()) moistValues.average() else 0.0
    val avgDry = if (dryValues.isNotEmpty()) dryValues.average() else 0.0
    val avgWet = if (wetValues.isNotEmpty()) wetValues.average() else null
    val avgComp = if (compValues.isNotEmpty()) compValues.average() else null
    val avgSand = if (sandValues.isNotEmpty()) sandValues.average() else null
    val refLabel = listOfNotNull(
        projectName?.takeIf { it.isNotBlank() },
        senderRefNumber.takeIf { it.isNotBlank() }
    ).joinToString(" • ").ifBlank { senderRefNumber }
    val isCompliant = when (overallResultEnum) {
        FdtResult.PASS -> true
        FdtResult.FAIL -> false
        else -> null
    }
    val firstSpot = spots.firstOrNull()
    val resolvedStation = chainageFrom?.takeIf { it.isNotBlank() }
        ?: firstSpot?.spotChainage?.takeIf { it.isNotBlank() }
        ?: resolvedLocation().takeIf { it != "-" }.orEmpty()
    val resolvedOffset = side?.takeIf { it.isNotBlank() }
        ?: firstSpot?.spotPosition?.takeIf { it.isNotBlank() }
        ?: ""
    val resolvedDepth = layerThicknessMm?.let {
        if (it % 1.0 == 0.0) "${it.toInt()} mm" else "$it mm"
    }.orEmpty()
    return FieldDensityTest(
        id = id,
        location = resolvedLocation(),
        station = resolvedStation,
        offset = resolvedOffset,
        depth = resolvedDepth,
        moistureContent = kotlin.math.round(avgMoist * 10.0) / 10.0,
        dryDensity = kotlin.math.round(avgDry * 1000.0) / 1000.0,
        projectReference = refLabel,
        wetDensity = avgWet?.let { kotlin.math.round(it * 1000.0) / 1000.0 },
        maxDryDensity = mdd,
        compactionPct = avgComp?.let { kotlin.math.round(it * 10.0) / 10.0 },
        soilType = resolvedSoilType().takeIf { it != "-" },
        testingDate = testingDate,
        result = overallResult,
        compliant = isCompliant,
        remarks = remarks,
        archived = archived,
        projectId = projectId,
        ownerUid = ownerUid,
        memberUids = memberUids,
        createdBy = createdBy,
        createdAt = createdAt,
        updatedAt = updatedAt,
        testMethod = testMethod?.takeIf { it.isNotBlank() } ?: DensityTestMethod.SAND_CONE.label,
        omc = omc,
        sandWeightGrams = avgSand?.let { kotlin.math.round(it * 10.0) / 10.0 },
        wetSoilPlusTrayGrams = firstSpot?.wetSoilPlusTrayGrams,
        trayWeightGrams = firstSpot?.trayWeightGrams,
        sandBeforeGrams = firstSpot?.sandBeforeGrams,
        sandAfterGrams = firstSpot?.sandAfterGrams,
        coneSandGrams = firstSpot?.coneSandGrams,
        sandBulkDensityGcc = firstSpot?.sandBulkDensityGcc,
        holeVolumeCc = firstSpot?.holeVolumeCc,
        moistureTinId = firstSpot?.moistureTinId,
        wetSoilPlusTinGrams = firstSpot?.wetSoilPlusTinGrams,
        drySoilPlusTinGrams = firstSpot?.drySoilPlusTinGrams,
        emptyTinGrams = firstSpot?.emptyTinGrams,
        materialSerialLabel = materialSerialLabel,
        qualityTestReportRef = qualityTestReportRef,
        sitePhotos = sitePhotos,
        pendingSync = pendingSync
    )
}

fun FieldDensityTest.toFdtRecord(
    project: FdtProject,
    senderRefNumber: String,
    actorUid: String,
    actorName: String,
    layerReference: String = "Embankment"
): FdtRecord {
    val effLayer = soilType?.takeIf { it.isNotBlank() } ?: layerReference
    val threshold = project.layerAcceptanceCriteria[effLayer]
        ?: project.layerAcceptanceCriteria[layerReference]
        ?: project.defaultAcceptanceCriteria
    val effMdd = maxDryDensity?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }
    val effOmc = omc?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0.0 }
    val cleanComp = compactionPct?.takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }
    val computedComp = cleanComp ?: if (effMdd != null && dryDensity > 0.0) {
        kotlin.math.round(((dryDensity / effMdd) * 100.0) * 10.0) / 10.0
    } else null
    val resolvedResult = when {
        result != FdtResult.PENDING.name -> FdtResult.fromRaw(result)
        compliant == true -> FdtResult.PASS
        compliant == false -> FdtResult.FAIL
        computedComp != null && threshold != null ->
            if (computedComp >= threshold) FdtResult.PASS else FdtResult.FAIL
        else -> FdtResult.PENDING
    }
    val cleanDate = testingDate.ifBlank {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    }
    val cleanStation = station.trim().ifBlank { location.trim() }
    val cleanOffset = offset.trim().ifBlank { "CL" }
    val cleanDepthMm = depth.trim()
        .replace("mm", "", ignoreCase = true)
        .replace("m", "", ignoreCase = true)
        .trim()
        .toDoubleOrNull()
    val composedLocation = location.trim().ifBlank {
        listOfNotNull(
            cleanStation.takeIf { it.isNotBlank() },
            offset.trim().takeIf { it.isNotBlank() }?.let { "Offset $it" },
            depth.trim().takeIf { it.isNotBlank() }?.let { "Depth $it" }
        ).joinToString(" • ").ifBlank { "-" }
    }
    val depthNote = depth.trim().takeIf { it.isNotBlank() }?.let { "Depth: $it" }
    val mergedSpotRemarks = listOfNotNull(depthNote, remarks?.trim()?.takeIf { it.isNotBlank() })
        .joinToString(" | ")
    return FdtRecord(
        id = id,
        projectId = project.id.ifBlank { projectId },
        ownerUid = project.ownerUid.ifBlank { ownerUid.ifBlank { actorUid } },
        memberUids = (project.memberUids + actorUid).distinct(),
        testingDate = cleanDate,
        senderRefNumber = senderRefNumber.ifBlank { projectReference.ifBlank { "FDT-1" } },
        chainageFrom = cleanStation.ifBlank { composedLocation },
        locationDisplay = composedLocation,
        side = cleanOffset,
        requiredTests = 1L,
        totalTestsDone = 1L,
        layerReference = effLayer,
        soilType = soilType,
        layerThicknessMm = cleanDepthMm,
        mdd = effMdd,
        omc = effOmc,
        acceptanceThreshold = threshold,
        hasConfiguredCriteria = threshold != null,
        overallResult = resolvedResult.name,
        testCategory = FdtTestCategory.REGULAR.name,
        status = FdtStatus.SAVED.name,
        testMethod = testMethod.trim().take(100).ifBlank { DensityTestMethod.SAND_CONE.label },
        materialSerialLabel = materialSerialLabel?.trim()?.takeIf { it.isNotBlank() },
        qualityTestReportRef = qualityTestReportRef?.trim()?.takeIf { it.isNotBlank() },
        remarks = remarks?.trim()?.takeIf { it.isNotBlank() } ?: depthNote,
        spots = listOf(
            FdtTestSpot(
                spotChainage = cleanStation.ifBlank { composedLocation },
                spotPosition = cleanOffset,
                wetDensity = wetDensity,
                moistureContentPct = moistureContent,
                sandWeightGrams = sandWeightGrams,
                wetSoilPlusTrayGrams = wetSoilPlusTrayGrams,
                trayWeightGrams = trayWeightGrams,
                sandBeforeGrams = sandBeforeGrams,
                sandAfterGrams = sandAfterGrams,
                coneSandGrams = coneSandGrams,
                sandBulkDensityGcc = sandBulkDensityGcc,
                holeVolumeCc = holeVolumeCc,
                moistureTinId = moistureTinId,
                wetSoilPlusTinGrams = wetSoilPlusTinGrams,
                drySoilPlusTinGrams = drySoilPlusTinGrams,
                emptyTinGrams = emptyTinGrams,
                fieldDryDensity = dryDensity,
                compactionPct = computedComp,
                result = resolvedResult.name,
                remarks = mergedSpotRemarks,
                testNo = 1
            )
        ),
        sitePhotos = sitePhotos.take(20),
        createdBy = actorUid,
        createdByName = actorName
    )
}

enum class MaterialTestingRequestStatus(val label: String) {
    REQUESTED("Requested"),
    SAMPLE_COLLECTED("Sample Collected"),
    IN_LAB("In Lab Testing"),
    COMPLETED_PASS("Approved / Pass"),
    COMPLETED_FAIL("Rejected / Fail");

    companion object {
        fun fromRaw(raw: String?): MaterialTestingRequestStatus =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: REQUESTED
    }
}

enum class MaterialGroupScope(val label: String) {
    ALL_MATERIALS("All Materials"),
    AS_PER_REQUIREMENTS("As Per Requirements");

    companion object {
        fun fromRaw(raw: String?): MaterialGroupScope =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
            } ?: ALL_MATERIALS
    }
}

data class MaterialCatalogItem(
    val name: String,
    val relatedToFdt: Boolean,
    val defaultTests: List<String>
)

object MaterialCatalogDefaults {
    val ALL_MATERIALS: List<MaterialCatalogItem> = listOf(
        // Materials related to FDT tests (appear in Material Quality Testing Register)
        MaterialCatalogItem("Embankment Fill", true, listOf("MDD & OMC (Proctor)", "Sieve Analysis", "Atterberg Limits", "CBR")),
        MaterialCatalogItem("Subgrade", true, listOf("MDD & OMC (Proctor)", "CBR", "Sieve Analysis", "Atterberg Limits")),
        MaterialCatalogItem("Selected Fill / Capping", true, listOf("MDD & OMC (Proctor)", "CBR", "Sieve Analysis", "Sand Equivalent")),
        MaterialCatalogItem("Subbase (Granular)", true, listOf("MDD & OMC (Proctor)", "CBR", "Sieve Analysis", "Los Angeles Abrasion", "Atterberg Limits")),
        MaterialCatalogItem("Road Base / Wet Mix Macadam", true, listOf("MDD & OMC (Proctor)", "CBR", "Sieve Analysis", "Los Angeles Abrasion", "Flakiness / Elongation")),
        MaterialCatalogItem("Structural Backfill", true, listOf("MDD & OMC (Proctor)", "Sieve Analysis", "Atterberg Limits", "Sulfates & Chlorides")),
        MaterialCatalogItem("Trench Bedding & Backfill", true, listOf("MDD & OMC (Proctor)", "Sieve Analysis", "Moisture Content")),
        MaterialCatalogItem("Formation Soil", true, listOf("MDD & OMC (Proctor)", "CBR", "Moisture Content")),
        // Non-FDT materials (requestable in All Materials panel, excluded from FDT-only Quality Register)
        MaterialCatalogItem("Structural Concrete", false, listOf("Compressive Strength (7/28d)", "Slump / Workability")),
        MaterialCatalogItem("Reinforcement Steel", false, listOf("Tensile Strength", "Bend / Rebend Test")),
        MaterialCatalogItem("Bituminous / Asphalt Mix", false, listOf("Marshall Stability", "Binder Content & Gradation")),
        MaterialCatalogItem("Cement / Grout", false, listOf("Fineness & Setting Time", "Compressive Strength")),
        MaterialCatalogItem("Crushed Aggregate (Concrete)", false, listOf("Sieve Analysis", "Los Angeles Abrasion", "Sulfates & Chlorides"))
    )

    val ALL_LAB_TEST_OPTIONS: List<String> = listOf(
        "MDD & OMC (Proctor)",
        "CBR",
        "Sieve Analysis",
        "Atterberg Limits",
        "Moisture Content",
        "Sand Equivalent",
        "Los Angeles Abrasion",
        "Flakiness / Elongation",
        "Sulfates & Chlorides",
        "Specific Gravity",
        "Compressive Strength (7/28d)",
        "Marshall Stability"
    )

    fun isFdtRelatedMaterial(materialName: String): Boolean {
        val clean = materialName.trim().lowercase()
        val exact = ALL_MATERIALS.firstOrNull { it.name.equals(materialName.trim(), ignoreCase = true) }
        if (exact != null) return exact.relatedToFdt
        return !(clean.contains("concrete") ||
            clean.contains("steel") ||
            clean.contains("rebar") ||
            clean.contains("asphalt") ||
            clean.contains("bitumen") ||
            clean.contains("bituminous") ||
            clean.contains("cement") ||
            clean.contains("grout") ||
            clean.contains("masonry"))
    }
}

@Keep
@IgnoreExtraProperties
data class MaterialTestingRequest(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val serialNumber: Long = 1L,
    val requestNumber: String = "",
    val requestDate: String = "",
    val materialName: String = "",
    val materialSource: String? = null,
    val layerOrStructure: String? = null,
    val requestScope: String = MaterialGroupScope.ALL_MATERIALS.name,
    val relatedToFdt: Boolean = true,
    val testMethodStandard: String = FdtTestingStandard.ASTM.code,
    val requiredTests: List<String> = emptyList(),
    val projectRequirementNotes: String? = null,
    val laboratoryName: String? = null,
    val labReportNumber: String? = null,
    val mddValue: Double? = null,
    val omcValue: Double? = null,
    val cbrValue: Double? = null,
    val status: String = MaterialTestingRequestStatus.REQUESTED.name,
    val softCopyReceived: Boolean = false,
    val originalReceived: Boolean = false,
    val linkedFdtRef: String? = null,
    val remarks: String? = null,
    val archived: Boolean = false,
    val createdBy: String = "",
    val createdByName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @get:Exclude val pendingSync: Boolean = false
) {
    @get:Exclude
    val statusEnum: MaterialTestingRequestStatus
        get() = MaterialTestingRequestStatus.fromRaw(status)

    @get:Exclude
    val scopeEnum: MaterialGroupScope
        get() = MaterialGroupScope.fromRaw(requestScope)

    @get:Exclude
    val standardEnum: FdtTestingStandard
        get() = FdtTestingStandard.fromRaw(testMethodStandard)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "projectId" to projectId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(25),
        "serialNumber" to serialNumber.coerceAtLeast(0L),
        "requestNumber" to requestNumber.trim().take(100),
        "requestDate" to requestDate.trim().take(40).ifBlank { "1970-01-01" },
        "materialName" to materialName.trim().take(140),
        "materialSource" to materialSource?.trim()?.take(160),
        "layerOrStructure" to layerOrStructure?.trim()?.take(140),
        "requestScope" to scopeEnum.name,
        "relatedToFdt" to relatedToFdt,
        "testMethodStandard" to standardEnum.code,
        "requiredTests" to requiredTests.map { it.trim().take(80) }.filter { it.isNotBlank() }.take(20),
        "projectRequirementNotes" to projectRequirementNotes?.trim()?.take(600),
        "laboratoryName" to laboratoryName?.trim()?.take(140),
        "labReportNumber" to labReportNumber?.trim()?.take(100),
        "mddValue" to mddValue,
        "omcValue" to omcValue,
        "cbrValue" to cbrValue,
        "status" to statusEnum.name,
        "softCopyReceived" to softCopyReceived,
        "originalReceived" to originalReceived,
        "linkedFdtRef" to linkedFdtRef?.trim()?.take(100),
        "remarks" to remarks?.trim()?.take(800),
        "archived" to archived,
        "createdBy" to createdBy,
        "createdByName" to createdByName?.trim()?.take(120),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ProjectChatMessage(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = ProjectRole.Laboratory_Coordinator.name,
    val activityTag: String = "Site Update",
    val linkedFdtRef: String? = null,
    val messageText: String = "",
    val photoDataUri: String? = null,
    val photoCaption: String? = null,
    val clientTimestampMs: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @get:Exclude val pendingSync: Boolean = false
) {
    @get:Exclude
    val senderRoleEnum: ProjectRole get() = ProjectRole.fromRaw(senderRole)

    @get:Exclude
    val timeDisplay: String
        get() {
            val ms = createdAt?.toDate()?.time ?: clientTimestampMs
            return java.text.SimpleDateFormat("MMM dd, HH:mm", java.util.Locale.US)
                .format(java.util.Date(ms))
        }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "projectId" to projectId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(25),
        "senderUid" to senderUid,
        "senderName" to senderName.trim().take(120).ifBlank { "Team Member" },
        "senderRole" to senderRoleEnum.name,
        "activityTag" to activityTag.trim().take(48).ifBlank { "Site Update" },
        "linkedFdtRef" to linkedFdtRef?.trim()?.take(100)?.ifBlank { null },
        "messageText" to messageText.trim().take(2000),
        "photoDataUri" to photoDataUri?.take(1_200_000)?.ifBlank { null },
        "photoCaption" to photoCaption?.trim()?.take(200)?.ifBlank { null },
        "clientTimestampMs" to clientTimestampMs,
        "createdAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

data class AppPopupNotification(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val body: String,
    val category: String = "ACTIVITY",
    val linkedFdtRef: String? = null,
    val openDestinationRoute: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)



