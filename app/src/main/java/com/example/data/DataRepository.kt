package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.domain.FdtCalculations
import com.example.firebase.FirestoreProvider
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ConsultantApprovalStatus
import com.example.model.DataSyncStatus
import com.example.model.DensityTestMethod
import com.example.model.DocumentControlStatus
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtStatus
import com.example.model.FdtTestCategory
import com.example.model.FdtTestSpot
import com.example.model.FieldDensityTest
import com.example.model.LabReportStatus
import com.example.model.OriginalHardCopyStatus
import com.example.model.OriginalVerificationStatus
import com.example.model.toFdtRecord
import com.example.model.toFieldDensityTest
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Project-scoped Firestore repository responsible for storing, retrieving, synchronizing,
 * and backing up Field Density Test (FDT) data across Sand Cone (ASTM D1556) and
 * Nuclear Gauge (ASTM D6938) workflows.
 *
 * Cloud documents live under `/projects/{projectId}/fdt_records/{fdtId}` on the
 * provisioned database (`R.string.firestore_database_id`), with automatic offline
 * disk cache persistence and cloud backup snapshot export/restore.
 */
class DataRepository(
    private val fdtRepository: FdtRepository,
    private val db: FirebaseFirestore? = null,
    private val auth: FirebaseAuth? = null,
    private val networkMonitor: NetworkMonitor? = null
) {
    constructor(
        context: Context,
        auth: FirebaseAuth,
        networkMonitor: NetworkMonitor? = null
    ) : this(
        fdtRepository = FirestoreFdtRepository(
            db = FirestoreProvider.getInstance(context),
            auth = auth,
            networkMonitor = networkMonitor,
            appContext = context.applicationContext
        ),
        db = FirestoreProvider.getInstance(context),
        auth = auth,
        networkMonitor = networkMonitor
    )

    val isCloudBacked: Boolean
        get() = fdtRepository.isCloudBacked

    private val _syncStatus = MutableStateFlow(
        DataSyncStatus(isCloudBacked = fdtRepository.isCloudBacked)
    )
    val syncStatus: StateFlow<DataSyncStatus> = _syncStatus.asStateFlow()

    private fun requireAuthenticatedUid(): String {
        val uid = auth?.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    /**
     * Real-time stream of project-based [FieldDensityTest] entries ordered newest first.
     * Uses Firestore `snapshots(MetadataChanges.INCLUDE)` when backed by Firestore so
     * pending local offline writes are surfaced immediately with `pendingSync = true`.
     */
    fun observeProjectTests(
        projectId: String,
        uid: String,
        projectName: String? = null
    ): Flow<List<FieldDensityTest>> {
        if (projectId.isBlank() || uid.isBlank()) return flowOf(emptyList())

        val firestore = db
        if (firestore != null && isCloudBacked) {
            val activeUid = auth?.currentUser?.uid
            if (activeUid.isNullOrBlank() || activeUid != uid) {
                return flowOf(emptyList())
            }
            val path = "projects/$projectId/fdt_records"
            return flow {
                emitAll(
                    firestore.collection("projects").document(projectId)
                        .collection("fdt_records")
                        .whereArrayContains("memberUids", uid)
                        .snapshots(MetadataChanges.INCLUDE)
                        .map { snap ->
                            val records = snap.documents.mapNotNull { doc ->
                                doc.toObject(FdtRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    ?.copy(pendingSync = doc.metadata.hasPendingWrites())
                            }
                                .filter { !it.archived }
                                .sortedWith(
                                    compareByDescending<FdtRecord> { it.testingDate }
                                        .thenByDescending { it.serialNumber }
                                )
                            val pending = records.count { it.pendingSync }
                            _syncStatus.update {
                                it.copy(
                                    isCloudBacked = true,
                                    pendingUploads = pending,
                                    syncedRecords = (records.size - pending).coerceAtLeast(0),
                                    lastSyncedAtDisplay = if (pending == 0 && records.isNotEmpty()) {
                                        nowDisplay()
                                    } else {
                                        it.lastSyncedAtDisplay
                                    }
                                )
                            }
                            records.map { it.toFieldDensityTest(projectName) }
                        }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val exceptionToLog = firestoreError ?: (error as? Exception)
                            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                                handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                            }
                            throw error
                        }
                )
            }
        }

        return fdtRepository.observeFdtRecords(projectId, uid).map { records ->
            val active = records.filter { !it.archived }
                .sortedWith(
                    compareByDescending<FdtRecord> { it.testingDate }
                        .thenByDescending { it.serialNumber }
                )
            val pending = active.count { it.pendingSync }
            _syncStatus.update {
                it.copy(
                    isCloudBacked = isCloudBacked,
                    pendingUploads = pending,
                    syncedRecords = (active.size - pending).coerceAtLeast(0)
                )
            }
            active.map { it.toFieldDensityTest(projectName) }
        }
    }

    /**
     * One-shot retrieval of all active [FieldDensityTest] entries for [projectId],
     * checking Firestore server first and falling back to offline disk cache if offline.
     */
    suspend fun retrieveProjectTests(
        projectId: String,
        uid: String,
        projectName: String? = null
    ): Result<List<FieldDensityTest>> {
        if (projectId.isBlank() || uid.isBlank()) {
            return Result.failure(IllegalArgumentException("Project ID and user ID are required."))
        }
        val firestore = db
        if (firestore != null && isCloudBacked) {
            val path = "projects/$projectId/fdt_records"
            return try {
                val activeUid = requireAuthenticatedUid()
                check(activeUid == uid) { "Authenticated user mismatch." }
                val query = firestore.collection("projects").document(projectId)
                    .collection("fdt_records")
                    .whereArrayContains("memberUids", uid)
                val snap = runCatching {
                    withTimeoutOrNull(3000L) { query.get().await() }
                }.getOrNull() ?: query.get(Source.CACHE).await()

                val records = snap.documents.mapNotNull { doc ->
                    doc.toObject(FdtRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(pendingSync = doc.metadata.hasPendingWrites())
                }
                    .filter { !it.archived }
                    .sortedWith(
                        compareByDescending<FdtRecord> { it.testingDate }
                            .thenByDescending { it.serialNumber }
                    )
                Result.success(records.map { it.toFieldDensityTest(projectName) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, path)
                Result.failure(e)
            }
        }

        return try {
            val records = fdtRepository.observeFdtRecords(projectId, uid).first()
                .filter { !it.archived }
                .sortedWith(
                    compareByDescending<FdtRecord> { it.testingDate }
                        .thenByDescending { it.serialNumber }
                )
            Result.success(records.map { it.toFieldDensityTest(projectName) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getTestById(
        projectId: String,
        testId: String,
        projectName: String? = null
    ): Result<FieldDensityTest?> {
        if (projectId.isBlank() || testId.isBlank()) {
            return Result.failure(IllegalArgumentException("Project ID and Test ID are required."))
        }
        return fdtRepository.getFdtReportById(projectId, testId).map { record ->
            record?.takeIf { !it.archived }?.toFieldDensityTest(projectName)
        }
    }

    /**
     * Validates and stores a Sand Cone (ASTM D1556) or Nuclear Gauge (ASTM D6938) density test
     * into the project's Firestore `fdt_records` collection (with automatic local offline cache).
     */
    suspend fun storeDensityTest(
        project: FdtProject,
        test: FieldDensityTest,
        existingRecords: List<FdtRecord> = emptyList(),
        actorUid: String = project.ownerUid.ifBlank { auth?.currentUser?.uid.orEmpty() },
        actorName: String = "Field Engineer",
        layerReference: String = "Embankment"
    ): Result<String> {
        val validated = validateDensityEntry(test).getOrElse { return Result.failure(it) }
        val cleanRef = extractSenderRef(validated.projectReference)
        val effLayer = validated.soilType?.takeIf { it.isNotBlank() } ?: layerReference
        val threshold = FdtCalculations.resolveAcceptanceThreshold(project, effLayer)
        val effMdd = FdtCalculations.validPositiveDoubleOrNull(validated.maxDryDensity)
        val computedComp = FdtCalculations.validPositiveDoubleOrNull(validated.compactionPct)
            ?: FdtCalculations.calculateCompactionPercentage(validated.dryDensity, effMdd)
        val resolvedResult = when {
            validated.result != FdtResult.PENDING.name -> validated.resultEnum
            validated.compliant == true -> FdtResult.PASS
            validated.compliant == false -> FdtResult.FAIL
            computedComp != null && threshold != null ->
                if (computedComp >= threshold) FdtResult.PASS else FdtResult.FAIL
            else -> FdtResult.PENDING
        }

        val enrichedTest = validated.copy(
            compactionPct = computedComp,
            result = resolvedResult.name,
            compliant = when (resolvedResult) {
                FdtResult.PASS -> true
                FdtResult.FAIL -> false
                else -> null
            }
        )

        val record = enrichedTest.toFdtRecord(
            project = project,
            senderRefNumber = cleanRef,
            actorUid = actorUid,
            actorName = actorName,
            layerReference = effLayer
        )

        val saveRes = fdtRepository.saveFdtRecord(
            project = project,
            record = record,
            existingRecords = existingRecords,
            actorName = actorName,
            bumpSequenceTo = null
        )

        saveRes.onSuccess {
            val online = networkMonitor?.isOnline?.firstOrNull() ?: true
            _syncStatus.update { prev ->
                prev.copy(
                    isCloudBacked = isCloudBacked,
                    isOnline = online,
                    pendingUploads = if (isCloudBacked && !online) prev.pendingUploads + 1 else prev.pendingUploads,
                    lastSyncedAtDisplay = if (isCloudBacked && online) nowDisplay() else prev.lastSyncedAtDisplay,
                    lastError = null
                )
            }
        }.onFailure { err ->
            _syncStatus.update { it.copy(lastError = err.localizedMessage) }
        }
        return saveRes
    }

    /**
     * Flushes any pending Firestore local offline writes to the cloud backend and updates sync state.
     */
    suspend fun syncProjectToCloud(): Result<DataSyncStatus> {
        val online = networkMonitor?.isOnline?.firstOrNull() ?: true
        if (!isCloudBacked) {
            val localStatus = _syncStatus.value.copy(
                isCloudBacked = false,
                isOnline = online,
                isSyncing = false,
                lastSyncedAtDisplay = nowDisplay(),
                lastError = null
            )
            _syncStatus.value = localStatus
            return Result.success(localStatus)
        }
        if (!online) {
            val offlineStatus = _syncStatus.value.copy(
                isCloudBacked = true,
                isOnline = false,
                isSyncing = false,
                lastError = "Device offline — pending writes remain queued in Firestore cache."
            )
            _syncStatus.value = offlineStatus
            return Result.success(offlineStatus)
        }

        _syncStatus.update { it.copy(isSyncing = true, lastError = null) }
        return try {
            val firestore = db
            if (firestore != null) {
                requireAuthenticatedUid()
                withTimeoutOrNull(8000L) {
                    firestore.waitForPendingWrites().await()
                }
            } else {
                fdtRepository.syncPendingWrites().getOrThrow()
            }
            val synced = _syncStatus.value.copy(
                isCloudBacked = true,
                isOnline = true,
                pendingUploads = 0,
                isSyncing = false,
                lastSyncedAtDisplay = nowDisplay(),
                lastError = null
            )
            _syncStatus.value = synced
            Result.success(synced)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "waitForPendingWrites")
            val errStatus = _syncStatus.value.copy(
                isSyncing = false,
                lastError = e.localizedMessage ?: "Cloud sync failed."
            )
            _syncStatus.value = errStatus
            Result.failure(e)
        }
    }

    /**
     * Creates a portable JSON cloud backup snapshot for [project] and all its active FDT records.
     */
    fun buildCloudBackupPayloadJson(
        project: FdtProject,
        records: List<FdtRecord>,
        exportedByUid: String
    ): String {
        val activeRecords = records.filter { !it.archived }
        val root = JSONObject().apply {
            put("backupVersion", BACKUP_SCHEMA_VERSION)
            put("exportedAt", nowDisplay())
            put("exportedByUid", exportedByUid)
            put("cloudBacked", isCloudBacked)
            put(
                "project",
                JSONObject().apply {
                    put("id", project.id)
                    put("projectName", project.projectName)
                    put("contractNumber", project.contractNumber)
                    put("refPrefix", project.refPrefix)
                    put("defaultAcceptanceCriteria", project.defaultAcceptanceCriteria ?: JSONObject.NULL)
                }
            )
            put(
                "records",
                JSONArray().apply {
                    activeRecords.forEach { rec ->
                        put(recordToBackupJson(rec))
                    }
                }
            )
        }
        return root.toString(2)
    }

    /**
     * Exports a project-based cloud backup JSON file from the current Firestore-synced dataset.
     */
    suspend fun exportProjectCloudBackup(
        context: Context,
        project: FdtProject,
        uid: String
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val records = fdtRepository.observeFdtRecords(project.id, uid).first()
                .filter { !it.archived }
            val json = buildCloudBackupPayloadJson(project, records, uid)
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeContract = project.contractNumber
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .ifBlank { "project" }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outFile = File(exportsDir, "FDT_Cloud_Backup_${safeContract}_$stamp.json")
            outFile.writeText(json)
            Result.success(outFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloud backup export failed", e)
            Result.failure(e)
        }
    }

    /**
     * Restores records from a cloud backup JSON string into [targetProject] in Firestore,
     * skipping any duplicate references already present in [existingRecords].
     */
    suspend fun restoreProjectBackupJson(
        targetProject: FdtProject,
        backupJson: String,
        existingRecords: List<FdtRecord>,
        actorUid: String,
        actorName: String
    ): Result<Int> {
        return try {
            val parsedRecords = parseBackupRecords(backupJson, targetProject, actorUid, actorName)
            if (parsedRecords.isEmpty()) {
                return Result.failure(IllegalArgumentException("Backup file contains no valid FDT test records."))
            }
            val knownRefs = existingRecords
                .filter { !it.archived }
                .map { it.senderRefNumber.trim().lowercase() }
                .toMutableSet()
            var restored = 0
            val mutableExisting = existingRecords.toMutableList()
            for (rec in parsedRecords) {
                val key = rec.senderRefNumber.trim().lowercase()
                if (key.isBlank() || knownRefs.contains(key)) continue
                val saveRes = fdtRepository.saveFdtRecord(
                    project = targetProject,
                    record = rec.copy(
                        id = "",
                        projectId = targetProject.id,
                        ownerUid = targetProject.ownerUid.ifBlank { actorUid },
                        memberUids = (targetProject.memberUids + actorUid).distinct(),
                        serialNumber = 0L,
                        createdBy = actorUid,
                        createdByName = actorName
                    ),
                    existingRecords = mutableExisting,
                    actorName = actorName,
                    bumpSequenceTo = null
                )
                if (saveRes.isSuccess) {
                    val createdId = saveRes.getOrNull().orEmpty()
                    knownRefs.add(key)
                    mutableExisting.add(rec.copy(id = createdId))
                    restored++
                }
            }
            if (isCloudBacked) {
                syncProjectToCloud()
            }
            Result.success(restored)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloud backup restore failed", e)
            Result.failure(e)
        }
    }

    suspend fun restoreProjectBackupFromUri(
        context: Context,
        uri: Uri,
        targetProject: FdtProject,
        existingRecords: List<FdtRecord>,
        actorUid: String,
        actorName: String
    ): Result<Int> {
        val raw = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        } ?: return Result.failure(IllegalStateException("Unable to read selected backup file."))
        return restoreProjectBackupJson(
            targetProject = targetProject,
            backupJson = raw,
            existingRecords = existingRecords,
            actorUid = actorUid,
            actorName = actorName
        )
    }

    fun validateDensityEntry(test: FieldDensityTest): Result<FieldDensityTest> {
        val cleanStation = test.station.trim()
        val cleanOffset = test.offset.trim()
        val cleanDepth = test.depth.trim()
        val cleanProjRef = test.projectReference.trim()
        if (cleanStation.length < 2 && test.location.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Station (Chainage) is required (min 2 characters)."))
        }
        if (cleanDepth.isBlank()) {
            return Result.failure(IllegalArgumentException("Test Depth is required (e.g. 250 mm)."))
        }
        if (cleanProjRef.isBlank()) {
            return Result.failure(IllegalArgumentException("Project / Test Reference is required."))
        }
        FdtCalculations.validateMoistureContent(test.moistureContent, required = true)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        FdtCalculations.validateDryDensity(test.dryDensity, required = true, wetDensity = test.wetDensity)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        FdtCalculations.validateWetDensity(test.wetDensity, required = false)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        FdtCalculations.validateMdd(test.maxDryDensity)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        FdtCalculations.validateOmc(test.omc)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        if (test.testMethodEnum == DensityTestMethod.SAND_CONE && test.sandWeightGrams != null) {
            FdtCalculations.validateSandWeight(test.sandWeightGrams)?.let { err ->
                return Result.failure(IllegalArgumentException(err))
            }
        }
        val synthesizedLocation = test.location.trim().ifBlank {
            listOfNotNull(
                cleanStation.takeIf { it.isNotBlank() },
                cleanOffset.takeIf { it.isNotBlank() }?.let { "Offset $it" },
                cleanDepth.takeIf { it.isNotBlank() }?.let { "Depth $it" }
            ).joinToString(" • ")
        }
        return Result.success(
            test.copy(
                location = synthesizedLocation,
                station = cleanStation,
                offset = cleanOffset,
                depth = cleanDepth,
                projectReference = cleanProjRef,
                testMethod = test.testMethodEnum.label
            )
        )
    }

    private fun extractSenderRef(cleanProjRef: String): String =
        cleanProjRef.substringAfter("•", cleanProjRef).trim().ifBlank { cleanProjRef }

    private fun recordToBackupJson(rec: FdtRecord): JSONObject {
        val spotsArr = JSONArray().apply {
            rec.spots.forEach { s ->
                put(
                    JSONObject().apply {
                        put("spotChainage", s.spotChainage)
                        put("spotPosition", s.spotPosition)
                        putOpt("wetDensity", s.wetDensity)
                        putOpt("moistureContentPct", s.moistureContentPct)
                        putOpt("sandWeightGrams", s.sandWeightGrams)
                        putOpt("fieldDryDensity", s.fieldDryDensity)
                        putOpt("compactionPct", s.compactionPct)
                        put("result", s.result)
                        put("remarks", s.remarks)
                        putOpt("testNo", s.testNo)
                    }
                )
            }
        }
        return JSONObject().apply {
            put("senderRefNumber", rec.senderRefNumber)
            put("testingDate", rec.testingDate)
            putOpt("wirNumber", rec.wirNumber)
            putOpt("chainageFrom", rec.chainageFrom)
            putOpt("chainageTo", rec.chainageTo)
            putOpt("locationDisplay", rec.locationDisplay)
            putOpt("side", rec.side)
            putOpt("layerReference", rec.layerReference)
            putOpt("soilType", rec.soilType)
            putOpt("layerThicknessMm", rec.layerThicknessMm)
            putOpt("mdd", rec.mdd)
            putOpt("omc", rec.omc)
            putOpt("acceptanceThreshold", rec.acceptanceThreshold)
            put("overallResult", rec.overallResult)
            put("testCategory", rec.testCategory)
            put("status", rec.status)
            putOpt("testMethod", rec.testMethod)
            putOpt("laboratoryName", rec.laboratoryName)
            putOpt("labReportNumber", rec.labReportNumber)
            put("labReportStatus", rec.labReportStatus)
            put("docControlStatus", rec.docControlStatus)
            put("consultantApprovalStatus", rec.consultantApprovalStatus)
            putOpt("remarks", rec.remarks)
            put("spots", spotsArr)
        }
    }

    private fun parseBackupRecords(
        rawJson: String,
        targetProject: FdtProject,
        actorUid: String,
        actorName: String
    ): List<FdtRecord> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("records") ?: return emptyList()
        val list = mutableListOf<FdtRecord>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val ref = obj.optString("senderRefNumber").trim()
            if (ref.isBlank()) continue
            val spotsJson = obj.optJSONArray("spots") ?: JSONArray()
            val spots = mutableListOf<FdtTestSpot>()
            for (j in 0 until spotsJson.length()) {
                val sp = spotsJson.optJSONObject(j) ?: continue
                spots.add(
                    FdtTestSpot(
                        spotChainage = sp.optString("spotChainage"),
                        spotPosition = sp.optString("spotPosition").ifBlank { "CL" },
                        wetDensity = if (sp.has("wetDensity") && !sp.isNull("wetDensity")) sp.optDouble("wetDensity") else null,
                        moistureContentPct = if (sp.has("moistureContentPct") && !sp.isNull("moistureContentPct")) sp.optDouble("moistureContentPct") else null,
                        sandWeightGrams = if (sp.has("sandWeightGrams") && !sp.isNull("sandWeightGrams")) sp.optDouble("sandWeightGrams") else null,
                        fieldDryDensity = if (sp.has("fieldDryDensity") && !sp.isNull("fieldDryDensity")) sp.optDouble("fieldDryDensity") else null,
                        compactionPct = if (sp.has("compactionPct") && !sp.isNull("compactionPct")) sp.optDouble("compactionPct") else null,
                        result = FdtResult.fromRaw(sp.optString("result")).name,
                        remarks = sp.optString("remarks"),
                        testNo = if (sp.has("testNo") && !sp.isNull("testNo")) sp.optInt("testNo") else (j + 1)
                    )
                )
            }
            val mddVal = if (obj.has("mdd") && !obj.isNull("mdd")) obj.optDouble("mdd") else null
            val omcVal = if (obj.has("omc") && !obj.isNull("omc")) obj.optDouble("omc") else null
            val thickVal = if (obj.has("layerThicknessMm") && !obj.isNull("layerThicknessMm")) obj.optDouble("layerThicknessMm") else null
            val threshVal = if (obj.has("acceptanceThreshold") && !obj.isNull("acceptanceThreshold")) obj.optDouble("acceptanceThreshold") else null

            list.add(
                FdtRecord(
                    projectId = targetProject.id,
                    ownerUid = targetProject.ownerUid.ifBlank { actorUid },
                    memberUids = (targetProject.memberUids + actorUid).distinct(),
                    testingDate = obj.optString("testingDate").ifBlank { todayString() },
                    wirNumber = obj.optString("wirNumber").takeIf { it.isNotBlank() },
                    senderRefNumber = ref,
                    chainageFrom = obj.optString("chainageFrom").takeIf { it.isNotBlank() },
                    chainageTo = obj.optString("chainageTo").takeIf { it.isNotBlank() },
                    locationDisplay = obj.optString("locationDisplay").takeIf { it.isNotBlank() },
                    side = obj.optString("side").takeIf { it.isNotBlank() },
                    requiredTests = spots.size.coerceAtLeast(1).toLong(),
                    totalTestsDone = spots.size.toLong(),
                    layerReference = obj.optString("layerReference").takeIf { it.isNotBlank() },
                    soilType = obj.optString("soilType").takeIf { it.isNotBlank() },
                    layerThicknessMm = thickVal,
                    mdd = mddVal,
                    omc = omcVal,
                    acceptanceThreshold = threshVal,
                    hasConfiguredCriteria = threshVal != null,
                    overallResult = FdtResult.fromRaw(obj.optString("overallResult")).name,
                    testCategory = FdtTestCategory.fromRaw(obj.optString("testCategory")).name,
                    status = FdtStatus.fromRaw(obj.optString("status")).name,
                    testMethod = obj.optString("testMethod").takeIf { it.isNotBlank() } ?: DensityTestMethod.SAND_CONE.label,
                    laboratoryName = obj.optString("laboratoryName").takeIf { it.isNotBlank() },
                    labReportNumber = obj.optString("labReportNumber").takeIf { it.isNotBlank() },
                    labReportStatus = LabReportStatus.fromRaw(obj.optString("labReportStatus")).name,
                    docControlStatus = DocumentControlStatus.MISSING_SOFT_COPY.name,
                    originalHardCopyStatus = OriginalHardCopyStatus.PENDING.name,
                    originalVerificationStatus = OriginalVerificationStatus.NOT_APPLICABLE.name,
                    consultantApprovalStatus = ConsultantApprovalStatus.fromRaw(obj.optString("consultantApprovalStatus")).name,
                    remarks = obj.optString("remarks").takeIf { it.isNotBlank() },
                    spots = spots,
                    createdBy = actorUid,
                    createdByName = actorName
                )
            )
        }
        return list
    }

    private fun todayString(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun nowDisplay(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    companion object {
        private const val TAG = "DataRepository"
        const val BACKUP_SCHEMA_VERSION = 1
    }
}
