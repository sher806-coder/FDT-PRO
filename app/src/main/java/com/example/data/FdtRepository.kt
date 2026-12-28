package com.example.data

import com.example.model.AuditLogEntry
import com.example.model.ConsultantApprovalStatus
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.ImportBatch
import com.example.model.LabReportStatus
import com.example.model.MaterialTestingRequest
import com.example.model.OriginalVerificationStatus
import com.example.model.ProjectChatMessage
import com.example.model.SitePhotoAttachment
import com.example.model.UserProfile
import com.example.model.WirEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

interface FdtRepository {
    val isCloudBacked: Boolean

    fun observeUserProfile(uid: String): Flow<UserProfile?>
    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?
    ): Result<Unit>

    fun observeProjects(uid: String, email: String? = null): Flow<List<FdtProject>>
    fun observeFdtRecords(projectId: String, uid: String): Flow<List<FdtRecord>>
    fun observeCompletedFdtReports(projectId: String, uid: String): Flow<List<FdtRecord>>
    suspend fun getFdtReportById(projectId: String, fdtId: String): Result<FdtRecord?>

    fun observeAuditLogs(projectId: String, uid: String): Flow<List<AuditLogEntry>>
    fun observeImportBatches(projectId: String, uid: String): Flow<List<ImportBatch>>
    fun observeWirEntries(projectId: String, uid: String): Flow<List<WirEntry>>

    suspend fun createProject(project: FdtProject): Result<String>
    suspend fun updateProject(project: FdtProject, actorName: String): Result<Unit>
    suspend fun claimInvitedProject(project: FdtProject, uid: String): Result<Unit> = Result.success(Unit)
    suspend fun syncMemberUidsToProjectChildren(projectId: String, memberUids: List<String>): Result<Int> = Result.success(0)
    suspend fun deleteProject(projectId: String, actorName: String): Result<Unit>
    suspend fun setProjectActive(projectId: String, active: Boolean, actorName: String): Result<Unit>

    suspend fun saveFdtRecord(
        project: FdtProject,
        record: FdtRecord,
        existingRecords: List<FdtRecord>,
        actorName: String,
        bumpSequenceTo: Long?,
        updatedMaterialCounters: Map<String, Long>? = null
    ): Result<String>

    suspend fun createRetest(
        project: FdtProject,
        originalFailed: FdtRecord,
        newRetestRecord: FdtRecord,
        existingRecords: List<FdtRecord>,
        actorName: String,
        bumpSequenceTo: Long?,
        updatedMaterialCounters: Map<String, Long>? = null
    ): Result<String>

    suspend fun updateCorrectiveAction(
        project: FdtProject,
        record: FdtRecord,
        correctiveAction: String,
        remarks: String,
        actorName: String
    ): Result<Unit>

    suspend fun updateRecordAttachments(
        project: FdtProject,
        record: FdtRecord,
        attachments: List<SitePhotoAttachment>,
        actionNote: String,
        actorName: String
    ): Result<Unit>

    suspend fun updateLabReport(
        project: FdtProject,
        record: FdtRecord,
        labReportNumber: String?,
        labReportStatus: LabReportStatus,
        labReportDate: String?,
        labFieldDensity: Double?,
        labCompactionPct: Double?,
        labReportNotes: String?,
        attachedReport: SitePhotoAttachment?,
        actorName: String,
        mdd: Double? = null,
        omc: Double? = null,
        wetDensity: Double? = null,
        moistureContentPct: Double? = null,
        applyToRegister: Boolean = true
    ): Result<Unit>

    suspend fun uploadSoftCopyReport(
        project: FdtProject,
        record: FdtRecord,
        attachment: SitePhotoAttachment,
        receivedDate: String,
        labReportNumber: String? = null,
        laboratoryName: String? = null,
        remarks: String? = null,
        actorName: String
    ): Result<Unit>

    suspend fun receiveOriginalReport(
        project: FdtProject,
        record: FdtRecord,
        scanAttachment: SitePhotoAttachment,
        receivedDate: String,
        receivedTimestamp: String,
        receivedByName: String,
        labReportNumber: String? = null,
        laboratoryName: String? = null,
        remarks: String? = null
    ): Result<Unit>

    suspend fun verifyOriginalReport(
        project: FdtProject,
        record: FdtRecord,
        verificationStatus: OriginalVerificationStatus,
        verifiedDate: String,
        remarks: String? = null,
        actorName: String
    ): Result<Unit>

    suspend fun updateConsultantApproval(
        project: FdtProject,
        record: FdtRecord,
        approvalStatus: ConsultantApprovalStatus,
        approvedDate: String,
        remarks: String? = null,
        actorName: String
    ): Result<Unit>

    suspend fun softDeleteFdtRecord(
        project: FdtProject,
        record: FdtRecord,
        reason: String,
        actorName: String
    ): Result<Unit>

    suspend fun commitHistoricalImport(
        project: FdtProject,
        recordsToImport: List<FdtRecord>,
        fileName: String,
        fileType: String,
        totalRowsParsed: Int,
        skippedBlankCount: Int,
        flaggedCount: Int,
        duplicateCount: Int,
        actorName: String,
        bumpSequenceTo: Long? = null,
        updatedMaterialCounters: Map<String, Long>? = null
    ): Result<Int>

    suspend fun saveScannedWirEntries(
        project: FdtProject,
        entries: List<WirEntry>,
        fileName: String,
        actorName: String
    ): Result<Int>

    suspend fun linkWirToFdt(
        project: FdtProject,
        wirEntry: WirEntry,
        fdtId: String,
        fdtRef: String
    ): Result<Unit>

    suspend fun seedReferenceDemoProject(actorName: String): Result<String>

    fun observeMaterialTestingRequests(projectId: String, uid: String): Flow<List<MaterialTestingRequest>>

    suspend fun saveMaterialTestingRequest(
        project: FdtProject,
        request: MaterialTestingRequest,
        actorName: String
    ): Result<String>

    suspend fun updateMaterialTestingRequest(
        project: FdtProject,
        request: MaterialTestingRequest,
        actorName: String
    ): Result<Unit>

    suspend fun archiveMaterialTestingRequest(
        project: FdtProject,
        request: MaterialTestingRequest,
        actorName: String
    ): Result<Unit>

    fun observeChatMessages(projectId: String, uid: String): Flow<List<ProjectChatMessage>> = emptyFlow()

    suspend fun sendChatMessage(
        project: FdtProject,
        message: ProjectChatMessage
    ): Result<String> = Result.failure(UnsupportedOperationException("Chat unavailable"))

    suspend fun resetApplicationData(uid: String): Result<Unit>

    suspend fun syncPendingWrites(): Result<Unit> = Result.success(Unit)
}
