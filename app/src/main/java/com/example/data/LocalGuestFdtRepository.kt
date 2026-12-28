package com.example.data

import android.content.Context
import com.example.domain.FdtCalculations
import com.example.model.AttachmentKind
import com.example.model.AuditLogEntry
import com.example.model.ConsultantApprovalStatus
import com.example.model.DocumentControlStatus
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtStatus
import com.example.model.FdtTestCategory
import com.example.model.FdtTestSpot
import com.example.model.FdtTestingStandard
import com.example.model.ImportBatch
import com.example.model.LabReportStatus
import com.example.model.MaterialGroupScope
import com.example.model.MaterialTestingRequest
import com.example.model.MaterialTestingRequestStatus
import com.example.model.OriginalHardCopyStatus
import com.example.model.OriginalVerificationStatus
import com.example.model.ProjectChatMessage
import com.example.model.ProjectDocumentAttachment
import com.example.model.ProjectRole
import com.example.model.SitePhotoAttachment
import com.example.model.UserProfile
import com.example.model.WirEntry
import com.example.model.WirStatus
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

/**
 * Local persistent JSON-backed FdtRepository for offline Guest Field Mode.
 * Operates completely on-device without unauthenticated Firestore/Firebase Auth calls.
 */
class LocalGuestFdtRepository(context: Context) : FdtRepository {
    override val isCloudBacked: Boolean = false

    private val appContext = context.applicationContext
    private val storeFile = File(appContext.filesDir, "guest_fdt_workspace.json")
    private val mutex = Mutex()

    private data class GuestWorkspace(
        val projects: List<FdtProject> = emptyList(),
        val records: List<FdtRecord> = emptyList(),
        val auditLogs: List<AuditLogEntry> = emptyList(),
        val importBatches: List<ImportBatch> = emptyList(),
        val wirEntries: List<WirEntry> = emptyList(),
        val materialTestingRequests: List<MaterialTestingRequest> = emptyList(),
        val chatMessages: List<ProjectChatMessage> = emptyList()
    )

    private val workspaceFlow = MutableStateFlow(loadOrSeedWorkspace())

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(14)}"

    private fun loadOrSeedWorkspace(): GuestWorkspace {
        if (storeFile.exists()) {
            runCatching { return parseWorkspaceJson(storeFile.readText()) }
        }
        return GuestWorkspace()
    }

    private suspend fun updateWorkspace(transform: (GuestWorkspace) -> GuestWorkspace) {
        mutex.withLock {
            val next = transform(workspaceFlow.value)
            workspaceFlow.value = next
            withContext(Dispatchers.IO) {
                writeWorkspaceFile(next)
            }
        }
    }

    override fun observeUserProfile(uid: String): Flow<UserProfile?> =
        MutableStateFlow(
            UserProfile(
                id = uid,
                uid = uid,
                displayName = "Guest Field Engineer",
                email = "Offline Local Workspace",
                roleTitle = "Field QA/QC Engineer"
            )
        )

    override suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?
    ): Result<Unit> = Result.success(Unit)

    override fun observeProjects(uid: String, email: String?): Flow<List<FdtProject>> =
        workspaceFlow.map { ws ->
            ws.projects.filter { !it.archived }.sortedBy { it.projectName.lowercase() }
        }

    override fun observeFdtRecords(projectId: String, uid: String): Flow<List<FdtRecord>> =
        workspaceFlow.map { ws ->
            ws.records
                .filter { it.projectId == projectId && !it.archived }
                .sortedWith(compareByDescending<FdtRecord> { it.serialNumber }.thenByDescending { it.testingDate })
        }

    override fun observeCompletedFdtReports(projectId: String, uid: String): Flow<List<FdtRecord>> =
        observeFdtRecords(projectId, uid).map { list ->
            list.filter {
                it.statusEnum == FdtStatus.SAVED ||
                    it.statusEnum == FdtStatus.SUBMITTED ||
                    it.statusEnum == FdtStatus.REVIEWED
            }
        }

    override suspend fun getFdtReportById(projectId: String, fdtId: String): Result<FdtRecord?> =
        Result.success(workspaceFlow.value.records.firstOrNull { it.projectId == projectId && it.id == fdtId })

    override fun observeAuditLogs(projectId: String, uid: String): Flow<List<AuditLogEntry>> =
        workspaceFlow.map { ws ->
            ws.auditLogs.filter { it.projectId == projectId }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    override fun observeImportBatches(projectId: String, uid: String): Flow<List<ImportBatch>> =
        workspaceFlow.map { ws ->
            ws.importBatches.filter { it.projectId == projectId }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    override fun observeWirEntries(projectId: String, uid: String): Flow<List<WirEntry>> =
        workspaceFlow.map { ws ->
            ws.wirEntries.filter { it.projectId == projectId }
                .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }

    override fun observeMaterialTestingRequests(projectId: String, uid: String): Flow<List<MaterialTestingRequest>> =
        workspaceFlow.map { ws ->
            ws.materialTestingRequests
                .filter { it.projectId == projectId && !it.archived }
                .sortedWith(
                    compareByDescending<MaterialTestingRequest> { it.serialNumber }
                        .thenByDescending { it.requestDate }
                )
        }

    override fun observeChatMessages(projectId: String, uid: String): Flow<List<ProjectChatMessage>> =
        workspaceFlow.map { ws ->
            ws.chatMessages
                .filter { it.projectId == projectId }
                .sortedBy { it.clientTimestampMs }
        }

    override suspend fun sendChatMessage(
        project: FdtProject,
        message: ProjectChatMessage
    ): Result<String> {
        val now = Timestamp(Date())
        val msgId = newId("msg")
        val saved = message.copy(
            id = msgId,
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids.ifEmpty { listOf(GUEST_UID) },
            senderUid = message.senderUid.ifBlank { GUEST_UID },
            createdAt = now
        )
        updateWorkspace { ws ->
            ws.copy(chatMessages = ws.chatMessages + saved)
        }
        return Result.success(msgId)
    }

    override suspend fun createProject(project: FdtProject): Result<String> {
        val id = newId("proj")
        val now = Timestamp(Date())
        val created = project.copy(
            id = id,
            archived = false,
            createdAt = now,
            updatedAt = now
        )
        updateWorkspace { ws ->
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "PROJECT",
                entityId = id,
                entityRef = project.contractNumber,
                action = "CREATE_PROJECT",
                actorUid = project.ownerUid,
                actorName = "Guest Field Engineer",
                actorRole = ProjectRole.Administrator.name,
                newSummary = "Created local project ${project.projectName}",
                createdAt = now
            )
            ws.copy(projects = ws.projects + created, auditLogs = ws.auditLogs + log)
        }
        return Result.success(id)
    }

    override suspend fun updateProject(project: FdtProject, actorName: String): Result<Unit> {
        val now = Timestamp(Date())
        updateWorkspace { ws ->
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "PROJECT",
                entityId = project.id,
                entityRef = project.contractNumber,
                action = "UPDATE_PROJECT_SETTINGS",
                actorUid = project.ownerUid,
                actorName = actorName,
                actorRole = ProjectRole.Administrator.name,
                newSummary = "Updated settings for ${project.projectName}",
                createdAt = now
            )
            ws.copy(
                projects = ws.projects.map { if (it.id == project.id) project.copy(updatedAt = now) else it },
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(Unit)
    }

    override suspend fun deleteProject(projectId: String, actorName: String): Result<Unit> {
        updateWorkspace { ws ->
            ws.copy(
                projects = ws.projects.filterNot { it.id == projectId },
                records = ws.records.filterNot { it.projectId == projectId },
                auditLogs = ws.auditLogs.filterNot { it.projectId == projectId },
                importBatches = ws.importBatches.filterNot { it.projectId == projectId },
                wirEntries = ws.wirEntries.filterNot { it.projectId == projectId },
                materialTestingRequests = ws.materialTestingRequests.filterNot { it.projectId == projectId }
            )
        }
        return Result.success(Unit)
    }

    override suspend fun setProjectActive(projectId: String, active: Boolean, actorName: String): Result<Unit> {
        val now = Timestamp(Date())
        updateWorkspace { ws ->
            val target = ws.projects.firstOrNull { it.id == projectId }
            val log = target?.let {
                AuditLogEntry(
                    id = newId("log"),
                    projectId = projectId,
                    ownerUid = it.ownerUid,
                    memberUids = it.memberUids,
                    entityType = "PROJECT",
                    entityId = projectId,
                    entityRef = it.contractNumber,
                    action = if (active) "ACTIVATE_PROJECT" else "DEACTIVATE_PROJECT",
                    actorUid = it.ownerUid,
                    actorName = actorName,
                    actorRole = ProjectRole.Administrator.name,
                    newSummary = "${if (active) "Activated" else "Deactivated"} ${it.projectName}",
                    createdAt = now
                )
            }
            ws.copy(
                projects = ws.projects.map {
                    if (it.id == projectId) it.copy(active = active, updatedAt = now) else it
                },
                auditLogs = if (log != null) ws.auditLogs + log else ws.auditLogs
            )
        }
        return Result.success(Unit)
    }

    override suspend fun saveFdtRecord(
        project: FdtProject,
        record: FdtRecord,
        existingRecords: List<FdtRecord>,
        actorName: String,
        bumpSequenceTo: Long?,
        updatedMaterialCounters: Map<String, Long>?
    ): Result<String> {
        val cleanRef = record.senderRefNumber.trim()
        if (cleanRef.isBlank()) return Result.failure(IllegalArgumentException("Sender's Reference Number is required."))
        val dup = existingRecords.firstOrNull {
            !it.archived && it.id != record.id && it.senderRefNumber.equals(cleanRef, ignoreCase = true)
        }
        if (dup != null) {
            return Result.failure(IllegalArgumentException("Duplicate FDT Reference '$cleanRef' already exists."))
        }

        val now = Timestamp(Date())
        val isCreate = record.id.isBlank()
        val docId = if (isCreate) newId("fdt") else record.id
        val nextSerial = if (record.serialNumber > 0L) record.serialNumber
        else (existingRecords.maxOfOrNull { it.serialNumber } ?: 0L) + 1L

        val saved = record.copy(
            id = docId,
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            serialNumber = nextSerial,
            senderRefNumber = cleanRef,
            totalTestsDone = record.spots.size.toLong(),
            createdBy = if (isCreate) project.ownerUid else record.createdBy.ifBlank { project.ownerUid },
            createdByName = if (isCreate) actorName else (record.createdByName ?: actorName),
            modifiedBy = project.ownerUid,
            modifiedByName = actorName,
            createdAt = if (isCreate) now else (record.createdAt ?: now),
            updatedAt = now,
            pendingSync = false
        )

        updateWorkspace { ws ->
            val updatedRecords = if (isCreate) {
                ws.records + saved
            } else {
                ws.records.map { if (it.id == docId) saved else it }
            }
            val updatedProjects = ws.projects.map {
                if (it.id == project.id) {
                    val nextSeq = if (bumpSequenceTo != null && bumpSequenceTo > it.nextRefSequence) bumpSequenceTo else it.nextRefSequence
                    val nextMatCounters = updatedMaterialCounters ?: it.materialSerialCounters
                    if (nextSeq != it.nextRefSequence || nextMatCounters != it.materialSerialCounters) {
                        it.copy(nextRefSequence = nextSeq, materialSerialCounters = nextMatCounters, updatedAt = now)
                    } else it
                } else it
            }
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "FDT",
                entityId = docId,
                entityRef = cleanRef,
                action = if (isCreate) "CREATE_FDT" else "UPDATE_FDT",
                actorUid = project.ownerUid,
                actorName = actorName,
                actorRole = ProjectRole.Administrator.name,
                newSummary = "${saved.status} | ${saved.overallResult} | Spots: ${saved.spots.size}/${saved.requiredTests}",
                notes = saved.remarks,
                createdAt = now
            )
            ws.copy(projects = updatedProjects, records = updatedRecords, auditLogs = ws.auditLogs + log)
        }
        return Result.success(docId)
    }

    override suspend fun createRetest(
        project: FdtProject,
        originalFailed: FdtRecord,
        newRetestRecord: FdtRecord,
        existingRecords: List<FdtRecord>,
        actorName: String,
        bumpSequenceTo: Long?,
        updatedMaterialCounters: Map<String, Long>?
    ): Result<String> {
        val retestNote = "RETEST - ${originalFailed.senderRefNumber}"
        val mergedRemarks = listOfNotNull(
            retestNote,
            newRetestRecord.remarks?.takeIf { it.isNotBlank() && !it.contains(retestNote, ignoreCase = true) }
        ).joinToString(" | ")
        val res = saveFdtRecord(
            project = project,
            record = newRetestRecord.copy(
                testCategory = FdtTestCategory.RETEST.name,
                parentFdtId = originalFailed.id,
                parentFdtRef = originalFailed.senderRefNumber,
                remarks = mergedRemarks
            ),
            existingRecords = existingRecords,
            actorName = actorName,
            bumpSequenceTo = bumpSequenceTo
        )
        if (res.isSuccess) {
            val now = Timestamp(Date())
            updateWorkspace { ws ->
                ws.copy(
                    records = ws.records.map {
                        if (it.id == originalFailed.id) {
                            it.copy(retestCount = it.retestCount + 1L, updatedAt = now)
                        } else it
                    }
                )
            }
        }
        return res
    }

    override suspend fun updateCorrectiveAction(
        project: FdtProject,
        record: FdtRecord,
        correctiveAction: String,
        remarks: String,
        actorName: String
    ): Result<Unit> {
        val now = Timestamp(Date())
        updateWorkspace { ws ->
            ws.copy(
                records = ws.records.map {
                    if (it.id == record.id) {
                        it.copy(
                            correctiveAction = correctiveAction.trim(),
                            remarks = remarks.trim(),
                            modifiedByName = actorName,
                            updatedAt = now
                        )
                    } else it
                }
            )
        }
        return Result.success(Unit)
    }

    override suspend fun updateRecordAttachments(
        project: FdtProject,
        record: FdtRecord,
        attachments: List<SitePhotoAttachment>,
        actionNote: String,
        actorName: String
    ): Result<Unit> {
        val now = Timestamp(Date())
        val bounded = attachments.take(20)
        updateWorkspace { ws ->
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "FDT",
                entityId = record.id,
                entityRef = record.senderRefNumber,
                action = "ATTACH_NOTE_SKETCH",
                actorUid = project.ownerUid,
                actorName = actorName,
                actorRole = ProjectRole.Administrator.name,
                previousSummary = "${record.sitePhotos.size} attachment(s)",
                newSummary = "${bounded.size} attachment(s) on ${record.senderRefNumber}",
                notes = actionNote.take(300),
                createdAt = now
            )
            ws.copy(
                records = ws.records.map {
                    if (it.id == record.id) {
                        it.copy(
                            sitePhotos = bounded,
                            modifiedByName = actorName,
                            updatedAt = now
                        )
                    } else it
                },
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(Unit)
    }

    override suspend fun updateLabReport(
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
        mdd: Double?,
        omc: Double?,
        wetDensity: Double?,
        moistureContentPct: Double?,
        applyToRegister: Boolean
    ): Result<Unit> {
        val now = Timestamp(Date())
        updateWorkspace { ws ->
            val baseMerged = FdtCalculations.applyLabReportToRecord(
                project = project,
                record = record,
                labReportNumber = labReportNumber,
                labReportStatus = labReportStatus,
                labReportDate = labReportDate,
                labFieldDensity = labFieldDensity,
                labCompactionPct = labCompactionPct,
                labReportNotes = labReportNotes,
                mdd = mdd,
                omc = omc,
                wetDensity = wetDensity,
                moistureContentPct = moistureContentPct,
                applyToRegister = applyToRegister
            )
            val merged = if (attachedReport != null) {
                FdtCalculations.applySoftCopyUploadToRecord(
                    record = baseMerged,
                    attachment = attachedReport,
                    receivedDate = labReportDate?.takeIf { it.isNotBlank() } ?: baseMerged.testingDate,
                    labReportNumber = labReportNumber
                )
            } else {
                baseMerged
            }
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "LAB_REPORT",
                entityId = record.id,
                entityRef = labReportNumber?.takeIf { it.isNotBlank() } ?: record.senderRefNumber,
                action = "UPDATE_LAB_REPORT",
                actorUid = project.ownerUid,
                actorName = actorName,
                actorRole = ProjectRole.Administrator.name,
                previousSummary = "${record.labReportStatus} | ${record.resolvedDocControlStatus().label}",
                newSummary = "Lab ${labReportStatus.label} (${labReportNumber ?: "-"}) for ${record.senderRefNumber} -> ${merged.overallResult}",
                notes = labReportNotes?.take(300),
                createdAt = now
            )
            ws.copy(
                records = ws.records.map {
                    if (it.id == record.id) {
                        merged.copy(
                            modifiedByName = actorName,
                            updatedAt = now
                        )
                    } else it
                },
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(Unit)
    }

    override suspend fun uploadSoftCopyReport(
        project: FdtProject,
        record: FdtRecord,
        attachment: SitePhotoAttachment,
        receivedDate: String,
        labReportNumber: String?,
        laboratoryName: String?,
        remarks: String?,
        actorName: String
    ): Result<Unit> {
        val now = Timestamp(Date())
        updateWorkspace { ws ->
            val merged = FdtCalculations.applySoftCopyUploadToRecord(
                record = record,
                attachment = attachment,
                receivedDate = receivedDate,
                labReportNumber = labReportNumber,
                laboratoryName = laboratoryName,
                remarks = remarks
            ).copy(modifiedByName = actorName, updatedAt = now)
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "DOC_CONTROL",
                entityId = record.id,
                entityRef = merged.labReportNumber ?: record.senderRefNumber,
                action = "UPLOAD_SOFT_COPY",
                actorUid = project.ownerUid,
                actorName = actorName,
                actorRole = project.roleFor(project.ownerUid).name,
                previousSummary = record.resolvedDocControlStatus().label,
                newSummary = "${merged.resolvedDocControlStatus().label} (${merged.softCopyFileName})",
                notes = remarks?.take(300),
                createdAt = now
            )
            ws.copy(
                records = ws.records.map { if (it.id == record.id) merged else it },
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(Unit)
    }

    override suspend fun receiveOriginalReport(
        project: FdtProject,
        record: FdtRecord,
        scanAttachment: SitePhotoAttachment,
        receivedDate: String,
        receivedTimestamp: String,
        receivedByName: String,
        labReportNumber: String?,
        laboratoryName: String?,
        remarks: String?
    ): Result<Unit> {
        val mergedRes = FdtCalculations.applyReceiveOriginalReportToRecord(
            record = record,
            scanAttachment = scanAttachment,
            receivedByName = receivedByName,
            receivedByUid = GUEST_UID,
            receivedDate = receivedDate,
            receivedTimestamp = receivedTimestamp,
            labReportNumber = labReportNumber,
            laboratoryName = laboratoryName,
            remarks = remarks
        )
        val merged = mergedRes.getOrElse { return Result.failure(it) }
        val now = Timestamp(Date())
        val updated = merged.copy(modifiedByName = receivedByName, updatedAt = now)
        updateWorkspace { ws ->
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "DOC_CONTROL",
                entityId = record.id,
                entityRef = updated.labReportNumber ?: record.senderRefNumber,
                action = "RECEIVE_ORIGINAL_REPORT",
                actorUid = GUEST_UID,
                actorName = receivedByName,
                actorRole = ProjectRole.Document_Controller.name,
                previousSummary = record.resolvedDocControlStatus().label,
                newSummary = "ORIGINAL RECEIVED – SCANNED & RECORDED by $receivedByName at $receivedTimestamp",
                notes = remarks?.take(300),
                createdAt = now
            )
            ws.copy(
                records = ws.records.map { if (it.id == record.id) updated else it },
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(Unit)
    }

    override suspend fun verifyOriginalReport(
        project: FdtProject,
        record: FdtRecord,
        verificationStatus: OriginalVerificationStatus,
        verifiedDate: String,
        remarks: String?,
        actorName: String
    ): Result<Unit> {
        val now = Timestamp(Date())
        val merged = FdtCalculations.applyOriginalVerificationToRecord(
            record = record,
            verificationStatus = verificationStatus,
            verifiedByName = actorName,
            verifiedDate = verifiedDate,
            remarks = remarks
        ).copy(modifiedByName = actorName, updatedAt = now)
        updateWorkspace { ws ->
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "DOC_CONTROL",
                entityId = record.id,
                entityRef = record.labReportNumber ?: record.senderRefNumber,
                action = "VERIFY_ORIGINAL_REPORT",
                actorUid = GUEST_UID,
                actorName = actorName,
                actorRole = ProjectRole.Document_Controller.name,
                previousSummary = record.originalVerificationStatusEnum.label,
                newSummary = "Original ${verificationStatus.label} (${merged.resolvedDocControlStatus().label})",
                notes = remarks?.take(300),
                createdAt = now
            )
            ws.copy(
                records = ws.records.map { if (it.id == record.id) merged else it },
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(Unit)
    }

    override suspend fun updateConsultantApproval(
        project: FdtProject,
        record: FdtRecord,
        approvalStatus: ConsultantApprovalStatus,
        approvedDate: String,
        remarks: String?,
        actorName: String
    ): Result<Unit> {
        val now = Timestamp(Date())
        val merged = FdtCalculations.applyConsultantApprovalToRecord(
            record = record,
            approvalStatus = approvalStatus,
            approvedByName = actorName,
            approvedDate = approvedDate,
            remarks = remarks
        ).copy(modifiedByName = actorName, updatedAt = now)
        updateWorkspace { ws ->
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "CONSULTANT_APPROVAL",
                entityId = record.id,
                entityRef = record.senderRefNumber,
                action = "CONSULTANT_APPROVAL",
                actorUid = GUEST_UID,
                actorName = actorName,
                actorRole = ProjectRole.QA_QC_Manager.name,
                previousSummary = record.consultantApprovalStatusEnum.label,
                newSummary = "Consultant ${approvalStatus.label} by $actorName on $approvedDate",
                notes = remarks?.take(300),
                createdAt = now
            )
            ws.copy(
                records = ws.records.map { if (it.id == record.id) merged else it },
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(Unit)
    }

    override suspend fun softDeleteFdtRecord(
        project: FdtProject,
        record: FdtRecord,
        reason: String,
        actorName: String
    ): Result<Unit> {
        val now = Timestamp(Date())
        updateWorkspace { ws ->
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "FDT",
                entityId = record.id,
                entityRef = record.senderRefNumber,
                action = "SOFT_DELETE_FDT",
                actorUid = project.ownerUid,
                actorName = actorName,
                actorRole = ProjectRole.Administrator.name,
                newSummary = "Archived in Guest Mode",
                notes = reason,
                createdAt = now
            )
            ws.copy(
                records = ws.records.map { if (it.id == record.id) it.copy(archived = true, updatedAt = now) else it },
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(Unit)
    }

    override suspend fun commitHistoricalImport(
        project: FdtProject,
        recordsToImport: List<FdtRecord>,
        fileName: String,
        fileType: String,
        totalRowsParsed: Int,
        skippedBlankCount: Int,
        flaggedCount: Int,
        duplicateCount: Int,
        actorName: String,
        bumpSequenceTo: Long?,
        updatedMaterialCounters: Map<String, Long>?
    ): Result<Int> {
        val now = Timestamp(Date())
        val batchId = newId("imp")
        val imported = recordsToImport.map { rec ->
            rec.copy(
                id = newId("fdt"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                importBatchId = batchId,
                sourceFileName = fileName,
                createdBy = project.ownerUid,
                createdByName = actorName,
                createdAt = now,
                updatedAt = now
            )
        }
        val batch = ImportBatch(
            id = batchId,
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            fileName = fileName,
            fileType = fileType,
            totalRowsParsed = totalRowsParsed.toLong(),
            importedCount = imported.size.toLong(),
            skippedBlankCount = skippedBlankCount.toLong(),
            flaggedCount = flaggedCount.toLong(),
            duplicateCount = duplicateCount.toLong(),
            importedBy = project.ownerUid,
            importedByName = actorName,
            createdAt = now
        )
        updateWorkspace { ws ->
            val updatedProjects = ws.projects.map {
                if (it.id == project.id) {
                    val nextSeq = if (bumpSequenceTo != null && bumpSequenceTo > it.nextRefSequence) bumpSequenceTo else it.nextRefSequence
                    val nextMats = updatedMaterialCounters ?: it.materialSerialCounters
                    it.copy(nextRefSequence = nextSeq, materialSerialCounters = nextMats, updatedAt = now)
                } else it
            }
            ws.copy(projects = updatedProjects, records = ws.records + imported, importBatches = ws.importBatches + batch)
        }
        return Result.success(imported.size)
    }

    override suspend fun saveScannedWirEntries(
        project: FdtProject,
        entries: List<WirEntry>,
        fileName: String,
        actorName: String
    ): Result<Int> {
        val now = Timestamp(Date())
        val saved = entries.map { e ->
            e.copy(
                id = newId("wir"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                sourceFileName = fileName,
                createdBy = project.ownerUid,
                createdAt = now,
                updatedAt = now
            )
        }
        updateWorkspace { ws -> ws.copy(wirEntries = ws.wirEntries + saved) }
        return Result.success(saved.size)
    }

    override suspend fun linkWirToFdt(
        project: FdtProject,
        wirEntry: WirEntry,
        fdtId: String,
        fdtRef: String
    ): Result<Unit> {
        val now = Timestamp(Date())
        updateWorkspace { ws ->
            ws.copy(
                wirEntries = ws.wirEntries.map {
                    if (it.id == wirEntry.id) {
                        it.copy(
                            linkedFdtId = fdtId,
                            linkedFdtRef = fdtRef,
                            status = WirStatus.FDT_LOGGED.name,
                            updatedAt = now
                        )
                    } else it
                }
            )
        }
        return Result.success(Unit)
    }

    override suspend fun saveMaterialTestingRequest(
        project: FdtProject,
        request: MaterialTestingRequest,
        actorName: String
    ): Result<String> {
        val now = Timestamp(Date())
        val mtrId = request.id.takeIf { it.isNotBlank() } ?: newId("mtr")
        val nextSerial = request.serialNumber.takeIf { it > 0L } ?: (
            (workspaceFlow.value.materialTestingRequests.filter { it.projectId == project.id }.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
        )
        val created = request.copy(
            id = mtrId,
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids.ifEmpty { listOf(GUEST_UID) },
            serialNumber = nextSerial,
            testMethodStandard = request.standardEnum.code,
            archived = false,
            createdBy = request.createdBy.ifBlank { GUEST_UID },
            createdByName = request.createdByName ?: actorName,
            createdAt = now,
            updatedAt = now
        )
        updateWorkspace { ws ->
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "MATERIAL_REQUEST",
                entityId = mtrId,
                entityRef = created.requestNumber,
                action = "CREATE_MATERIAL_REQUEST",
                actorUid = GUEST_UID,
                actorName = actorName,
                actorRole = ProjectRole.Administrator.name,
                newSummary = "${created.materialName} (${created.standardEnum.code}, FDT=${created.relatedToFdt})",
                createdAt = now
            )
            ws.copy(
                materialTestingRequests = ws.materialTestingRequests + created,
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(mtrId)
    }

    override suspend fun updateMaterialTestingRequest(
        project: FdtProject,
        request: MaterialTestingRequest,
        actorName: String
    ): Result<Unit> {
        val now = Timestamp(Date())
        updateWorkspace { ws ->
            val updated = request.copy(
                testMethodStandard = request.standardEnum.code,
                updatedAt = now
            )
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "MATERIAL_REQUEST",
                entityId = request.id,
                entityRef = request.requestNumber,
                action = "UPDATE_MATERIAL_REQUEST",
                actorUid = GUEST_UID,
                actorName = actorName,
                actorRole = ProjectRole.Administrator.name,
                newSummary = "${request.materialName}: ${request.statusEnum.label}, Lab=${request.labReportNumber ?: "-"}, MDD=${request.mddValue ?: "-"}",
                createdAt = now
            )
            ws.copy(
                materialTestingRequests = ws.materialTestingRequests.map {
                    if (it.id == request.id) updated else it
                },
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(Unit)
    }

    override suspend fun archiveMaterialTestingRequest(
        project: FdtProject,
        request: MaterialTestingRequest,
        actorName: String
    ): Result<Unit> {
        val now = Timestamp(Date())
        updateWorkspace { ws ->
            val log = AuditLogEntry(
                id = newId("log"),
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                entityType = "MATERIAL_REQUEST",
                entityId = request.id,
                entityRef = request.requestNumber,
                action = "ARCHIVE_MATERIAL_REQUEST",
                actorUid = GUEST_UID,
                actorName = actorName,
                actorRole = ProjectRole.Administrator.name,
                newSummary = "Archived material testing request ${request.requestNumber}",
                createdAt = now
            )
            ws.copy(
                materialTestingRequests = ws.materialTestingRequests.map {
                    if (it.id == request.id) it.copy(archived = true, updatedAt = now) else it
                },
                auditLogs = ws.auditLogs + log
            )
        }
        return Result.success(Unit)
    }

    override suspend fun seedReferenceDemoProject(actorName: String): Result<String> {
        val demo = buildInitialDemoWorkspace()
        val newProj = demo.projects.first().copy(id = newId("proj"))
        val newRecs = demo.records.map { it.copy(id = newId("fdt"), projectId = newProj.id) }
        val newMtrs = demo.materialTestingRequests.map { it.copy(id = newId("mtr"), projectId = newProj.id) }
        updateWorkspace { ws ->
            ws.copy(
                projects = ws.projects + newProj,
                records = ws.records + newRecs,
                materialTestingRequests = ws.materialTestingRequests + newMtrs
            )
        }
        return Result.success(newProj.id)
    }

    override suspend fun resetApplicationData(uid: String): Result<Unit> = runCatching {
        mutex.withLock {
            workspaceFlow.value = GuestWorkspace()
            withContext(Dispatchers.IO) {
                if (storeFile.exists()) {
                    storeFile.delete()
                }
                val exportsDir = File(appContext.cacheDir, "exports")
                if (exportsDir.exists()) {
                    exportsDir.deleteRecursively()
                }
            }
        }
    }

    private fun buildInitialDemoWorkspace(): GuestWorkspace {
        val now = Timestamp(Date())
        val guestUid = GUEST_UID
        val projId = "proj_guest_demo"
        val demoProj = FdtProject(
            id = projId,
            ownerUid = guestUid,
            memberUids = listOf(guestUid),
            memberRoles = mapOf(guestUid to ProjectRole.Administrator.name),
            projectName = "Al Fujairah Road Package (Guest Field)",
            contractNumber = "CMW-2016-NO15",
            employer = "Ministry of Infrastructure Development",
            consultant = "Parsons / Khatib & Alami",
            contractor = "GTL Civil Contracting LLC",
            location = "Al Fujairah Corridor",
            startDate = "2026-09-01",
            refPrefix = "GTL-EW-FDT-",
            nextRefSequence = 1545L,
            defaultAcceptanceCriteria = 95.0,
            layerAcceptanceCriteria = mapOf(
                "Embankment" to 95.0,
                "Emb FDN" to 95.0,
                "Formation" to 95.0,
                "Subgrade" to 98.0,
                "Backfilling" to 95.0,
                "Subbase" to 98.0,
                "Road Base" to 100.0
            ),
            createdAt = now,
            updatedAt = now
        )

        val demoRecords = listOf(
            FdtRecord(
                id = "fdt_guest_1",
                projectId = projId,
                ownerUid = guestUid,
                memberUids = listOf(guestUid),
                serialNumber = 1L,
                testingDate = "2026-10-14",
                wirNumber = "GTL-WIR-EW-0102",
                senderRefNumber = "GTL-EW-FDT-1539",
                packageName = "Pkg-1",
                roadStructure = "Main Carriageway",
                chainageFrom = "12+100",
                chainageTo = "12+300",
                locationDisplay = "Ch 12+100 to 12+300",
                side = "LHS",
                requiredTests = 3L,
                totalTestsDone = 3L,
                layerRefNo = "EMB-L14",
                layerReference = "Embankment",
                layerThicknessMm = 250.0,
                mdd = 2.16,
                omc = 7.2,
                acceptanceThreshold = 95.0,
                hasConfiguredCriteria = true,
                overallResult = FdtResult.PASS.name,
                testCategory = FdtTestCategory.REGULAR.name,
                status = FdtStatus.REVIEWED.name,
                labReportNumber = "LAB-2026-1001",
                labReportStatus = LabReportStatus.APPROVED.name,
                labReportDate = "2026-10-15",
                labFieldDensity = 2.09,
                labCompactionPct = 96.8,
                fdtReportNumber = "FDT-RPT-1539",
                laboratoryName = "Al Hoty Stanger Laboratories",
                testMethod = "Sand Replacement (ASTM D1556)",
                consultantApprovalStatus = ConsultantApprovalStatus.APPROVED.name,
                consultantApprovedBy = "Dr. Tariq Al-Mansoor",
                consultantApprovedDate = "2026-10-16",
                softCopyReceived = true,
                softCopyReceivedDate = "2026-10-15",
                softCopyFileName = "LAB-2026-1001_Signed.pdf",
                originalHardCopyStatus = OriginalHardCopyStatus.YES.name,
                originalReceivedDate = "2026-10-17",
                originalReceivedTimestamp = "2026-10-17 11:20",
                originalReceivedBy = "Document Controller",
                originalScanFileName = "ORIG_LAB-2026-1001.jpg",
                originalScanAttachmentId = "demo_orig_scan_1",
                originalVerificationStatus = OriginalVerificationStatus.VERIFIED.name,
                originalVerifiedBy = "QA/QC Manager",
                originalVerifiedDate = "2026-10-17",
                docControlStatus = DocumentControlStatus.VERIFIED_ARCHIVED.name,
                spots = listOf(
                    FdtTestSpot("gs1", "12+120", "L", 2.16, 7.2, 2.09, 96.8, FdtResult.PASS.name, wetDensity = 2.24, moistureContentPct = 7.1, sandWeightGrams = 3420.0, zone = "Zone-06(3B)", sheetNo = "Sheet-09", trenchNo = "Ch 12+100-300", testNo = 1),
                    FdtTestSpot("gs2", "12+200", "C", 2.16, 7.2, 2.07, 95.8, FdtResult.PASS.name, wetDensity = 2.22, moistureContentPct = 7.3, sandWeightGrams = 3380.0, zone = "Zone-06(3B)", sheetNo = "Sheet-09", trenchNo = "Ch 12+100-300", testNo = 2),
                    FdtTestSpot("gs3", "12+280", "R", 2.16, 7.2, 2.10, 97.2, FdtResult.PASS.name, wetDensity = 2.25, moistureContentPct = 7.0, sandWeightGrams = 3465.0, zone = "Zone-06(3B)", sheetNo = "Sheet-09", trenchNo = "Ch 12+100-300", testNo = 3)
                ),
                createdBy = guestUid,
                createdByName = "Guest Field Engineer",
                createdAt = now,
                updatedAt = now
            ),
            FdtRecord(
                id = "fdt_guest_2",
                projectId = projId,
                ownerUid = guestUid,
                memberUids = listOf(guestUid),
                serialNumber = 2L,
                testingDate = "2026-10-18",
                wirNumber = "GTL-WIR-EW-0108",
                senderRefNumber = "GTL-EW-FDT-1540",
                packageName = "Pkg-2",
                roadStructure = "Service Road",
                chainageFrom = "04+400",
                chainageTo = "04+550",
                locationDisplay = "Ch 04+400 to 04+550",
                side = "RHS",
                requiredTests = 2L,
                totalTestsDone = 2L,
                layerRefNo = "SG-01",
                layerReference = "Subgrade",
                layerThicknessMm = 300.0,
                mdd = 2.21,
                omc = 6.8,
                acceptanceThreshold = 98.0,
                hasConfiguredCriteria = true,
                overallResult = FdtResult.FAIL.name,
                testCategory = FdtTestCategory.REGULAR.name,
                status = FdtStatus.REVIEWED.name,
                retestCount = 1L,
                correctiveAction = "Moisture below OMC; scarify top 300mm, water, and re-compact.",
                remarks = "Failed at Ch 04+500 RHS (94.6% < 98.0%)",
                labReportNumber = "LAB-2026-1002",
                labReportStatus = LabReportStatus.REJECTED.name,
                labReportDate = "2026-10-19",
                fdtReportNumber = "FDT-RPT-1540",
                laboratoryName = "GeoTech Testing Services",
                testMethod = "Sand Replacement (ASTM D1556)",
                consultantApprovalStatus = ConsultantApprovalStatus.REJECTED.name,
                softCopyReceived = true,
                softCopyReceivedDate = "2026-10-19",
                softCopyFileName = "LAB-2026-1002.pdf",
                originalHardCopyStatus = OriginalHardCopyStatus.PENDING.name,
                docControlStatus = DocumentControlStatus.SOFT_COPY_RECEIVED_ORIGINAL_PENDING.name,
                spots = listOf(
                    FdtTestSpot("gs4", "04+430", "L", 2.21, 6.8, 2.18, 98.6, FdtResult.PASS.name, wetDensity = 2.33, moistureContentPct = 6.9, sandWeightGrams = 3510.0, zone = "Zone-02(3B)", sheetNo = "Sheet-05", trenchNo = "TT-3B-042", testNo = 1),
                    FdtTestSpot("gs5", "04+500", "R", 2.21, 6.8, 2.09, 94.6, FdtResult.FAIL.name, remarks = "Dry soil / low density", wetDensity = 2.19, moistureContentPct = 4.8, sandWeightGrams = 3290.0, zone = "Zone-02(3B)", sheetNo = "Sheet-05", trenchNo = "TT-3B-042", testNo = 2)
                ),
                createdBy = guestUid,
                createdByName = "Guest Field Engineer",
                createdAt = now,
                updatedAt = now
            ),
            FdtRecord(
                id = "fdt_guest_3",
                projectId = projId,
                ownerUid = guestUid,
                memberUids = listOf(guestUid),
                serialNumber = 3L,
                testingDate = "2026-10-20",
                wirNumber = "GTL-WIR-EW-0108-R1",
                senderRefNumber = "GTL-EW-FDT-1541",
                packageName = "Pkg-2",
                roadStructure = "Service Road",
                chainageFrom = "04+450",
                chainageTo = "04+550",
                locationDisplay = "Ch 04+450 to 04+550",
                side = "RHS",
                requiredTests = 2L,
                totalTestsDone = 2L,
                layerRefNo = "SG-01",
                layerReference = "Subgrade",
                layerThicknessMm = 300.0,
                mdd = 2.21,
                omc = 6.8,
                acceptanceThreshold = 98.0,
                hasConfiguredCriteria = true,
                overallResult = FdtResult.PASS.name,
                testCategory = FdtTestCategory.RETEST.name,
                status = FdtStatus.REVIEWED.name,
                parentFdtId = "fdt_guest_2",
                parentFdtRef = "GTL-EW-FDT-1540",
                remarks = "RETEST - GTL-EW-FDT-1540 | Passed after moisture conditioning",
                labReportNumber = "LAB-2026-1003",
                labReportStatus = LabReportStatus.APPROVED.name,
                labReportDate = "2026-10-21",
                fdtReportNumber = "FDT-RPT-1541",
                laboratoryName = "Al Hoty Stanger Laboratories",
                testMethod = "Sand Replacement (ASTM D1556)",
                consultantApprovalStatus = ConsultantApprovalStatus.PENDING.name,
                softCopyReceived = true,
                softCopyReceivedDate = "2026-10-21",
                softCopyFileName = "LAB-2026-1003.pdf",
                originalHardCopyStatus = OriginalHardCopyStatus.YES.name,
                originalReceivedDate = "2026-10-22",
                originalReceivedTimestamp = "2026-10-22 14:05",
                originalReceivedBy = "Document Controller",
                originalScanFileName = "ORIG_LAB-2026-1003.jpg",
                originalScanAttachmentId = "demo_orig_scan_3",
                originalVerificationStatus = OriginalVerificationStatus.AWAITING_VERIFICATION.name,
                docControlStatus = DocumentControlStatus.ORIGINAL_RECEIVED_SCANNED_RECORDED.name,
                spots = listOf(
                    FdtTestSpot("gs6", "04+480", "C", 2.21, 6.8, 2.18, 98.6, FdtResult.PASS.name, wetDensity = 2.33, moistureContentPct = 6.7, sandWeightGrams = 3525.0, zone = "Zone-02(3B)", sheetNo = "Sheet-05", trenchNo = "TT-3B-042", testNo = 1),
                    FdtTestSpot("gs7", "04+510", "R", 2.21, 6.8, 2.19, 99.1, FdtResult.PASS.name, wetDensity = 2.34, moistureContentPct = 6.9, sandWeightGrams = 3540.0, zone = "Zone-02(3B)", sheetNo = "Sheet-05", trenchNo = "TT-3B-042", testNo = 2)
                ),
                createdBy = guestUid,
                createdByName = "Guest Field Engineer",
                createdAt = now,
                updatedAt = now
            ),
            FdtRecord(
                id = "fdt_guest_4",
                projectId = projId,
                ownerUid = guestUid,
                memberUids = listOf(guestUid),
                serialNumber = 4L,
                testingDate = "2026-11-04",
                wirNumber = "GTL-WIR-STR-0215",
                senderRefNumber = "GTL-EW-FDT-1542",
                packageName = "Pkg-1",
                roadStructure = "Culvert Backfill",
                chainageFrom = "14+020",
                chainageTo = "14+060",
                locationDisplay = "Ch 14+020 to 14+060",
                side = "LHS & RHS",
                requiredTests = 2L,
                totalTestsDone = 2L,
                layerRefNo = "BF-06",
                layerReference = "Backfilling",
                layerThicknessMm = 200.0,
                mdd = 2.14,
                omc = 7.8,
                acceptanceThreshold = 95.0,
                hasConfiguredCriteria = true,
                overallResult = FdtResult.PASS.name,
                testCategory = FdtTestCategory.DEEP_TEST.name,
                status = FdtStatus.SAVED.name,
                remarks = "DEEP TEST - Structural culvert wingwall lift 6",
                fdtReportNumber = "FDT-RPT-1542",
                laboratoryName = "Emirates Soil Lab",
                testMethod = "Sand Replacement (ASTM D1556)",
                consultantApprovalStatus = ConsultantApprovalStatus.PENDING.name,
                softCopyReceived = false,
                originalHardCopyStatus = OriginalHardCopyStatus.PENDING.name,
                docControlStatus = DocumentControlStatus.MISSING_SOFT_COPY.name,
                spots = listOf(
                    FdtTestSpot("gs8", "14+030", "LHS", 2.14, 7.8, 2.06, 96.3, FdtResult.PASS.name, wetDensity = 2.22, moistureContentPct = 7.7, sandWeightGrams = 3350.0, zone = "Zone-01(3B1)", sheetNo = "Sheet-02", trenchNo = "TT-3B1-175A", testNo = 1),
                    FdtTestSpot("gs9", "14+050", "RHS", 2.14, 7.8, 2.05, 95.8, FdtResult.PASS.name, wetDensity = 2.21, moistureContentPct = 7.9, sandWeightGrams = 3330.0, zone = "Zone-01(3B1)", sheetNo = "Sheet-02", trenchNo = "TT-3B1-175A", testNo = 2)
                ),
                createdBy = guestUid,
                createdByName = "Guest Field Engineer",
                createdAt = now,
                updatedAt = now
            )
        )

        val demoMaterialRequests = listOf(
            MaterialTestingRequest(
                id = "gmtr_1",
                projectId = projId,
                ownerUid = guestUid,
                memberUids = listOf(guestUid),
                serialNumber = 1L,
                requestNumber = "MTR-2026-001",
                requestDate = "2026-11-01",
                materialName = "Subgrade",
                materialSource = "Quarry Borrow Pit B",
                layerOrStructure = "Subgrade Top 300mm",
                requestScope = MaterialGroupScope.ALL_MATERIALS.name,
                relatedToFdt = true,
                testMethodStandard = FdtTestingStandard.ASTM.code,
                requiredTests = listOf("MDD & OMC (Proctor)", "CBR", "Sieve Analysis"),
                projectRequirementNotes = "Min 98% MDD compaction; soaked CBR >= 15%",
                laboratoryName = "Al Fujairah Central GeoLab",
                labReportNumber = "LAB-MTR-401",
                mddValue = 2.21,
                omcValue = 6.5,
                cbrValue = 24.0,
                status = MaterialTestingRequestStatus.COMPLETED_PASS.name,
                softCopyReceived = true,
                originalReceived = true,
                linkedFdtRef = "GTL-EW-FDT-1540",
                remarks = "Approved for Subgrade compaction FDT baseline",
                createdBy = guestUid,
                createdByName = "Guest Field Engineer",
                createdAt = now,
                updatedAt = now
            ),
            MaterialTestingRequest(
                id = "gmtr_2",
                projectId = projId,
                ownerUid = guestUid,
                memberUids = listOf(guestUid),
                serialNumber = 2L,
                requestNumber = "MTR-2026-002",
                requestDate = "2026-11-03",
                materialName = "Subbase (Granular)",
                materialSource = "Hatta Crushing Plant",
                layerOrStructure = "Main Carriageway Subbase",
                requestScope = MaterialGroupScope.AS_PER_REQUIREMENTS.name,
                relatedToFdt = true,
                testMethodStandard = FdtTestingStandard.BS_EN.code,
                requiredTests = listOf("MDD & OMC (Proctor)", "CBR", "Los Angeles Abrasion"),
                projectRequirementNotes = "BSEN BS 1377 / EN 13286-2 vibrating hammer Proctor as per consultant instruction",
                laboratoryName = "Emirates Soil Lab",
                status = MaterialTestingRequestStatus.IN_LAB.name,
                softCopyReceived = false,
                originalReceived = false,
                remarks = "Sample delivered to lab; awaiting Proctor MDD/OMC report",
                createdBy = guestUid,
                createdByName = "Guest Field Engineer",
                createdAt = now,
                updatedAt = now
            ),
            MaterialTestingRequest(
                id = "gmtr_3",
                projectId = projId,
                ownerUid = guestUid,
                memberUids = listOf(guestUid),
                serialNumber = 3L,
                requestNumber = "MTR-2026-003",
                requestDate = "2026-11-04",
                materialName = "Structural Concrete",
                materialSource = "ReadyMix Plant 2",
                layerOrStructure = "Box Culvert Wingwall",
                requestScope = MaterialGroupScope.ALL_MATERIALS.name,
                relatedToFdt = false,
                testMethodStandard = FdtTestingStandard.ASTM.code,
                requiredTests = listOf("Compressive Strength (7/28d)", "Slump / Workability"),
                projectRequirementNotes = "C40/50 SRC Concrete 28-day cube strength >= 50 MPa",
                laboratoryName = "Al Fujairah Central GeoLab",
                status = MaterialTestingRequestStatus.SAMPLE_COLLECTED.name,
                softCopyReceived = false,
                originalReceived = false,
                remarks = "Non-FDT structural concrete request (excluded from FDT Material Quality Register)",
                createdBy = guestUid,
                createdByName = "Guest Field Engineer",
                createdAt = now,
                updatedAt = now
            )
        )

        return GuestWorkspace(
            projects = listOf(demoProj),
            records = demoRecords,
            materialTestingRequests = demoMaterialRequests
        )
    }

    private fun writeWorkspaceFile(ws: GuestWorkspace) {
        val root = JSONObject()
        root.put("projects", JSONArray().apply {
            ws.projects.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("ownerUid", p.ownerUid)
                    put("memberUids", JSONArray(p.memberUids))
                    put("memberRoles", JSONObject(p.memberRoles))
                    put("projectName", p.projectName)
                    put("contractNumber", p.contractNumber)
                    put("employer", p.employer ?: "")
                    put("consultant", p.consultant ?: "")
                    put("contractor", p.contractor ?: "")
                    put("subContractor", p.subContractor ?: "")
                    put("location", p.location ?: "")
                    put("startDate", p.startDate ?: "")
                    put("completionDate", p.completionDate ?: "")
                    put("description", p.description ?: "")
                    put("active", p.active)
                    put("logoDataUri", p.logoDataUri ?: "")
                    put("employerLogoDataUri", p.employerLogoDataUri ?: "")
                    put("consultantLogoDataUri", p.consultantLogoDataUri ?: "")
                    put("contractorLogoDataUri", p.contractorLogoDataUri ?: "")
                    put("subContractorLogoDataUri", p.subContractorLogoDataUri ?: "")
                    put("consultantRequestTemplateFileName", p.consultantRequestTemplateFileName ?: "")
                    put("consultantRequestTemplateMimeType", p.consultantRequestTemplateMimeType ?: "")
                    put("consultantRequestTemplateDataUri", p.consultantRequestTemplateDataUri ?: "")
                    put("consultantRequestTemplateNotes", p.consultantRequestTemplateNotes ?: "")
                    put("projectDocuments", JSONArray().apply {
                        p.projectDocuments.forEach { d ->
                            put(JSONObject().apply {
                                put("docId", d.docId)
                                put("title", d.title)
                                put("category", d.category)
                                put("fileName", d.fileName)
                                put("mimeType", d.mimeType)
                                put("summaryNotes", d.summaryNotes)
                                put("uploadedByName", d.uploadedByName)
                                put("uploadedAtDisplay", d.uploadedAtDisplay)
                            })
                        }
                    })
                    put("refPrefix", p.refPrefix)
                    put("nextRefSequence", p.nextRefSequence)
                    put("materialSerialCounters", JSONObject(p.materialSerialCounters))
                    if (p.defaultAcceptanceCriteria != null) put("defaultAcceptanceCriteria", p.defaultAcceptanceCriteria)
                    put("layerAcceptanceCriteria", JSONObject(p.layerAcceptanceCriteria))
                    put("packageOptions", JSONArray(p.packageOptions))
                    put("roadOptions", JSONArray(p.roadOptions))
                    put("layerOptions", JSONArray(p.layerOptions))
                    put("sideOptions", JSONArray(p.sideOptions))
                    put("spotPositionOptions", JSONArray(p.spotPositionOptions))
                    put("archived", p.archived)
                })
            }
        })
        root.put("records", JSONArray().apply {
            ws.records.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("projectId", r.projectId)
                    put("ownerUid", r.ownerUid)
                    put("serialNumber", r.serialNumber)
                    put("materialSerialNumber", r.materialSerialNumber)
                    put("materialSerialLabel", r.materialSerialLabel ?: "")
                    put("qualityTestReportRef", r.qualityTestReportRef ?: "")
                    put("testingDate", r.testingDate)
                    put("wirNumber", r.wirNumber ?: "")
                    put("senderRefNumber", r.senderRefNumber)
                    put("packageName", r.packageName ?: "")
                    put("roadStructure", r.roadStructure ?: "")
                    put("chainageFrom", r.chainageFrom ?: "")
                    put("chainageTo", r.chainageTo ?: "")
                    put("locationDisplay", r.locationDisplay ?: "")
                    put("side", r.side ?: "")
                    put("requiredTests", r.requiredTests)
                    put("totalTestsDone", r.totalTestsDone)
                    put("layerRefNo", r.layerRefNo ?: "")
                    put("layerReference", r.layerReference ?: "")
                    put("soilType", r.soilType ?: "")
                    if (r.layerThicknessMm != null) put("layerThicknessMm", r.layerThicknessMm)
                    if (r.mdd != null) put("mdd", r.mdd)
                    if (r.omc != null) put("omc", r.omc)
                    if (r.acceptanceThreshold != null) put("acceptanceThreshold", r.acceptanceThreshold)
                    put("hasConfiguredCriteria", r.hasConfiguredCriteria)
                    put("overallResult", r.overallResult)
                    put("testCategory", r.testCategory)
                    put("status", r.status)
                    put("parentFdtId", r.parentFdtId ?: "")
                    put("parentFdtRef", r.parentFdtRef ?: "")
                    put("retestCount", r.retestCount)
                    put("correctiveAction", r.correctiveAction ?: "")
                    put("remarks", r.remarks ?: "")
                    put("labReportNumber", r.labReportNumber ?: "")
                    put("labReportStatus", r.labReportStatus)
                    put("labReportDate", r.labReportDate ?: "")
                    if (r.labFieldDensity != null) put("labFieldDensity", r.labFieldDensity)
                    if (r.labCompactionPct != null) put("labCompactionPct", r.labCompactionPct)
                    put("labReportNotes", r.labReportNotes ?: "")
                    put("fdtReportNumber", r.fdtReportNumber ?: "")
                    put("laboratoryName", r.laboratoryName ?: "")
                    put("testMethod", r.testMethod ?: "")
                    put("consultantApprovalStatus", r.consultantApprovalStatus)
                    put("consultantApprovedBy", r.consultantApprovedBy ?: "")
                    put("consultantApprovedDate", r.consultantApprovedDate ?: "")
                    put("consultantApprovalRemarks", r.consultantApprovalRemarks ?: "")
                    put("softCopyReceived", r.softCopyReceived)
                    put("softCopyReceivedDate", r.softCopyReceivedDate ?: "")
                    put("softCopyFileName", r.softCopyFileName ?: "")
                    put("softCopyAttachmentId", r.softCopyAttachmentId ?: "")
                    put("originalHardCopyStatus", r.originalHardCopyStatus)
                    put("originalReceivedDate", r.originalReceivedDate ?: "")
                    put("originalReceivedTimestamp", r.originalReceivedTimestamp ?: "")
                    put("originalReceivedBy", r.originalReceivedBy ?: "")
                    put("originalReceivedByUid", r.originalReceivedByUid ?: "")
                    put("originalScanFileName", r.originalScanFileName ?: "")
                    put("originalScanAttachmentId", r.originalScanAttachmentId ?: "")
                    put("originalVerificationStatus", r.originalVerificationStatus)
                    put("originalVerifiedBy", r.originalVerifiedBy ?: "")
                    put("originalVerifiedDate", r.originalVerifiedDate ?: "")
                    put("docControlStatus", r.docControlStatus)
                    put("docControllerRemarks", r.docControllerRemarks ?: "")
                    put("archived", r.archived)
                    put("createdBy", r.createdBy)
                    put("createdByName", r.createdByName ?: "")
                    put("updatedAtMs", r.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("spots", JSONArray().apply {
                        r.spots.forEach { s ->
                            put(JSONObject().apply {
                                put("spotId", s.spotId)
                                put("spotChainage", s.spotChainage)
                                put("spotPosition", s.spotPosition)
                                if (s.mddOverride != null) put("mddOverride", s.mddOverride)
                                if (s.omcOverride != null) put("omcOverride", s.omcOverride)
                                if (s.wetDensity != null) put("wetDensity", s.wetDensity)
                                if (s.moistureContentPct != null) put("moistureContentPct", s.moistureContentPct)
                                if (s.sandWeightGrams != null) put("sandWeightGrams", s.sandWeightGrams)
                                if (s.wetSoilPlusTrayGrams != null) put("wetSoilPlusTrayGrams", s.wetSoilPlusTrayGrams)
                                if (s.trayWeightGrams != null) put("trayWeightGrams", s.trayWeightGrams)
                                if (s.sandBeforeGrams != null) put("sandBeforeGrams", s.sandBeforeGrams)
                                if (s.sandAfterGrams != null) put("sandAfterGrams", s.sandAfterGrams)
                                if (s.coneSandGrams != null) put("coneSandGrams", s.coneSandGrams)
                                if (s.sandBulkDensityGcc != null) put("sandBulkDensityGcc", s.sandBulkDensityGcc)
                                if (s.holeVolumeCc != null) put("holeVolumeCc", s.holeVolumeCc)
                                if (!s.moistureTinId.isNullOrBlank()) put("moistureTinId", s.moistureTinId)
                                if (s.wetSoilPlusTinGrams != null) put("wetSoilPlusTinGrams", s.wetSoilPlusTinGrams)
                                if (s.drySoilPlusTinGrams != null) put("drySoilPlusTinGrams", s.drySoilPlusTinGrams)
                                if (s.emptyTinGrams != null) put("emptyTinGrams", s.emptyTinGrams)
                                if (s.fieldDryDensity != null) put("fieldDryDensity", s.fieldDryDensity)
                                if (s.compactionPct != null) put("compactionPct", s.compactionPct)
                                put("result", s.result)
                                put("manualAssessed", s.manualAssessed)
                                put("remarks", s.remarks)
                                put("zone", s.zone)
                                put("sheetNo", s.sheetNo)
                                put("trenchNo", s.trenchNo)
                                if (s.testNo != null) put("testNo", s.testNo)
                            })
                        }
                    })
                    put("sitePhotos", JSONArray().apply {
                        r.sitePhotos.forEach { p ->
                            put(JSONObject().apply {
                                put("photoId", p.photoId)
                                put("dataUri", p.dataUri)
                                put("caption", p.caption)
                                put("attachmentType", p.attachmentType)
                                put("capturedByUid", p.capturedByUid)
                                put("capturedByName", p.capturedByName)
                                put("capturedAtDisplay", p.capturedAtDisplay)
                                put("fileName", p.fileName)
                                put("mimeType", p.mimeType)
                            })
                        }
                    })
                })
            }
        })
        root.put("wirEntries", JSONArray().apply {
            ws.wirEntries.forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("projectId", w.projectId)
                    put("ownerUid", w.ownerUid)
                    put("wirNumber", w.wirNumber)
                    put("packageName", w.packageName ?: "")
                    put("roadStructure", w.roadStructure ?: "")
                    put("location", w.location ?: "")
                    put("materialCategory", w.materialCategory)
                    put("fdtRequired", w.fdtRequired)
                    put("linkedFdtId", w.linkedFdtId ?: "")
                    put("linkedFdtRef", w.linkedFdtRef ?: "")
                    put("status", w.status)
                    put("notes", w.notes ?: "")
                    put("sourceFileName", w.sourceFileName ?: "")
                    put("createdBy", w.createdBy)
                    put("updatedAtMs", w.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                })
            }
        })
        root.put("auditLogs", JSONArray().apply {
            ws.auditLogs.takeLast(250).forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("projectId", a.projectId)
                    put("ownerUid", a.ownerUid)
                    put("entityType", a.entityType)
                    put("entityId", a.entityId)
                    put("entityRef", a.entityRef ?: "")
                    put("action", a.action)
                    put("actorUid", a.actorUid)
                    put("actorName", a.actorName ?: "")
                    put("actorRole", a.actorRole ?: "")
                    put("previousSummary", a.previousSummary ?: "")
                    put("newSummary", a.newSummary ?: "")
                    put("notes", a.notes ?: "")
                    put("createdAtMs", a.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                })
            }
        })
        root.put("materialTestingRequests", JSONArray().apply {
            ws.materialTestingRequests.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("projectId", m.projectId)
                    put("ownerUid", m.ownerUid)
                    put("serialNumber", m.serialNumber)
                    put("requestNumber", m.requestNumber)
                    put("requestDate", m.requestDate)
                    put("materialName", m.materialName)
                    put("materialSource", m.materialSource ?: "")
                    put("layerOrStructure", m.layerOrStructure ?: "")
                    put("requestScope", m.requestScope)
                    put("relatedToFdt", m.relatedToFdt)
                    put("testMethodStandard", m.standardEnum.code)
                    put("requiredTests", JSONArray(m.requiredTests))
                    put("projectRequirementNotes", m.projectRequirementNotes ?: "")
                    put("laboratoryName", m.laboratoryName ?: "")
                    put("labReportNumber", m.labReportNumber ?: "")
                    if (m.mddValue != null) put("mddValue", m.mddValue)
                    if (m.omcValue != null) put("omcValue", m.omcValue)
                    if (m.cbrValue != null) put("cbrValue", m.cbrValue)
                    put("status", m.status)
                    put("softCopyReceived", m.softCopyReceived)
                    put("originalReceived", m.originalReceived)
                    put("linkedFdtRef", m.linkedFdtRef ?: "")
                    put("remarks", m.remarks ?: "")
                    put("archived", m.archived)
                    put("createdBy", m.createdBy)
                    put("createdByName", m.createdByName ?: "")
                    put("updatedAtMs", m.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                })
            }
        })
            val chatArr = ws.chatMessages
        root.put("chatMessages", JSONArray().apply {
            chatArr.takeLast(300).forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("projectId", c.projectId)
                    put("ownerUid", c.ownerUid)
                    put("senderUid", c.senderUid)
                    put("senderName", c.senderName)
                    put("senderRole", c.senderRole)
                    put("activityTag", c.activityTag)
                    put("linkedFdtRef", c.linkedFdtRef ?: "")
                    put("messageText", c.messageText)
                    put("photoDataUri", c.photoDataUri ?: "")
                    put("photoCaption", c.photoCaption ?: "")
                    put("clientTimestampMs", c.clientTimestampMs)
                })
            }
        })
        storeFile.writeText(root.toString())
    }

    private fun parseWorkspaceJson(raw: String): GuestWorkspace {
        val root = JSONObject(raw)
        val projectsArr = root.optJSONArray("projects") ?: JSONArray()
        val projects = (0 until projectsArr.length()).map { i ->
            val o = projectsArr.getJSONObject(i)
            val rolesObj = o.optJSONObject("memberRoles") ?: JSONObject()
            val rolesMap = rolesObj.keys().asSequence().associateWith { rolesObj.getString(it) }
            val criteriaObj = o.optJSONObject("layerAcceptanceCriteria") ?: JSONObject()
            val criteriaMap = criteriaObj.keys().asSequence().associateWith { criteriaObj.getDouble(it) }
            val matSerialObj = o.optJSONObject("materialSerialCounters") ?: JSONObject()
            val matSerialMap = matSerialObj.keys().asSequence().associateWith { matSerialObj.optLong(it, 0L) }
            fun strList(key: String, fallback: List<String>): List<String> {
                val arr = o.optJSONArray(key) ?: return fallback
                return (0 until arr.length()).map { arr.getString(it) }
            }
            val docsArr = o.optJSONArray("projectDocuments") ?: JSONArray()
            val docs = (0 until docsArr.length()).map { idx ->
                val d = docsArr.getJSONObject(idx)
                ProjectDocumentAttachment(
                    docId = d.optString("docId"),
                    title = d.optString("title"),
                    category = d.optString("category", "Specification"),
                    fileName = d.optString("fileName"),
                    mimeType = d.optString("mimeType"),
                    summaryNotes = d.optString("summaryNotes"),
                    uploadedByName = d.optString("uploadedByName"),
                    uploadedAtDisplay = d.optString("uploadedAtDisplay")
                )
            }
            FdtProject(
                id = o.getString("id"),
                ownerUid = o.optString("ownerUid", GUEST_UID),
                memberUids = strList("memberUids", listOf(GUEST_UID)),
                memberRoles = rolesMap,
                projectName = o.getString("projectName"),
                contractNumber = o.getString("contractNumber"),
                employer = o.optString("employer").ifBlank { null },
                consultant = o.optString("consultant").ifBlank { null },
                contractor = o.optString("contractor").ifBlank { null },
                subContractor = o.optString("subContractor").ifBlank { null },
                location = o.optString("location").ifBlank { null },
                startDate = o.optString("startDate").ifBlank { null },
                completionDate = o.optString("completionDate").ifBlank { null },
                description = o.optString("description").ifBlank { null },
                active = o.optBoolean("active", true),
                logoDataUri = o.optString("logoDataUri").ifBlank { null },
                employerLogoDataUri = o.optString("employerLogoDataUri").ifBlank { null },
                consultantLogoDataUri = o.optString("consultantLogoDataUri").ifBlank { null },
                contractorLogoDataUri = o.optString("contractorLogoDataUri").ifBlank { null },
                subContractorLogoDataUri = o.optString("subContractorLogoDataUri").ifBlank { null },
                consultantRequestTemplateFileName = o.optString("consultantRequestTemplateFileName").ifBlank { null },
                consultantRequestTemplateMimeType = o.optString("consultantRequestTemplateMimeType").ifBlank { null },
                consultantRequestTemplateDataUri = o.optString("consultantRequestTemplateDataUri").ifBlank { null },
                consultantRequestTemplateNotes = o.optString("consultantRequestTemplateNotes").ifBlank { null },
                projectDocuments = docs,
                refPrefix = o.optString("refPrefix", "FDT-"),
                nextRefSequence = o.optLong("nextRefSequence", 1L),
                materialSerialCounters = matSerialMap,
                defaultAcceptanceCriteria = if (o.has("defaultAcceptanceCriteria")) o.getDouble("defaultAcceptanceCriteria") else null,
                layerAcceptanceCriteria = criteriaMap,
                packageOptions = strList("packageOptions", listOf("Pkg-1", "Pkg-2")),
                roadOptions = strList("roadOptions", listOf("Main Carriageway")),
                layerOptions = strList("layerOptions", listOf("Embankment", "Formation", "Subgrade", "Backfilling")),
                sideOptions = strList("sideOptions", listOf("LHS", "RHS", "LHS & RHS", "N/A")),
                spotPositionOptions = strList("spotPositionOptions", listOf("L", "C", "R")),
                archived = o.optBoolean("archived", false)
            )
        }

        val recordsArr = root.optJSONArray("records") ?: JSONArray()
        val records = (0 until recordsArr.length()).map { i ->
            val o = recordsArr.getJSONObject(i)
            val spotsArr = o.optJSONArray("spots") ?: JSONArray()
            val spots = (0 until spotsArr.length()).map { j ->
                val s = spotsArr.getJSONObject(j)
                val loadedComp = if (s.has("compactionPct") && !s.isNull("compactionPct")) {
                    FdtCalculations.validPositiveDoubleOrNull(s.getDouble("compactionPct"))
                } else null
                val loadedManual = s.optBoolean("manualAssessed", false)
                val rawResult = s.optString("result", FdtResult.PENDING.name)
                val normalizedResult = if (loadedComp == null && !loadedManual && rawResult == FdtResult.FAIL.name) {
                    FdtResult.PENDING.name
                } else rawResult
                FdtTestSpot(
                    spotId = s.getString("spotId"),
                    spotChainage = s.optString("spotChainage"),
                    spotPosition = s.optString("spotPosition", "L"),
                    mddOverride = if (s.has("mddOverride") && !s.isNull("mddOverride")) FdtCalculations.validPositiveDoubleOrNull(s.getDouble("mddOverride")) else null,
                    omcOverride = if (s.has("omcOverride") && !s.isNull("omcOverride")) s.getDouble("omcOverride") else null,
                    fieldDryDensity = if (s.has("fieldDryDensity") && !s.isNull("fieldDryDensity")) FdtCalculations.validPositiveDoubleOrNull(s.getDouble("fieldDryDensity")) else null,
                    compactionPct = loadedComp,
                    result = normalizedResult,
                    manualAssessed = loadedManual,
                    remarks = s.optString("remarks"),
                    wetDensity = if (s.has("wetDensity") && !s.isNull("wetDensity")) FdtCalculations.validPositiveDoubleOrNull(s.getDouble("wetDensity")) else null,
                    moistureContentPct = if (s.has("moistureContentPct") && !s.isNull("moistureContentPct")) s.getDouble("moistureContentPct") else null,
                    sandWeightGrams = if (s.has("sandWeightGrams") && !s.isNull("sandWeightGrams")) FdtCalculations.validPositiveDoubleOrNull(s.getDouble("sandWeightGrams")) else null,
                    wetSoilPlusTrayGrams = if (s.has("wetSoilPlusTrayGrams") && !s.isNull("wetSoilPlusTrayGrams")) s.getDouble("wetSoilPlusTrayGrams") else null,
                    trayWeightGrams = if (s.has("trayWeightGrams") && !s.isNull("trayWeightGrams")) s.getDouble("trayWeightGrams") else null,
                    sandBeforeGrams = if (s.has("sandBeforeGrams") && !s.isNull("sandBeforeGrams")) s.getDouble("sandBeforeGrams") else null,
                    sandAfterGrams = if (s.has("sandAfterGrams") && !s.isNull("sandAfterGrams")) s.getDouble("sandAfterGrams") else null,
                    coneSandGrams = if (s.has("coneSandGrams") && !s.isNull("coneSandGrams")) s.getDouble("coneSandGrams") else null,
                    sandBulkDensityGcc = if (s.has("sandBulkDensityGcc") && !s.isNull("sandBulkDensityGcc")) s.getDouble("sandBulkDensityGcc") else null,
                    holeVolumeCc = if (s.has("holeVolumeCc") && !s.isNull("holeVolumeCc")) s.getDouble("holeVolumeCc") else null,
                    moistureTinId = s.optString("moistureTinId").ifBlank { null },
                    wetSoilPlusTinGrams = if (s.has("wetSoilPlusTinGrams") && !s.isNull("wetSoilPlusTinGrams")) s.getDouble("wetSoilPlusTinGrams") else null,
                    drySoilPlusTinGrams = if (s.has("drySoilPlusTinGrams") && !s.isNull("drySoilPlusTinGrams")) s.getDouble("drySoilPlusTinGrams") else null,
                    emptyTinGrams = if (s.has("emptyTinGrams") && !s.isNull("emptyTinGrams")) s.getDouble("emptyTinGrams") else null,
                    zone = s.optString("zone", ""),
                    sheetNo = s.optString("sheetNo", ""),
                    trenchNo = s.optString("trenchNo", ""),
                    testNo = if (s.has("testNo") && !s.isNull("testNo")) s.getInt("testNo") else null
                )
            }
            val photosArr = o.optJSONArray("sitePhotos") ?: JSONArray()
            val photos = (0 until photosArr.length()).map { j ->
                val p = photosArr.getJSONObject(j)
                SitePhotoAttachment(
                    photoId = p.getString("photoId"),
                    dataUri = p.optString("dataUri"),
                    caption = p.optString("caption"),
                    attachmentType = p.optString("attachmentType", AttachmentKind.SITE_PHOTO.name),
                    capturedByUid = p.optString("capturedByUid"),
                    capturedByName = p.optString("capturedByName"),
                    capturedAtDisplay = p.optString("capturedAtDisplay"),
                    fileName = p.optString("fileName"),
                    mimeType = p.optString("mimeType")
                )
            }
            val updatedMs = o.optLong("updatedAtMs", System.currentTimeMillis())
            val ts = Timestamp(Date(updatedMs))
            FdtRecord(
                id = o.getString("id"),
                projectId = o.getString("projectId"),
                ownerUid = o.optString("ownerUid", GUEST_UID),
                memberUids = listOf(GUEST_UID),
                serialNumber = o.optLong("serialNumber", 1L),
                materialSerialNumber = o.optLong("materialSerialNumber", 0L),
                materialSerialLabel = o.optString("materialSerialLabel").ifBlank { null },
                qualityTestReportRef = o.optString("qualityTestReportRef").ifBlank { null },
                testingDate = o.optString("testingDate"),
                wirNumber = o.optString("wirNumber").ifBlank { null },
                senderRefNumber = o.optString("senderRefNumber"),
                packageName = o.optString("packageName").ifBlank { null },
                roadStructure = o.optString("roadStructure").ifBlank { null },
                chainageFrom = o.optString("chainageFrom").ifBlank { null },
                chainageTo = o.optString("chainageTo").ifBlank { null },
                locationDisplay = o.optString("locationDisplay").ifBlank { null },
                side = o.optString("side").ifBlank { null },
                requiredTests = o.optLong("requiredTests", 1L),
                totalTestsDone = o.optLong("totalTestsDone", spots.size.toLong()),
                layerRefNo = o.optString("layerRefNo").ifBlank { null },
                layerReference = o.optString("layerReference").ifBlank { null },
                soilType = o.optString("soilType").ifBlank { null },
                layerThicknessMm = if (o.has("layerThicknessMm")) o.getDouble("layerThicknessMm") else null,
                mdd = if (o.has("mdd")) o.getDouble("mdd") else null,
                omc = if (o.has("omc")) o.getDouble("omc") else null,
                acceptanceThreshold = if (o.has("acceptanceThreshold")) o.getDouble("acceptanceThreshold") else null,
                hasConfiguredCriteria = o.optBoolean("hasConfiguredCriteria", false),
                overallResult = o.optString("overallResult", FdtResult.PENDING.name),
                testCategory = o.optString("testCategory", FdtTestCategory.REGULAR.name),
                status = o.optString("status", FdtStatus.SAVED.name),
                parentFdtId = o.optString("parentFdtId").ifBlank { null },
                parentFdtRef = o.optString("parentFdtRef").ifBlank { null },
                retestCount = o.optLong("retestCount", 0L),
                correctiveAction = o.optString("correctiveAction").ifBlank { null },
                remarks = o.optString("remarks").ifBlank { null },
                spots = spots,
                sitePhotos = photos,
                labReportNumber = o.optString("labReportNumber").ifBlank { null },
                labReportStatus = o.optString("labReportStatus", LabReportStatus.PENDING.name),
                labReportDate = o.optString("labReportDate").ifBlank { null },
                labFieldDensity = if (o.has("labFieldDensity") && !o.isNull("labFieldDensity")) o.getDouble("labFieldDensity") else null,
                labCompactionPct = if (o.has("labCompactionPct") && !o.isNull("labCompactionPct")) o.getDouble("labCompactionPct") else null,
                labReportNotes = o.optString("labReportNotes").ifBlank { null },
                fdtReportNumber = o.optString("fdtReportNumber").ifBlank { null },
                laboratoryName = o.optString("laboratoryName").ifBlank { null },
                testMethod = o.optString("testMethod").ifBlank { null },
                consultantApprovalStatus = o.optString("consultantApprovalStatus", ConsultantApprovalStatus.PENDING.name),
                consultantApprovedBy = o.optString("consultantApprovedBy").ifBlank { null },
                consultantApprovedDate = o.optString("consultantApprovedDate").ifBlank { null },
                consultantApprovalRemarks = o.optString("consultantApprovalRemarks").ifBlank { null },
                softCopyReceived = o.optBoolean("softCopyReceived", false),
                softCopyReceivedDate = o.optString("softCopyReceivedDate").ifBlank { null },
                softCopyFileName = o.optString("softCopyFileName").ifBlank { null },
                softCopyAttachmentId = o.optString("softCopyAttachmentId").ifBlank { null },
                originalHardCopyStatus = o.optString("originalHardCopyStatus", OriginalHardCopyStatus.PENDING.name),
                originalReceivedDate = o.optString("originalReceivedDate").ifBlank { null },
                originalReceivedTimestamp = o.optString("originalReceivedTimestamp").ifBlank { null },
                originalReceivedBy = o.optString("originalReceivedBy").ifBlank { null },
                originalReceivedByUid = o.optString("originalReceivedByUid").ifBlank { null },
                originalScanFileName = o.optString("originalScanFileName").ifBlank { null },
                originalScanAttachmentId = o.optString("originalScanAttachmentId").ifBlank { null },
                originalVerificationStatus = o.optString("originalVerificationStatus", OriginalVerificationStatus.NOT_APPLICABLE.name),
                originalVerifiedBy = o.optString("originalVerifiedBy").ifBlank { null },
                originalVerifiedDate = o.optString("originalVerifiedDate").ifBlank { null },
                docControlStatus = o.optString("docControlStatus", DocumentControlStatus.MISSING_SOFT_COPY.name),
                docControllerRemarks = o.optString("docControllerRemarks").ifBlank { null },
                archived = o.optBoolean("archived", false),
                createdBy = o.optString("createdBy", GUEST_UID),
                createdByName = o.optString("createdByName").ifBlank { null },
                createdAt = ts,
                updatedAt = ts
            )
        }
        val wirsArr = root.optJSONArray("wirEntries") ?: JSONArray()
        val wirEntries = (0 until wirsArr.length()).map { i ->
            val o = wirsArr.getJSONObject(i)
            val ts = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
            WirEntry(
                id = o.getString("id"),
                projectId = o.getString("projectId"),
                ownerUid = o.optString("ownerUid", GUEST_UID),
                memberUids = listOf(GUEST_UID),
                wirNumber = o.optString("wirNumber"),
                packageName = o.optString("packageName").ifBlank { null },
                roadStructure = o.optString("roadStructure").ifBlank { null },
                location = o.optString("location").ifBlank { null },
                materialCategory = o.optString("materialCategory", "Imported Fill / Embankment"),
                fdtRequired = o.optBoolean("fdtRequired", true),
                linkedFdtId = o.optString("linkedFdtId").ifBlank { null },
                linkedFdtRef = o.optString("linkedFdtRef").ifBlank { null },
                status = o.optString("status", WirStatus.PENDING_FDT.name),
                notes = o.optString("notes").ifBlank { null },
                sourceFileName = o.optString("sourceFileName").ifBlank { null },
                createdBy = o.optString("createdBy", GUEST_UID),
                createdAt = ts,
                updatedAt = ts
            )
        }
        val logsArr = root.optJSONArray("auditLogs") ?: JSONArray()
        val auditLogs = (0 until logsArr.length()).map { i ->
            val o = logsArr.getJSONObject(i)
            val ts = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis())))
            AuditLogEntry(
                id = o.getString("id"),
                projectId = o.getString("projectId"),
                ownerUid = o.optString("ownerUid", GUEST_UID),
                memberUids = listOf(GUEST_UID),
                entityType = o.optString("entityType", "FDT"),
                entityId = o.optString("entityId"),
                entityRef = o.optString("entityRef").ifBlank { null },
                action = o.optString("action"),
                actorUid = o.optString("actorUid", GUEST_UID),
                actorName = o.optString("actorName").ifBlank { null },
                actorRole = o.optString("actorRole").ifBlank { null },
                previousSummary = o.optString("previousSummary").ifBlank { null },
                newSummary = o.optString("newSummary").ifBlank { null },
                notes = o.optString("notes").ifBlank { null },
                createdAt = ts
            )
        }
        val mtrsArr = root.optJSONArray("materialTestingRequests") ?: JSONArray()
        val materialTestingRequests = (0 until mtrsArr.length()).map { i ->
            val o = mtrsArr.getJSONObject(i)
            val ts = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
            val testsArr = o.optJSONArray("requiredTests") ?: JSONArray()
            val reqTests = (0 until testsArr.length()).map { testsArr.getString(it) }
            MaterialTestingRequest(
                id = o.getString("id"),
                projectId = o.getString("projectId"),
                ownerUid = o.optString("ownerUid", GUEST_UID),
                memberUids = listOf(GUEST_UID),
                serialNumber = o.optLong("serialNumber", 1L),
                requestNumber = o.optString("requestNumber"),
                requestDate = o.optString("requestDate"),
                materialName = o.optString("materialName"),
                materialSource = o.optString("materialSource").ifBlank { null },
                layerOrStructure = o.optString("layerOrStructure").ifBlank { null },
                requestScope = o.optString("requestScope", MaterialGroupScope.ALL_MATERIALS.name),
                relatedToFdt = o.optBoolean("relatedToFdt", true),
                testMethodStandard = FdtTestingStandard.fromRaw(o.optString("testMethodStandard", "ASTM")).code,
                requiredTests = reqTests,
                projectRequirementNotes = o.optString("projectRequirementNotes").ifBlank { null },
                laboratoryName = o.optString("laboratoryName").ifBlank { null },
                labReportNumber = o.optString("labReportNumber").ifBlank { null },
                mddValue = if (o.has("mddValue") && !o.isNull("mddValue")) o.getDouble("mddValue") else null,
                omcValue = if (o.has("omcValue") && !o.isNull("omcValue")) o.getDouble("omcValue") else null,
                cbrValue = if (o.has("cbrValue") && !o.isNull("cbrValue")) o.getDouble("cbrValue") else null,
                status = o.optString("status", MaterialTestingRequestStatus.REQUESTED.name),
                softCopyReceived = o.optBoolean("softCopyReceived", false),
                originalReceived = o.optBoolean("originalReceived", false),
                linkedFdtRef = o.optString("linkedFdtRef").ifBlank { null },
                remarks = o.optString("remarks").ifBlank { null },
                archived = o.optBoolean("archived", false),
                createdBy = o.optString("createdBy", GUEST_UID),
                createdByName = o.optString("createdByName").ifBlank { null },
                createdAt = ts,
                updatedAt = ts
            )
        }
        val chatArr = root.optJSONArray("chatMessages") ?: JSONArray()
        val chatMessages = (0 until chatArr.length()).map { i ->
            val o = chatArr.getJSONObject(i)
            val ms = o.optLong("clientTimestampMs", System.currentTimeMillis())
            ProjectChatMessage(
                id = o.optString("id"),
                projectId = o.optString("projectId"),
                ownerUid = o.optString("ownerUid", GUEST_UID),
                memberUids = listOf(GUEST_UID),
                senderUid = o.optString("senderUid", GUEST_UID),
                senderName = o.optString("senderName", "Guest Field Engineer"),
                senderRole = o.optString("senderRole", ProjectRole.Laboratory_Coordinator.name),
                activityTag = o.optString("activityTag", "Site Update"),
                linkedFdtRef = o.optString("linkedFdtRef").ifBlank { null },
                messageText = o.optString("messageText"),
                photoDataUri = o.optString("photoDataUri").ifBlank { null },
                photoCaption = o.optString("photoCaption").ifBlank { null },
                clientTimestampMs = ms,
                createdAt = Timestamp(Date(ms))
            )
        }
        return GuestWorkspace(
            projects = projects,
            records = records,
            auditLogs = auditLogs,
            wirEntries = wirEntries,
            materialTestingRequests = materialTestingRequests,
            chatMessages = chatMessages
        )
    }

    companion object {
        const val GUEST_UID = "guest_field_engineer"
    }
}
