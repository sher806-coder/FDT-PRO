package com.example.data

import android.content.Context
import com.example.domain.FdtCalculations
import com.example.firebase.FirestoreProvider
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AuditLogEntry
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
import com.example.model.ProjectChatMessage
import com.example.model.ProjectRole
import com.example.model.SitePhotoAttachment
import com.example.model.UserProfile
import com.example.model.WirEntry
import com.example.model.WirStatus
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID

class FirestoreFdtRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val networkMonitor: NetworkMonitor? = null,
    private val appContext: Context? = null
) : FdtRepository {

    override val isCloudBacked: Boolean = true

    constructor(
        context: Context,
        auth: FirebaseAuth,
        networkMonitor: NetworkMonitor? = null
    ) : this(
        FirestoreProvider.getInstance(context),
        auth,
        networkMonitor,
        context.applicationContext
    )

    private fun requireUid(): String =
        auth.currentUser?.uid ?: error("User must be signed in with Google.")

    private fun newDocId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private suspend fun awaitWriteWithOfflineSupport(
        task: Task<Void>,
        op: OperationType,
        path: String
    ) {
        task.addOnFailureListener { err ->
            handleFirestoreError(err, op, path)
        }
        val online = networkMonitor?.isOnline?.firstOrNull() ?: true
        val timeoutMs = if (online) 2500L else 250L
        withTimeoutOrNull(timeoutMs) {
            task.await()
        }
    }

    override fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }

    override suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?
    ): Result<Unit> = try {
        val current = requireUid()
        check(current == uid) { "Authenticated user mismatch." }
        val docRef = db.collection("users").document(uid)
        val existing = withTimeoutOrNull(2500L) { docRef.get().await() }
        if (existing != null && !existing.exists()) {
            val profile = UserProfile(
                uid = uid,
                displayName = displayName.ifBlank { email.substringBefore("@").ifBlank { "Engineer" } },
                email = email,
                photoUrl = photoUrl,
                roleTitle = "QA/QC Engineer"
            )
            awaitWriteWithOfflineSupport(docRef.set(profile.toCreateMap()), OperationType.CREATE, "users/$uid")
        } else if (existing != null) {
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName.take(120).ifBlank { existing.getString("displayName") ?: "Engineer" },
                "email" to email.take(200),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank()) {
                updates["photoUrl"] = photoUrl.take(500)
            }
            awaitWriteWithOfflineSupport(docRef.update(updates), OperationType.UPDATE, "users/$uid")
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$uid")
        Result.failure(e)
    }

    override fun observeProjects(uid: String, email: String?): Flow<List<FdtProject>> {
        val byUidFlow = db.collection("projects")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(FdtProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

        val cleanEmail = email?.trim()?.lowercase()?.takeIf { it.contains("@") }
        val isVerifiedEmail = auth.currentUser?.isEmailVerified == true
        if (cleanEmail == null || !isVerifiedEmail) {
            return byUidFlow.map { list ->
                list.filter { !it.archived }.sortedBy { it.projectName.lowercase() }
            }
        }

        val byEmailFlow = db.collection("projects")
            .whereArrayContains("memberEmails", cleanEmail)
            .snapshots()
            .map { snap ->
                snap.toObjects(FdtProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(emptyList())
            }

        return combine(byUidFlow, byEmailFlow) { byUid, byEmail ->
            (byUid + byEmail)
                .distinctBy { it.id }
                .filter { !it.archived }
                .sortedBy { it.projectName.lowercase() }
        }
    }

    override fun observeFdtRecords(projectId: String, uid: String): Flow<List<FdtRecord>> =
        db.collection("projects").document(projectId)
            .collection("fdt_records")
            .whereArrayContains("memberUids", uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(FdtRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(pendingSync = doc.metadata.hasPendingWrites())
                }
                    .filter { !it.archived }
                    .sortedWith(
                        compareByDescending<FdtRecord> { it.serialNumber }
                            .thenByDescending { it.testingDate }
                    )
            }

    override fun observeCompletedFdtReports(projectId: String, uid: String): Flow<List<FdtRecord>> =
        observeFdtRecords(projectId, uid).map { records ->
            records.filter {
                it.statusEnum == FdtStatus.SAVED ||
                    it.statusEnum == FdtStatus.SUBMITTED ||
                    it.statusEnum == FdtStatus.REVIEWED
            }
        }

    override suspend fun getFdtReportById(projectId: String, fdtId: String): Result<FdtRecord?> = try {
        requireUid()
        val docRef = db.collection("projects").document(projectId)
            .collection("fdt_records").document(fdtId)
        val snap = runCatching {
            withTimeoutOrNull(2500L) { docRef.get().await() }
        }.getOrNull() ?: docRef.get(Source.CACHE).await()
        val record = if (snap.exists()) {
            snap.toObject(FdtRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.copy(pendingSync = snap.metadata.hasPendingWrites())
        } else null
        Result.success(record)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "projects/$projectId/fdt_records/$fdtId")
        Result.failure(e)
    }

    override fun observeAuditLogs(projectId: String, uid: String): Flow<List<AuditLogEntry>> =
        db.collection("projects").document(projectId)
            .collection("audit_logs")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    override fun observeImportBatches(projectId: String, uid: String): Flow<List<ImportBatch>> =
        db.collection("projects").document(projectId)
            .collection("import_batches")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ImportBatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    override fun observeWirEntries(projectId: String, uid: String): Flow<List<WirEntry>> =
        db.collection("projects").document(projectId)
            .collection("wir_entries")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(WirEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }

    override fun observeMaterialTestingRequests(projectId: String, uid: String): Flow<List<MaterialTestingRequest>> =
        db.collection("projects").document(projectId)
            .collection("material_testing_requests")
            .whereArrayContains("memberUids", uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(MaterialTestingRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(pendingSync = doc.metadata.hasPendingWrites())
                }
                    .filter { !it.archived }
                    .sortedWith(
                        compareByDescending<MaterialTestingRequest> { it.serialNumber }
                            .thenByDescending { it.requestDate }
                    )
            }

    override fun observeChatMessages(projectId: String, uid: String): Flow<List<ProjectChatMessage>> =
        db.collection("projects").document(projectId)
            .collection("chat_messages")
            .whereArrayContains("memberUids", uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(ProjectChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(pendingSync = doc.metadata.hasPendingWrites())
                }.sortedBy { it.clientTimestampMs }
            }

    override suspend fun sendChatMessage(
        project: FdtProject,
        message: ProjectChatMessage
    ): Result<String> = try {
        val uid = requireUid()
        val msgId = newDocId("msg")
        val clean = message.copy(
            id = "",
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = (project.memberUids + uid).distinct().take(25),
            senderUid = uid
        )
        awaitWriteWithOfflineSupport(
            db.collection("projects").document(project.id)
                .collection("chat_messages").document(msgId)
                .set(clean.toCreateMap()),
            OperationType.CREATE,
            "projects/${project.id}/chat_messages/$msgId"
        )
        Result.success(msgId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "projects/${project.id}/chat_messages")
        Result.failure(e)
    }

    override suspend fun createProject(project: FdtProject): Result<String> = try {
        val uid = requireUid()
        val id = newDocId("proj")
        val creatorEmail = (project.ownerEmail ?: auth.currentUser?.email)
            ?.trim()?.lowercase()?.takeIf { it.contains("@") }
        val mergedEmails = (project.memberEmails + listOfNotNull(creatorEmail))
            .map { it.trim().lowercase() }
            .filter { it.contains("@") }
            .distinct()
            .take(25)
        val sanitized = project.copy(
            id = "",
            ownerUid = uid,
            ownerEmail = creatorEmail,
            memberUids = (project.memberUids + uid).distinct().take(25),
            memberEmails = mergedEmails,
            memberRoles = project.memberRoles.toMutableMap().apply {
                this[uid] = ProjectRole.Administrator.name
            },
            archived = false
        )
        awaitWriteWithOfflineSupport(
            db.collection("projects").document(id).set(sanitized.toCreateMap()),
            OperationType.CREATE,
            "projects/$id"
        )
        logAuditInternal(
            project = sanitized.copy(id = id),
            entityType = "PROJECT",
            entityId = id,
            entityRef = sanitized.contractNumber,
            action = "CREATE_PROJECT",
            actorUid = uid,
            actorName = auth.currentUser?.displayName ?: "Administrator",
            previousSummary = null,
            newSummary = "Created project ${sanitized.projectName} (${sanitized.contractNumber})",
            notes = null
        )
        Result.success(id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "projects")
        Result.failure(e)
    }

    override suspend fun updateProject(project: FdtProject, actorName: String): Result<Unit> = try {
        val uid = requireUid()
        require(project.id.isNotBlank()) { "Project ID is required" }
        val updates = mutableMapOf<String, Any>(
            "memberUids" to project.memberUids.distinct().take(25),
            "memberEmails" to project.memberEmails.map { it.trim().lowercase() }.filter { it.contains("@") }.distinct().take(25),
            "memberRoles" to project.memberRoles,
            "projectName" to project.projectName.trim().take(200),
            "contractNumber" to project.contractNumber.trim().take(100),
            "active" to project.active,
            "projectDocuments" to project.projectDocuments.take(25).map { it.toMap() },
            "refPrefix" to project.refPrefix.trim().take(40).ifBlank { "FDT-" },
            "nextRefSequence" to project.nextRefSequence.coerceAtLeast(1L),
            "materialSerialCounters" to project.materialSerialCounters,
            "layerAcceptanceCriteria" to project.layerAcceptanceCriteria,
            "packageOptions" to project.packageOptions.take(50),
            "roadOptions" to project.roadOptions.take(50),
            "layerOptions" to project.layerOptions.take(50),
            "sideOptions" to project.sideOptions.take(20),
            "spotPositionOptions" to project.spotPositionOptions.take(20),
            "archived" to project.archived,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        updates["ownerEmail"] = project.ownerEmail?.trim()?.lowercase()?.take(200)?.ifBlank { null } ?: FieldValue.delete()
        updates["employer"] = project.employer?.trim()?.take(200)?.ifBlank { null } ?: FieldValue.delete()
        updates["consultant"] = project.consultant?.trim()?.take(200)?.ifBlank { null } ?: FieldValue.delete()
        updates["contractor"] = project.contractor?.trim()?.take(200)?.ifBlank { null } ?: FieldValue.delete()
        updates["subContractor"] = project.subContractor?.trim()?.take(200)?.ifBlank { null } ?: FieldValue.delete()
        updates["location"] = project.location?.trim()?.take(200)?.ifBlank { null } ?: FieldValue.delete()
        updates["startDate"] = project.startDate?.trim()?.take(40)?.ifBlank { null } ?: FieldValue.delete()
        updates["completionDate"] = project.completionDate?.trim()?.take(40)?.ifBlank { null } ?: FieldValue.delete()
        updates["description"] = project.description?.trim()?.take(1000)?.ifBlank { null } ?: FieldValue.delete()
        updates["logoDataUri"] = project.logoDataUri?.take(150000)?.ifBlank { null } ?: FieldValue.delete()
        updates["employerLogoDataUri"] = project.employerLogoDataUri?.take(150000)?.ifBlank { null } ?: FieldValue.delete()
        updates["consultantLogoDataUri"] = project.consultantLogoDataUri?.take(150000)?.ifBlank { null } ?: FieldValue.delete()
        updates["contractorLogoDataUri"] = project.contractorLogoDataUri?.take(150000)?.ifBlank { null } ?: FieldValue.delete()
        updates["subContractorLogoDataUri"] = project.subContractorLogoDataUri?.take(150000)?.ifBlank { null } ?: FieldValue.delete()
        updates["consultantRequestTemplateFileName"] = project.consultantRequestTemplateFileName?.trim()?.take(200)?.ifBlank { null } ?: FieldValue.delete()
        updates["consultantRequestTemplateMimeType"] = project.consultantRequestTemplateMimeType?.trim()?.take(100)?.ifBlank { null } ?: FieldValue.delete()
        updates["consultantRequestTemplateDataUri"] = project.consultantRequestTemplateDataUri?.take(450000)?.ifBlank { null } ?: FieldValue.delete()
        updates["consultantRequestTemplateNotes"] = project.consultantRequestTemplateNotes?.trim()?.take(1000)?.ifBlank { null } ?: FieldValue.delete()
        updates["preparedByName"] = project.preparedByName?.trim()?.take(120)?.ifBlank { null } ?: FieldValue.delete()
        updates["preparedBySignatureDataUri"] = project.preparedBySignatureDataUri?.take(150000)?.ifBlank { null } ?: FieldValue.delete()
        updates["checkedByName"] = project.checkedByName?.trim()?.take(120)?.ifBlank { null } ?: FieldValue.delete()
        updates["approvedByName"] = project.approvedByName?.trim()?.take(120)?.ifBlank { null } ?: FieldValue.delete()
        updates["chainageAssignments"] = project.chainageAssignments
            .filterKeys { it.isNotBlank() }
            .filterValues { it.isNotBlank() }
            .entries
            .take(40)
            .associate { it.key.trim().take(120) to it.value.trim().take(160) }
        updates["defaultAcceptanceCriteria"] = project.defaultAcceptanceCriteria ?: FieldValue.delete()

        awaitWriteWithOfflineSupport(
            db.collection("projects").document(project.id).update(updates),
            OperationType.UPDATE,
            "projects/${project.id}"
        )
        logAuditInternal(
            project = project,
            entityType = "PROJECT",
            entityId = project.id,
            entityRef = project.contractNumber,
            action = "UPDATE_PROJECT_SETTINGS",
            actorUid = uid,
            actorName = actorName,
            previousSummary = null,
            newSummary = "Updated settings/logos for ${project.projectName}",
            notes = null
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}")
        Result.failure(e)
    }

    override suspend fun claimInvitedProject(project: FdtProject, uid: String): Result<Unit> = try {
        val currentUid = requireUid()
        require(currentUid == uid) { "Authenticated user mismatch" }
        require(project.id.isNotBlank()) { "Project ID is required" }
        if (currentUid in project.memberUids) return Result.success(Unit)
        val updatedUids = (project.memberUids + currentUid).distinct().take(25)
        val updatedRoles = project.memberRoles.toMutableMap().apply {
            this[currentUid] = ProjectRole.QA_QC_Engineer.name
        }
        awaitWriteWithOfflineSupport(
            db.collection("projects").document(project.id).update(
                mapOf(
                    "memberUids" to updatedUids,
                    "memberRoles" to updatedRoles,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ),
            OperationType.UPDATE,
            "projects/${project.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}")
        Result.failure(e)
    }

    override suspend fun syncMemberUidsToProjectChildren(
        projectId: String,
        memberUids: List<String>
    ): Result<Int> = try {
        val uid = requireUid()
        require(projectId.isNotBlank()) { "Project ID is required" }
        val cleanMembers = (memberUids + uid).distinct().take(25)
        val subCollections = listOf(
            "fdt_records",
            "wir_entries",
            "material_testing_requests",
            "audit_logs",
            "import_batches",
            "chat_messages"
        )
        val projectRef = db.collection("projects").document(projectId)
        var updatedCount = 0
        for (sub in subCollections) {
            val snap = projectRef.collection(sub)
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val refsToUpdate = snap.documents.filter { doc ->
                val existing = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String }?.toSet() ?: emptySet()
                existing != cleanMembers.toSet()
            }.map { it.reference }
            for (chunk in refsToUpdate.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { ref -> batch.update(ref, "memberUids", cleanMembers) }
                awaitWriteWithOfflineSupport(
                    batch.commit(),
                    OperationType.UPDATE,
                    "projects/$projectId/$sub"
                )
                updatedCount += chunk.size
            }
        }
        Result.success(updatedCount)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/$projectId")
        Result.failure(e)
    }

    override suspend fun deleteProject(projectId: String, actorName: String): Result<Unit> = try {
        requireUid()
        require(projectId.isNotBlank()) { "Project ID is required" }
        deleteProjectAndSubcollections(projectId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "projects/$projectId")
        Result.failure(e)
    }

    override suspend fun setProjectActive(projectId: String, active: Boolean, actorName: String): Result<Unit> = try {
        requireUid()
        require(projectId.isNotBlank()) { "Project ID is required" }
        awaitWriteWithOfflineSupport(
            db.collection("projects").document(projectId).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ),
            OperationType.UPDATE,
            "projects/$projectId"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/$projectId")
        Result.failure(e)
    }

    override suspend fun saveFdtRecord(
        project: FdtProject,
        record: FdtRecord,
        existingRecords: List<FdtRecord>,
        actorName: String,
        bumpSequenceTo: Long?,
        updatedMaterialCounters: Map<String, Long>?
    ): Result<String> = try {
        val uid = requireUid()
        val cleanRef = record.senderRefNumber.trim()
        require(cleanRef.isNotBlank()) { "Sender's Reference Number is required." }

        val duplicate = existingRecords.firstOrNull {
            !it.archived &&
                it.id != record.id &&
                it.senderRefNumber.equals(cleanRef, ignoreCase = true)
        }
        require(duplicate == null) {
            "Duplicate FDT Reference '$cleanRef' already exists in this project."
        }

        val projRef = db.collection("projects").document(project.id)
        val fdtCol = projRef.collection("fdt_records")
        val isCreate = record.id.isBlank()
        val docId = if (isCreate) newDocId("fdt") else record.id
        val fdtDocRef = fdtCol.document(docId)

        val batch = db.batch()
        if (isCreate) {
            val nextSerial = (existingRecords.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
            val toWrite = record.copy(
                id = "",
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                serialNumber = if (record.serialNumber > 0L) record.serialNumber else nextSerial,
                senderRefNumber = cleanRef,
                totalTestsDone = record.spots.size.toLong(),
                archived = false,
                createdBy = uid,
                createdByName = actorName,
                modifiedBy = uid,
                modifiedByName = actorName
            )
            batch.set(fdtDocRef, toWrite.toCreateMap())
        } else {
            val role = project.roleFor(uid)
            val updates = mutableMapOf<String, Any>(
                "testingDate" to record.testingDate.trim().take(40),
                "totalTestsDone" to record.spots.size.toLong(),
                "requiredTests" to record.requiredTests.coerceIn(0L, 100L),
                "hasConfiguredCriteria" to record.hasConfiguredCriteria,
                "overallResult" to record.overallResult,
                "testCategory" to record.testCategory,
                "status" to record.status,
                "retestCount" to record.retestCount.coerceIn(0L, 100L),
                "spots" to record.spots.take(50).map { it.toMap() },
                "sitePhotos" to record.sitePhotos.take(20).map { it.toMap() },
                "labReportStatus" to record.labReportStatus,
                "modifiedBy" to uid,
                "modifiedByName" to actorName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            record.wirNumber?.let { updates["wirNumber"] = it.trim().take(100) }
            if (role.canManageQuality) {
                updates["senderRefNumber"] = cleanRef
                record.parentFdtId?.let { updates["parentFdtId"] = it.take(128) }
                record.parentFdtRef?.let { updates["parentFdtRef"] = it.take(100) }
            }
            record.packageName?.let { updates["packageName"] = it.trim().take(100) }
            record.roadStructure?.let { updates["roadStructure"] = it.trim().take(160) }
            record.chainageFrom?.let { updates["chainageFrom"] = it.trim().take(80) }
            record.chainageTo?.let { updates["chainageTo"] = it.trim().take(80) }
            updates["locationDisplay"] = record.resolvedLocation().take(160)
            record.side?.let { updates["side"] = it.trim().take(40) }
            record.layerRefNo?.let { updates["layerRefNo"] = it.trim().take(80) }
            record.layerReference?.let { updates["layerReference"] = it.trim().take(100) }
            record.soilType?.let { updates["soilType"] = it.trim().take(100) }
            record.layerThicknessMm?.let { updates["layerThicknessMm"] = it }
            record.mdd?.let { updates["mdd"] = it }
            record.omc?.let { updates["omc"] = it }
            record.acceptanceThreshold?.let { updates["acceptanceThreshold"] = it }
            record.correctiveAction?.let { updates["correctiveAction"] = it.trim().take(1000) }
            record.remarks?.let { updates["remarks"] = it.trim().take(1000) }
            record.labReportNumber?.takeIf { it.isNotBlank() }?.let { updates["labReportNumber"] = it.trim().take(100) }
            record.labReportDate?.takeIf { it.isNotBlank() }?.let { updates["labReportDate"] = it.trim().take(40) }
            record.labFieldDensity?.let { updates["labFieldDensity"] = it }
            record.labCompactionPct?.let { updates["labCompactionPct"] = it }
            record.labReportNotes?.takeIf { it.isNotBlank() }?.let { updates["labReportNotes"] = it.trim().take(500) }
            record.fdtReportNumber?.takeIf { it.isNotBlank() }?.let { updates["fdtReportNumber"] = it.trim().take(100) }
            record.laboratoryName?.takeIf { it.isNotBlank() }?.let { updates["laboratoryName"] = it.trim().take(140) }
            record.testMethod?.takeIf { it.isNotBlank() }?.let { updates["testMethod"] = it.trim().take(100) }
            record.materialSerialNumber?.takeIf { it > 0L }?.let { updates["materialSerialNumber"] = it }
            record.materialSerialLabel?.takeIf { it.isNotBlank() }?.let { updates["materialSerialLabel"] = it.trim().take(60) }
            record.qualityTestReportRef?.takeIf { it.isNotBlank() }?.let { updates["qualityTestReportRef"] = it.trim().take(120) }

            batch.update(fdtDocRef, updates)
        }

        val projBump = mutableMapOf<String, Any>()
        if (bumpSequenceTo != null && bumpSequenceTo > project.nextRefSequence) {
            projBump["nextRefSequence"] = bumpSequenceTo
        }
        if (updatedMaterialCounters != null && updatedMaterialCounters != project.materialSerialCounters) {
            projBump["materialSerialCounters"] = updatedMaterialCounters
        }
        if (projBump.isNotEmpty()) {
            projBump["updatedAt"] = FieldValue.serverTimestamp()
            batch.update(projRef, projBump)
        }

        val auditId = newDocId("log")
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "FDT",
            entityId = docId,
            entityRef = cleanRef,
            action = if (isCreate) "CREATE_FDT" else "UPDATE_FDT",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            previousSummary = if (isCreate) null else "Edited record $cleanRef",
            newSummary = "${record.status} | ${record.overallResult} | Spots: ${record.spots.size}/${record.requiredTests}",
            notes = record.remarks
        )
        batch.set(projRef.collection("audit_logs").document(auditId), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            batch.commit(),
            OperationType.WRITE,
            "projects/${project.id}/fdt_records/$docId"
        )
        Result.success(docId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "projects/${project.id}/fdt_records")
        Result.failure(e)
    }

    override suspend fun createRetest(
        project: FdtProject,
        originalFailed: FdtRecord,
        newRetestRecord: FdtRecord,
        existingRecords: List<FdtRecord>,
        actorName: String,
        bumpSequenceTo: Long?,
        updatedMaterialCounters: Map<String, Long>?
    ): Result<String> = try {
        val uid = requireUid()
        val cleanRef = newRetestRecord.senderRefNumber.trim()
        require(cleanRef.isNotBlank()) { "Retest Reference Number is required." }
        require(existingRecords.none { !it.archived && it.senderRefNumber.equals(cleanRef, ignoreCase = true) }) {
            "Duplicate FDT Reference '$cleanRef' already exists."
        }

        val projRef = db.collection("projects").document(project.id)
        val retestId = newDocId("fdt")
        val nextSerial = (existingRecords.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
        val retestNote = "RETEST - ${originalFailed.senderRefNumber}"
        val mergedRemarks = listOfNotNull(
            retestNote,
            newRetestRecord.remarks?.takeIf { it.isNotBlank() && !it.contains(retestNote, ignoreCase = true) }
        ).joinToString(" | ")

        val payload = newRetestRecord.copy(
            id = "",
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            serialNumber = nextSerial,
            senderRefNumber = cleanRef,
            testCategory = FdtTestCategory.RETEST.name,
            parentFdtId = originalFailed.id,
            parentFdtRef = originalFailed.senderRefNumber,
            remarks = mergedRemarks,
            totalTestsDone = newRetestRecord.spots.size.toLong(),
            archived = false,
            createdBy = uid,
            createdByName = actorName,
            modifiedBy = uid,
            modifiedByName = actorName
        )

        val batch = db.batch()
        batch.set(projRef.collection("fdt_records").document(retestId), payload.toCreateMap())
        // Preserve original failed record values; only increment retest counter & corrective action link
        batch.update(
            projRef.collection("fdt_records").document(originalFailed.id),
            mapOf(
                "retestCount" to (originalFailed.retestCount + 1L),
                "modifiedBy" to uid,
                "modifiedByName" to actorName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val projBump = mutableMapOf<String, Any>()
        if (bumpSequenceTo != null && bumpSequenceTo > project.nextRefSequence) {
            projBump["nextRefSequence"] = bumpSequenceTo
        }
        if (updatedMaterialCounters != null && updatedMaterialCounters != project.materialSerialCounters) {
            projBump["materialSerialCounters"] = updatedMaterialCounters
        }
        if (projBump.isNotEmpty()) {
            projBump["updatedAt"] = FieldValue.serverTimestamp()
            batch.update(projRef, projBump)
        }
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "RETEST",
            entityId = retestId,
            entityRef = cleanRef,
            action = "CREATE_RETEST",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            previousSummary = "Parent Failed FDT: ${originalFailed.senderRefNumber}",
            newSummary = "Created retest $cleanRef (${payload.overallResult})",
            notes = payload.correctiveAction
        )
        batch.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            batch.commit(),
            OperationType.WRITE,
            "projects/${project.id}/fdt_records/$retestId"
        )
        Result.success(retestId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "projects/${project.id}/fdt_records")
        Result.failure(e)
    }

    override suspend fun updateCorrectiveAction(
        project: FdtProject,
        record: FdtRecord,
        correctiveAction: String,
        remarks: String,
        actorName: String
    ): Result<Unit> = try {
        val uid = requireUid()
        val projRef = db.collection("projects").document(project.id)
        val batch = db.batch()
        batch.update(
            projRef.collection("fdt_records").document(record.id),
            mapOf(
                "correctiveAction" to correctiveAction.trim().take(1000),
                "remarks" to remarks.trim().take(1000),
                "modifiedBy" to uid,
                "modifiedByName" to actorName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "FDT",
            entityId = record.id,
            entityRef = record.senderRefNumber,
            action = "UPDATE_CORRECTIVE_ACTION",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            previousSummary = record.correctiveAction ?: "None",
            newSummary = correctiveAction.trim().take(500),
            notes = remarks.trim().take(300)
        )
        batch.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            batch.commit(),
            OperationType.UPDATE,
            "projects/${project.id}/fdt_records/${record.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/fdt_records/${record.id}")
        Result.failure(e)
    }

    override suspend fun updateRecordAttachments(
        project: FdtProject,
        record: FdtRecord,
        attachments: List<SitePhotoAttachment>,
        actionNote: String,
        actorName: String
    ): Result<Unit> = try {
        val uid = requireUid()
        require(record.id.isNotBlank()) { "FDT record ID is required" }
        val bounded = attachments.take(20)
        val projRef = db.collection("projects").document(project.id)
        val batch = db.batch()
        batch.update(
            projRef.collection("fdt_records").document(record.id),
            mapOf(
                "sitePhotos" to bounded.map { it.toMap() },
                "modifiedBy" to uid,
                "modifiedByName" to actorName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "FDT",
            entityId = record.id,
            entityRef = record.senderRefNumber,
            action = "ATTACH_NOTE_SKETCH",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            previousSummary = "${record.sitePhotos.size} attachment(s)",
            newSummary = "${bounded.size} attachment(s) on ${record.senderRefNumber}",
            notes = actionNote.take(300)
        )
        batch.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            batch.commit(),
            OperationType.UPDATE,
            "projects/${project.id}/fdt_records/${record.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/fdt_records/${record.id}")
        Result.failure(e)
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
    ): Result<Unit> = try {
        val uid = requireUid()
        require(record.id.isNotBlank()) { "FDT record ID is required" }
        val projRef = db.collection("projects").document(project.id)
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
        val updates = mutableMapOf<String, Any>(
            "labReportStatus" to merged.labReportStatus,
            "sitePhotos" to merged.sitePhotos.take(20).map { it.toMap() },
            "softCopyReceived" to merged.softCopyReceived,
            "docControlStatus" to merged.resolvedDocControlStatus().name,
            "modifiedBy" to uid,
            "modifiedByName" to actorName,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        merged.softCopyReceivedDate?.takeIf { it.isNotBlank() }?.let { updates["softCopyReceivedDate"] = it.take(40) }
        merged.softCopyFileName?.takeIf { it.isNotBlank() }?.let { updates["softCopyFileName"] = it.take(200) }
        merged.softCopyAttachmentId?.takeIf { it.isNotBlank() }?.let { updates["softCopyAttachmentId"] = it.take(64) }
        updates["labReportNumber"] = merged.labReportNumber?.take(100) ?: FieldValue.delete()
        updates["labReportDate"] = merged.labReportDate?.take(40) ?: FieldValue.delete()
        updates["labFieldDensity"] = merged.labFieldDensity ?: FieldValue.delete()
        updates["labCompactionPct"] = merged.labCompactionPct ?: FieldValue.delete()
        updates["labReportNotes"] = merged.labReportNotes?.take(500) ?: FieldValue.delete()
        if (applyToRegister) {
            updates["mdd"] = merged.mdd ?: FieldValue.delete()
            updates["omc"] = merged.omc ?: FieldValue.delete()
            updates["acceptanceThreshold"] = merged.acceptanceThreshold ?: FieldValue.delete()
            updates["hasConfiguredCriteria"] = merged.hasConfiguredCriteria
            updates["spots"] = merged.spots.map { it.toMap() }
            updates["totalTestsDone"] = merged.totalTestsDone
            updates["overallResult"] = merged.overallResult
        }

        val batch = db.batch()
        batch.update(projRef.collection("fdt_records").document(record.id), updates)
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "LAB_REPORT",
            entityId = record.id,
            entityRef = labReportNumber?.takeIf { it.isNotBlank() } ?: record.senderRefNumber,
            action = "UPDATE_LAB_REPORT",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            previousSummary = "${record.labReportStatus} | ${record.resolvedDocControlStatus().label}",
            newSummary = "Lab ${labReportStatus.label} (${labReportNumber ?: "-"}) for ${record.senderRefNumber} -> ${merged.overallResult} (${merged.resolvedDocControlStatus().label})",
            notes = labReportNotes?.take(300)
        )
        batch.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            batch.commit(),
            OperationType.UPDATE,
            "projects/${project.id}/fdt_records/${record.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/fdt_records/${record.id}")
        Result.failure(e)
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
    ): Result<Unit> = try {
        val uid = requireUid()
        require(record.id.isNotBlank()) { "FDT record ID is required" }
        val merged = FdtCalculations.applySoftCopyUploadToRecord(
            record = record,
            attachment = attachment,
            receivedDate = receivedDate,
            labReportNumber = labReportNumber,
            laboratoryName = laboratoryName,
            remarks = remarks
        )
        val projRef = db.collection("projects").document(project.id)
        val updates = mutableMapOf<String, Any>(
            "labReportStatus" to merged.labReportStatus,
            "softCopyReceived" to merged.softCopyReceived,
            "softCopyReceivedDate" to (merged.softCopyReceivedDate ?: receivedDate).take(40),
            "softCopyFileName" to (merged.softCopyFileName ?: "SoftCopy.pdf").take(200),
            "softCopyAttachmentId" to (merged.softCopyAttachmentId ?: attachment.photoId).take(64),
            "originalHardCopyStatus" to merged.originalHardCopyStatus,
            "docControlStatus" to merged.docControlStatus,
            "sitePhotos" to merged.sitePhotos.take(20).map { it.toMap() },
            "modifiedBy" to uid,
            "modifiedByName" to actorName,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        merged.labReportNumber?.takeIf { it.isNotBlank() }?.let { updates["labReportNumber"] = it.take(100) }
        merged.laboratoryName?.takeIf { it.isNotBlank() }?.let { updates["laboratoryName"] = it.take(140) }
        merged.docControllerRemarks?.takeIf { it.isNotBlank() }?.let { updates["docControllerRemarks"] = it.take(600) }

        val batch = db.batch()
        batch.update(projRef.collection("fdt_records").document(record.id), updates)
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "DOC_CONTROL",
            entityId = record.id,
            entityRef = merged.labReportNumber ?: record.senderRefNumber,
            action = "UPLOAD_SOFT_COPY",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            previousSummary = record.resolvedDocControlStatus().label,
            newSummary = "${merged.resolvedDocControlStatus().label} (${merged.softCopyFileName})",
            notes = remarks?.take(300)
        )
        batch.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            batch.commit(),
            OperationType.UPDATE,
            "projects/${project.id}/fdt_records/${record.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/fdt_records/${record.id}")
        Result.failure(e)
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
    ): Result<Unit> = try {
        val uid = requireUid()
        require(record.id.isNotBlank()) { "FDT record ID is required" }
        val merged = FdtCalculations.applyReceiveOriginalReportToRecord(
            record = record,
            scanAttachment = scanAttachment,
            receivedByName = receivedByName,
            receivedByUid = uid,
            receivedDate = receivedDate,
            receivedTimestamp = receivedTimestamp,
            labReportNumber = labReportNumber,
            laboratoryName = laboratoryName,
            remarks = remarks
        ).getOrThrow()

        val projRef = db.collection("projects").document(project.id)
        val updates = mutableMapOf<String, Any>(
            "originalHardCopyStatus" to merged.originalHardCopyStatus,
            "originalReceivedDate" to (merged.originalReceivedDate ?: receivedDate).take(40),
            "originalReceivedTimestamp" to (merged.originalReceivedTimestamp ?: receivedTimestamp).take(60),
            "originalReceivedBy" to (merged.originalReceivedBy ?: receivedByName).take(120),
            "originalReceivedByUid" to (merged.originalReceivedByUid ?: uid).take(128),
            "originalScanFileName" to (merged.originalScanFileName ?: "Original_Scan.jpg").take(200),
            "originalScanAttachmentId" to (merged.originalScanAttachmentId ?: scanAttachment.photoId).take(64),
            "originalVerificationStatus" to merged.originalVerificationStatus,
            "docControlStatus" to merged.docControlStatus,
            "sitePhotos" to merged.sitePhotos.take(20).map { it.toMap() },
            "modifiedBy" to uid,
            "modifiedByName" to receivedByName.take(120),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        merged.labReportNumber?.takeIf { it.isNotBlank() }?.let { updates["labReportNumber"] = it.take(100) }
        merged.laboratoryName?.takeIf { it.isNotBlank() }?.let { updates["laboratoryName"] = it.take(140) }
        merged.docControllerRemarks?.takeIf { it.isNotBlank() }?.let { updates["docControllerRemarks"] = it.take(600) }

        val batch = db.batch()
        batch.update(projRef.collection("fdt_records").document(record.id), updates)
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "DOC_CONTROL",
            entityId = record.id,
            entityRef = merged.labReportNumber ?: record.senderRefNumber,
            action = "RECEIVE_ORIGINAL_REPORT",
            actorUid = uid,
            actorName = receivedByName,
            actorRole = project.roleFor(uid).name,
            previousSummary = record.resolvedDocControlStatus().label,
            newSummary = "ORIGINAL RECEIVED – SCANNED & RECORDED by $receivedByName at $receivedTimestamp",
            notes = remarks?.take(300)
        )
        batch.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            batch.commit(),
            OperationType.UPDATE,
            "projects/${project.id}/fdt_records/${record.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/fdt_records/${record.id}")
        Result.failure(e)
    }

    override suspend fun verifyOriginalReport(
        project: FdtProject,
        record: FdtRecord,
        verificationStatus: com.example.model.OriginalVerificationStatus,
        verifiedDate: String,
        remarks: String?,
        actorName: String
    ): Result<Unit> = try {
        val uid = requireUid()
        require(record.id.isNotBlank()) { "FDT record ID is required" }
        val merged = FdtCalculations.applyOriginalVerificationToRecord(
            record = record,
            verificationStatus = verificationStatus,
            verifiedByName = actorName,
            verifiedDate = verifiedDate,
            remarks = remarks
        )
        val projRef = db.collection("projects").document(project.id)
        val updates = mutableMapOf<String, Any>(
            "originalVerificationStatus" to merged.originalVerificationStatus,
            "originalVerifiedBy" to actorName.take(120),
            "originalVerifiedDate" to verifiedDate.take(40),
            "docControlStatus" to merged.docControlStatus,
            "modifiedBy" to uid,
            "modifiedByName" to actorName,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        merged.docControllerRemarks?.takeIf { it.isNotBlank() }?.let { updates["docControllerRemarks"] = it.take(600) }

        val batch = db.batch()
        batch.update(projRef.collection("fdt_records").document(record.id), updates)
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "DOC_CONTROL",
            entityId = record.id,
            entityRef = record.labReportNumber ?: record.senderRefNumber,
            action = "VERIFY_ORIGINAL_REPORT",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            previousSummary = record.originalVerificationStatusEnum.label,
            newSummary = "Original ${verificationStatus.label} (${merged.resolvedDocControlStatus().label})",
            notes = remarks?.take(300)
        )
        batch.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            batch.commit(),
            OperationType.UPDATE,
            "projects/${project.id}/fdt_records/${record.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/fdt_records/${record.id}")
        Result.failure(e)
    }

    override suspend fun updateConsultantApproval(
        project: FdtProject,
        record: FdtRecord,
        approvalStatus: com.example.model.ConsultantApprovalStatus,
        approvedDate: String,
        remarks: String?,
        actorName: String
    ): Result<Unit> = try {
        val uid = requireUid()
        require(record.id.isNotBlank()) { "FDT record ID is required" }
        val merged = FdtCalculations.applyConsultantApprovalToRecord(
            record = record,
            approvalStatus = approvalStatus,
            approvedByName = actorName,
            approvedDate = approvedDate,
            remarks = remarks
        )
        val projRef = db.collection("projects").document(project.id)
        val updates = mutableMapOf<String, Any>(
            "consultantApprovalStatus" to merged.consultantApprovalStatus,
            "consultantApprovedBy" to actorName.take(120),
            "consultantApprovedDate" to approvedDate.take(40),
            "status" to merged.status,
            "modifiedBy" to uid,
            "modifiedByName" to actorName,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        merged.consultantApprovalRemarks?.takeIf { it.isNotBlank() }?.let { updates["consultantApprovalRemarks"] = it.take(500) }

        val batch = db.batch()
        batch.update(projRef.collection("fdt_records").document(record.id), updates)
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "CONSULTANT_APPROVAL",
            entityId = record.id,
            entityRef = record.senderRefNumber,
            action = "CONSULTANT_APPROVAL",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            previousSummary = record.consultantApprovalStatusEnum.label,
            newSummary = "Consultant ${approvalStatus.label} by $actorName on $approvedDate",
            notes = remarks?.take(300)
        )
        batch.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            batch.commit(),
            OperationType.UPDATE,
            "projects/${project.id}/fdt_records/${record.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/fdt_records/${record.id}")
        Result.failure(e)
    }

    override suspend fun softDeleteFdtRecord(
        project: FdtProject,
        record: FdtRecord,
        reason: String,
        actorName: String
    ): Result<Unit> = try {
        val uid = requireUid()
        val projRef = db.collection("projects").document(project.id)
        val batch = db.batch()
        batch.update(
            projRef.collection("fdt_records").document(record.id),
            mapOf(
                "archived" to true,
                "modifiedBy" to uid,
                "modifiedByName" to actorName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "FDT",
            entityId = record.id,
            entityRef = record.senderRefNumber,
            action = "SOFT_DELETE_FDT",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            previousSummary = "${record.testingDate} | ${record.layerReference ?: ""} | ${record.overallResult}",
            newSummary = "Archived by Administrator",
            notes = reason.ifBlank { "Soft-deleted from master register" }
        )
        batch.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            batch.commit(),
            OperationType.UPDATE,
            "projects/${project.id}/fdt_records/${record.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/fdt_records/${record.id}")
        Result.failure(e)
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
    ): Result<Int> = try {
        val uid = requireUid()
        val projRef = db.collection("projects").document(project.id)
        val batchId = newDocId("imp")

        val batchMeta = ImportBatch(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            fileName = fileName.take(200),
            fileType = fileType.take(30),
            importKind = "FDT_REGISTER",
            totalRowsParsed = totalRowsParsed.toLong(),
            importedCount = recordsToImport.size.toLong(),
            skippedBlankCount = skippedBlankCount.toLong(),
            flaggedCount = flaggedCount.toLong(),
            duplicateCount = duplicateCount.toLong(),
            importedBy = uid,
            importedByName = actorName
        )

        // Chunk Firestore WriteBatch safely (< 450 ops per batch)
        val chunks = recordsToImport.chunked(350)
        chunks.forEachIndexed { chunkIdx, chunk ->
            val wb = db.batch()
            chunk.forEach { rec ->
                val fdtId = newDocId("fdt")
                val clean = rec.copy(
                    id = "",
                    projectId = project.id,
                    ownerUid = project.ownerUid,
                    memberUids = project.memberUids,
                    importBatchId = batchId,
                    sourceFileName = fileName.take(200),
                    archived = false,
                    createdBy = uid,
                    createdByName = actorName,
                    modifiedBy = uid,
                    modifiedByName = actorName
                )
                wb.set(projRef.collection("fdt_records").document(fdtId), clean.toCreateMap())
            }
            if (chunkIdx == 0) {
                wb.set(projRef.collection("import_batches").document(batchId), batchMeta.toCreateMap())
                val projBump = mutableMapOf<String, Any>()
                if (bumpSequenceTo != null && bumpSequenceTo > project.nextRefSequence) {
                    projBump["nextRefSequence"] = bumpSequenceTo
                }
                if (updatedMaterialCounters != null && updatedMaterialCounters != project.materialSerialCounters) {
                    projBump["materialSerialCounters"] = updatedMaterialCounters
                }
                if (projBump.isNotEmpty()) {
                    projBump["updatedAt"] = FieldValue.serverTimestamp()
                    wb.update(projRef, projBump)
                }
                val audit = AuditLogEntry(
                    projectId = project.id,
                    ownerUid = project.ownerUid,
                    memberUids = project.memberUids,
                    entityType = "IMPORT",
                    entityId = batchId,
                    entityRef = fileName.take(100),
                    action = "IMPORT_HISTORICAL_REGISTER",
                    actorUid = uid,
                    actorName = actorName,
                    actorRole = project.roleFor(uid).name,
                    newSummary = "Imported ${recordsToImport.size} records from $fileName ($fileType); skipped $skippedBlankCount blank, $duplicateCount duplicate",
                    notes = "Flagged for review: $flaggedCount"
                )
                wb.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
            }
            awaitWriteWithOfflineSupport(
                wb.commit(),
                OperationType.WRITE,
                "projects/${project.id}/import_batches/$batchId"
            )
        }
        if (chunks.isEmpty()) {
            val wb = db.batch()
            wb.set(projRef.collection("import_batches").document(batchId), batchMeta.toCreateMap())
            awaitWriteWithOfflineSupport(
                wb.commit(),
                OperationType.WRITE,
                "projects/${project.id}/import_batches/$batchId"
            )
        }
        Result.success(recordsToImport.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "projects/${project.id}/import_batches")
        Result.failure(e)
    }

    override suspend fun saveScannedWirEntries(
        project: FdtProject,
        entries: List<WirEntry>,
        fileName: String,
        actorName: String
    ): Result<Int> = try {
        val uid = requireUid()
        val projRef = db.collection("projects").document(project.id)
        val wb = db.batch()
        entries.take(300).forEach { entry ->
            val wirId = newDocId("wir")
            val clean = entry.copy(
                id = "",
                projectId = project.id,
                ownerUid = project.ownerUid,
                memberUids = project.memberUids,
                sourceFileName = fileName.take(200),
                createdBy = uid
            )
            wb.set(projRef.collection("wir_entries").document(wirId), clean.toCreateMap())
        }
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "WIR_SCAN",
            entityId = newDocId("wirscan"),
            entityRef = fileName.take(100),
            action = "SCAN_WIR_REGISTER",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            newSummary = "Saved ${entries.size} scanned WIR entries from $fileName"
        )
        wb.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            wb.commit(),
            OperationType.WRITE,
            "projects/${project.id}/wir_entries"
        )
        Result.success(entries.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "projects/${project.id}/wir_entries")
        Result.failure(e)
    }

    override suspend fun linkWirToFdt(
        project: FdtProject,
        wirEntry: WirEntry,
        fdtId: String,
        fdtRef: String
    ): Result<Unit> = try {
        requireUid()
        awaitWriteWithOfflineSupport(
            db.collection("projects").document(project.id)
                .collection("wir_entries").document(wirEntry.id)
                .update(
                    mapOf(
                        "linkedFdtId" to fdtId,
                        "linkedFdtRef" to fdtRef,
                        "status" to WirStatus.FDT_LOGGED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ),
            OperationType.UPDATE,
            "projects/${project.id}/wir_entries/${wirEntry.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/wir_entries/${wirEntry.id}")
        Result.failure(e)
    }

    override suspend fun saveMaterialTestingRequest(
        project: FdtProject,
        request: MaterialTestingRequest,
        actorName: String
    ): Result<String> = try {
        val uid = requireUid()
        val mtrId = request.id.takeIf { it.isNotBlank() } ?: newDocId("mtr")
        val clean = request.copy(
            id = mtrId,
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids.distinct().take(25),
            testMethodStandard = request.standardEnum.code,
            archived = false,
            createdBy = request.createdBy.ifBlank { uid },
            createdByName = request.createdByName ?: actorName
        )
        val projRef = db.collection("projects").document(project.id)
        val wb = db.batch()
        wb.set(projRef.collection("material_testing_requests").document(mtrId), clean.toCreateMap())
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "MATERIAL_REQUEST",
            entityId = mtrId,
            entityRef = clean.requestNumber,
            action = "CREATE_MATERIAL_REQUEST",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            newSummary = "${clean.materialName} (${clean.standardEnum.code}, FDT=${clean.relatedToFdt})"
        )
        wb.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            wb.commit(),
            OperationType.CREATE,
            "projects/${project.id}/material_testing_requests/$mtrId"
        )
        Result.success(mtrId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "projects/${project.id}/material_testing_requests")
        Result.failure(e)
    }

    override suspend fun updateMaterialTestingRequest(
        project: FdtProject,
        request: MaterialTestingRequest,
        actorName: String
    ): Result<Unit> = try {
        val uid = requireUid()
        require(request.id.isNotBlank()) { "Material testing request ID is required." }
        fun optStrUpdate(v: String?, maxLen: Int): Any =
            v?.trim()?.takeIf { it.isNotBlank() }?.take(maxLen) ?: FieldValue.delete()
        fun optNumUpdate(v: Double?, minVal: Double, maxVal: Double): Any =
            v?.takeIf { !it.isNaN() && !it.isInfinite() && it in minVal..maxVal } ?: FieldValue.delete()

        val updates = mapOf<String, Any>(
            "requestNumber" to request.requestNumber.trim().take(100),
            "requestDate" to request.requestDate.trim().take(40).ifBlank { "1970-01-01" },
            "materialName" to request.materialName.trim().take(140),
            "materialSource" to optStrUpdate(request.materialSource, 160),
            "layerOrStructure" to optStrUpdate(request.layerOrStructure, 140),
            "requestScope" to request.scopeEnum.name,
            "relatedToFdt" to request.relatedToFdt,
            "testMethodStandard" to request.standardEnum.code,
            "requiredTests" to request.requiredTests.map { it.trim().take(80) }.filter { it.isNotBlank() }.take(20),
            "projectRequirementNotes" to optStrUpdate(request.projectRequirementNotes, 600),
            "laboratoryName" to optStrUpdate(request.laboratoryName, 140),
            "labReportNumber" to optStrUpdate(request.labReportNumber, 100),
            "mddValue" to optNumUpdate(request.mddValue, 0.0, 10.0),
            "omcValue" to optNumUpdate(request.omcValue, 0.0, 100.0),
            "cbrValue" to optNumUpdate(request.cbrValue, 0.0, 500.0),
            "status" to request.statusEnum.name,
            "softCopyReceived" to request.softCopyReceived,
            "originalReceived" to request.originalReceived,
            "linkedFdtRef" to optStrUpdate(request.linkedFdtRef, 100),
            "remarks" to optStrUpdate(request.remarks, 800),
            "archived" to request.archived,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val projRef = db.collection("projects").document(project.id)
        val wb = db.batch()
        wb.update(projRef.collection("material_testing_requests").document(request.id), updates)
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "MATERIAL_REQUEST",
            entityId = request.id,
            entityRef = request.requestNumber,
            action = "UPDATE_MATERIAL_REQUEST",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            newSummary = "${request.materialName}: ${request.statusEnum.label}, Lab=${request.labReportNumber ?: "-"}, MDD=${request.mddValue ?: "-"}"
        )
        wb.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            wb.commit(),
            OperationType.UPDATE,
            "projects/${project.id}/material_testing_requests/${request.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/material_testing_requests/${request.id}")
        Result.failure(e)
    }

    override suspend fun archiveMaterialTestingRequest(
        project: FdtProject,
        request: MaterialTestingRequest,
        actorName: String
    ): Result<Unit> = try {
        val uid = requireUid()
        require(request.id.isNotBlank()) { "Material testing request ID is required." }
        val projRef = db.collection("projects").document(project.id)
        val wb = db.batch()
        wb.update(
            projRef.collection("material_testing_requests").document(request.id),
            mapOf(
                "archived" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val audit = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = "MATERIAL_REQUEST",
            entityId = request.id,
            entityRef = request.requestNumber,
            action = "ARCHIVE_MATERIAL_REQUEST",
            actorUid = uid,
            actorName = actorName,
            actorRole = project.roleFor(uid).name,
            newSummary = "Archived material testing request ${request.requestNumber} (${request.materialName})"
        )
        wb.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(
            wb.commit(),
            OperationType.UPDATE,
            "projects/${project.id}/material_testing_requests/${request.id}"
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "projects/${project.id}/material_testing_requests/${request.id}")
        Result.failure(e)
    }

    /**
     * Explicit user-triggered demo project loader modeled after the uploaded reference PDF
     * ("Al Fujairah Road Package - Contract CMW-2016-NO15") for immediate QA/QC evaluation.
     */
    override suspend fun seedReferenceDemoProject(actorName: String): Result<String> = try {
        val uid = requireUid()
        val projId = newDocId("proj")
        val demoProj = FdtProject(
            id = "",
            ownerUid = uid,
            memberUids = listOf(uid),
            memberRoles = mapOf(uid to ProjectRole.Administrator.name),
            projectName = "Rehabilitation & Upgrading of Road Network (Demo)",
            contractNumber = "CMW-2016-NO15",
            employer = "Ministry of Infrastructure Development",
            consultant = "Parsons / Khatib & Alami",
            contractor = "GTL Civil Contracting LLC",
            location = "Al Fujairah Corridor",
            startDate = "2018-03-01",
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
            )
        )
        val projRef = db.collection("projects").document(projId)
        val wb = db.batch()
        wb.set(projRef, demoProj.toCreateMap())

        val demoRecords = listOf(
            FdtRecord(
                projectId = projId,
                ownerUid = uid,
                memberUids = listOf(uid),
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
                remarks = "Approved by QA/QC",
                spots = listOf(
                    FdtTestSpot("s1", "12+120", "L", 2.16, 7.2, 2.09, 96.8, FdtResult.PASS.name, wetDensity = 2.24, moistureContentPct = 7.1, sandWeightGrams = 3420.0, zone = "Zone-06(3B)", sheetNo = "Sheet-09", trenchNo = "Ch 12+100-300", testNo = 1),
                    FdtTestSpot("s2", "12+200", "C", 2.16, 7.2, 2.07, 95.8, FdtResult.PASS.name, wetDensity = 2.22, moistureContentPct = 7.3, sandWeightGrams = 3380.0, zone = "Zone-06(3B)", sheetNo = "Sheet-09", trenchNo = "Ch 12+100-300", testNo = 2),
                    FdtTestSpot("s3", "12+280", "R", 2.16, 7.2, 2.10, 97.2, FdtResult.PASS.name, wetDensity = 2.25, moistureContentPct = 7.0, sandWeightGrams = 3465.0, zone = "Zone-06(3B)", sheetNo = "Sheet-09", trenchNo = "Ch 12+100-300", testNo = 3)
                ),
                createdBy = uid,
                createdByName = actorName
            ),
            FdtRecord(
                projectId = projId,
                ownerUid = uid,
                memberUids = listOf(uid),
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
                correctiveAction = "Moisture below OMC; scarify top 300mm, water, and re-compact with 12T roller.",
                remarks = "Failed at Ch 04+500 RHS (94.6% < 98.0%)",
                spots = listOf(
                    FdtTestSpot("s4", "04+430", "L", 2.21, 6.8, 2.18, 98.6, FdtResult.PASS.name, wetDensity = 2.33, moistureContentPct = 6.9, sandWeightGrams = 3510.0, zone = "Zone-02(3B)", sheetNo = "Sheet-05", trenchNo = "TT-3B-042", testNo = 1),
                    FdtTestSpot("s5", "04+500", "R", 2.21, 6.8, 2.09, 94.6, FdtResult.FAIL.name, remarks = "Low density", wetDensity = 2.19, moistureContentPct = 4.8, sandWeightGrams = 3290.0, zone = "Zone-02(3B)", sheetNo = "Sheet-05", trenchNo = "TT-3B-042", testNo = 2)
                ),
                createdBy = uid,
                createdByName = actorName
            ),
            FdtRecord(
                projectId = projId,
                ownerUid = uid,
                memberUids = listOf(uid),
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
                parentFdtRef = "GTL-EW-FDT-1540",
                remarks = "RETEST - GTL-EW-FDT-1540 | Passed after re-compaction",
                spots = listOf(
                    FdtTestSpot("s6", "04+480", "C", 2.21, 6.8, 2.18, 98.6, FdtResult.PASS.name, wetDensity = 2.33, moistureContentPct = 6.7, sandWeightGrams = 3525.0, zone = "Zone-02(3B)", sheetNo = "Sheet-05", trenchNo = "TT-3B-042", testNo = 1),
                    FdtTestSpot("s7", "04+510", "R", 2.21, 6.8, 2.19, 99.1, FdtResult.PASS.name, wetDensity = 2.34, moistureContentPct = 6.9, sandWeightGrams = 3540.0, zone = "Zone-02(3B)", sheetNo = "Sheet-05", trenchNo = "TT-3B-042", testNo = 2)
                ),
                createdBy = uid,
                createdByName = actorName
            ),
            FdtRecord(
                projectId = projId,
                ownerUid = uid,
                memberUids = listOf(uid),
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
                spots = listOf(
                    FdtTestSpot("s8", "14+030", "LHS", 2.14, 7.8, 2.06, 96.3, FdtResult.PASS.name, wetDensity = 2.22, moistureContentPct = 7.7, sandWeightGrams = 3350.0, zone = "Zone-01(3B1)", sheetNo = "Sheet-02", trenchNo = "TT-3B1-175A", testNo = 1),
                    FdtTestSpot("s9", "14+050", "RHS", 2.14, 7.8, 2.05, 95.8, FdtResult.PASS.name, wetDensity = 2.21, moistureContentPct = 7.9, sandWeightGrams = 3330.0, zone = "Zone-01(3B1)", sheetNo = "Sheet-02", trenchNo = "TT-3B1-175A", testNo = 2)
                ),
                createdBy = uid,
                createdByName = actorName
            ),
            FdtRecord(
                projectId = projId,
                ownerUid = uid,
                memberUids = listOf(uid),
                serialNumber = 5L,
                testingDate = "2026-11-16",
                wirNumber = "GTL-WIR-EW-0301",
                senderRefNumber = "GTL-EW-FDT-1543",
                packageName = "Pkg-3",
                roadStructure = "Ramp A",
                chainageFrom = "01+100",
                chainageTo = "01+250",
                locationDisplay = "Ch 01+100 to 01+250",
                side = "LHS",
                requiredTests = 3L,
                totalTestsDone = 1L,
                layerRefNo = "FRM-02",
                layerReference = "Formation",
                layerThicknessMm = 250.0,
                mdd = 2.19,
                omc = 7.0,
                acceptanceThreshold = 95.0,
                hasConfiguredCriteria = true,
                overallResult = FdtResult.PENDING.name,
                testCategory = FdtTestCategory.REGULAR.name,
                status = FdtStatus.DRAFT.name,
                remarks = "Awaiting remaining 2 test spots",
                spots = listOf(
                    FdtTestSpot("s10", "01+120", "L", 2.19, 7.0, 2.11, 96.3, FdtResult.PASS.name, wetDensity = 2.26, moistureContentPct = 7.1, sandWeightGrams = 3400.0, zone = "Zone-03(3B)", sheetNo = "Sheet-07", trenchNo = "Ch 01+100-250", testNo = 1)
                ),
                createdBy = uid,
                createdByName = actorName
            ),
            FdtRecord(
                projectId = projId,
                ownerUid = uid,
                memberUids = listOf(uid),
                serialNumber = 6L,
                testingDate = "2026-11-17",
                wirNumber = "GTL-WIR-EW-0312",
                senderRefNumber = "GTL-EW-FDT-1544",
                packageName = "Pkg-1",
                roadStructure = "Main Carriageway",
                chainageFrom = "12+400",
                chainageTo = "12+550",
                locationDisplay = "Ch 12+400 to 12+550",
                side = "RHS",
                requiredTests = 2L,
                totalTestsDone = 2L,
                layerRefNo = "EMB-L15",
                layerReference = "Embankment",
                layerThicknessMm = 250.0,
                mdd = 2.16,
                omc = 7.2,
                acceptanceThreshold = 95.0,
                hasConfiguredCriteria = true,
                overallResult = FdtResult.FAIL.name,
                testCategory = FdtTestCategory.REGULAR.name,
                status = FdtStatus.SUBMITTED.name,
                correctiveAction = "Re-rolling pending contractor confirmation",
                remarks = "Unacceptable density at Ch 12+510 RHS",
                spots = listOf(
                    FdtTestSpot("s11", "12+440", "L", 2.16, 7.2, 2.08, 96.3, FdtResult.PASS.name, wetDensity = 2.23, moistureContentPct = 7.2, sandWeightGrams = 3410.0, zone = "Zone-06(3B)", sheetNo = "Sheet-10", trenchNo = "Ch 12+400-550", testNo = 1),
                    FdtTestSpot("s12", "12+510", "R", 2.16, 7.2, 2.01, 93.1, FdtResult.FAIL.name, remarks = "Needs re-rolling", wetDensity = 2.16, moistureContentPct = 7.5, sandWeightGrams = 3240.0, zone = "Zone-06(3B)", sheetNo = "Sheet-10", trenchNo = "Ch 12+400-550", testNo = 2)
                ),
                createdBy = uid,
                createdByName = actorName
            )
        )

        demoRecords.forEach { rec ->
            wb.set(projRef.collection("fdt_records").document(newDocId("fdt")), rec.toCreateMap())
        }

        val demoMaterialRequests = listOf(
            MaterialTestingRequest(
                projectId = projId,
                ownerUid = uid,
                memberUids = listOf(uid),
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
                createdBy = uid,
                createdByName = actorName
            ),
            MaterialTestingRequest(
                projectId = projId,
                ownerUid = uid,
                memberUids = listOf(uid),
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
                createdBy = uid,
                createdByName = actorName
            ),
            MaterialTestingRequest(
                projectId = projId,
                ownerUid = uid,
                memberUids = listOf(uid),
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
                createdBy = uid,
                createdByName = actorName
            )
        )
        demoMaterialRequests.forEach { mtr ->
            wb.set(projRef.collection("material_testing_requests").document(newDocId("mtr")), mtr.toCreateMap())
        }

        val audit = AuditLogEntry(
            projectId = projId,
            ownerUid = uid,
            memberUids = listOf(uid),
            entityType = "PROJECT",
            entityId = projId,
            entityRef = demoProj.contractNumber,
            action = "SEED_DEMO_PROJECT",
            actorUid = uid,
            actorName = actorName,
            actorRole = ProjectRole.Administrator.name,
            newSummary = "Seeded reference demo project with 6 FDT entries (PASS, FAIL, RETEST, DEEP TEST, DRAFT)"
        )
        wb.set(projRef.collection("audit_logs").document(newDocId("log")), audit.toCreateMap())
        awaitWriteWithOfflineSupport(wb.commit(), OperationType.WRITE, "projects/$projId")
        Result.success(projId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "projects")
        Result.failure(e)
    }

    override suspend fun resetApplicationData(uid: String): Result<Unit> = try {
        val currentUid = requireUid()
        check(currentUid == uid) { "Authenticated user mismatch." }
        val projectsSnap = runCatching {
            withTimeoutOrNull(4000L) {
                db.collection("projects").whereArrayContains("memberUids", uid).get().await()
            }
        }.getOrNull() ?: db.collection("projects").whereArrayContains("memberUids", uid).get(Source.CACHE).await()

        for (doc in projectsSnap.documents) {
            val ownerUid = doc.getString("ownerUid")
            if (ownerUid == uid) {
                deleteProjectAndSubcollections(doc.id)
            }
        }

        appContext?.let { ctx ->
            val guestFile = File(ctx.filesDir, "guest_fdt_workspace.json")
            if (guestFile.exists()) guestFile.delete()
            val exportsDir = File(ctx.cacheDir, "exports")
            if (exportsDir.exists()) exportsDir.deleteRecursively()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "projects")
        Result.failure(e)
    }

    private suspend fun deleteProjectAndSubcollections(projectId: String) {
        val projRef = db.collection("projects").document(projectId)
        val subcollections = listOf("fdt_records", "wir_entries", "import_batches", "audit_logs", "material_testing_requests")
        for (col in subcollections) {
            val snap = runCatching {
                withTimeoutOrNull(4000L) { projRef.collection(col).get().await() }
            }.getOrNull() ?: projRef.collection(col).get(Source.CACHE).await()
            snap.documents.chunked(350).forEach { chunk ->
                val wb = db.batch()
                chunk.forEach { d -> wb.delete(d.reference) }
                awaitWriteWithOfflineSupport(
                    wb.commit(),
                    OperationType.DELETE,
                    "projects/$projectId/$col"
                )
            }
        }
        awaitWriteWithOfflineSupport(
            projRef.delete(),
            OperationType.DELETE,
            "projects/$projectId"
        )
    }

    override suspend fun syncPendingWrites(): Result<Unit> = try {
        requireUid()
        withTimeoutOrNull(8000L) {
            db.waitForPendingWrites().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "waitForPendingWrites")
        Result.failure(e)
    }

    private suspend fun logAuditInternal(
        project: FdtProject,
        entityType: String,
        entityId: String,
        entityRef: String?,
        action: String,
        actorUid: String,
        actorName: String,
        previousSummary: String?,
        newSummary: String?,
        notes: String?
    ) {
        val log = AuditLogEntry(
            projectId = project.id,
            ownerUid = project.ownerUid,
            memberUids = project.memberUids,
            entityType = entityType,
            entityId = entityId,
            entityRef = entityRef,
            action = action,
            actorUid = actorUid,
            actorName = actorName,
            actorRole = project.roleFor(actorUid).name,
            previousSummary = previousSummary,
            newSummary = newSummary,
            notes = notes
        )
        awaitWriteWithOfflineSupport(
            db.collection("projects").document(project.id)
                .collection("audit_logs").document(newDocId("log"))
                .set(log.toCreateMap()),
            OperationType.CREATE,
            "projects/${project.id}/audit_logs"
        )
    }
}
