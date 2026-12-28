package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiAssistantRepository
import com.example.data.AiCorrectiveActionAdvice
import com.example.data.ColumnMapping
import com.example.data.DataRepository
import com.example.data.FdtRepository
import com.example.data.FieldDensityTestRepository
import com.example.data.GoogleDriveBackupManager
import com.example.data.ImportExportManager
import com.example.data.ImportPreviewItem
import com.example.data.NetworkMonitor
import com.example.data.ProctorPreset
import com.example.data.SandConeCalibration
import com.example.data.ScannedFdtRequestPage
import com.example.data.ScannedLabReport
import com.example.data.ScannedProjectSpecification
import com.example.data.TabularSheetData
import com.example.data.UserPreferences
import com.example.data.WebCompanionHtmlExporter
import com.example.ui.theme.AppThemeMode
import com.example.domain.DensityCalculator
import com.example.domain.FdtCalculations
import com.example.model.AppPopupNotification
import com.example.model.AttachmentKind
import com.example.model.AuditLogEntry
import com.example.model.ConsultantApprovalStatus
import com.example.model.DashboardMetrics
import com.example.model.DataSyncStatus
import com.example.model.DocumentControlStatus
import com.example.model.FdtAlertItem
import com.example.model.FdtFilters
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtStatus
import com.example.model.FdtTestCategory
import com.example.model.FdtTestSpot
import com.example.model.FdtTestingStandard
import com.example.model.FieldDensityTest
import com.example.model.FieldDensityTestSummary
import com.example.model.ImportBatch
import com.example.model.toFieldDensityTest
import com.example.model.LabReportStatus
import com.example.model.MaterialGroupScope
import com.example.model.MaterialTestingRequest
import com.example.model.MaterialTestingRequestStatus
import com.example.model.OriginalHardCopyStatus
import com.example.model.OriginalVerificationStatus
import com.example.model.ProjectChatMessage
import com.example.model.ProjectDocumentAttachment
import com.example.model.ProjectRole
import com.example.model.ReportType
import com.example.model.SitePhotoAttachment
import com.example.model.UserProfile
import com.example.model.WirEntry
import com.example.ui.components.FdtNotificationHelper
import com.example.ui.components.SitePhotoUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class FdtEntryFormState(
    val editingRecordId: String? = null,
    val projectName: String = "",
    val testingDate: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
    val wirNumber: String = "",
    val senderRefNumber: String = "",
    val isManualRefOverride: Boolean = false,
    val groupingType: String = "Package",
    val packageName: String = "",
    val roadStructure: String = "",
    val testLocation: String = "",
    val chainageFrom: String = "",
    val chainageTo: String = "",
    val side: String = "LHS",
    val zone: String = "",
    val sheetNo: String = "",
    val trenchNo: String = "",
    val layerRefNo: String = "",
    val layerReference: String = "",
    val soilType: String = "",
    val layerThicknessMm: String = "250",
    val mdd: String = "",
    val omc: String = "",
    val acceptanceThreshold: String = "95.0",
    val isAcceptanceThresholdCustom: Boolean = false,
    val requiredTests: String = "2",
    val testCategory: FdtTestCategory = FdtTestCategory.REGULAR,
    val parentFdtId: String? = null,
    val parentFdtRef: String? = null,
    val correctiveAction: String = "",
    val remarks: String = "",
    val spots: List<FdtTestSpot> = listOf(FdtTestSpot(spotPosition = "CL", testNo = 1)),
    val sitePhotos: List<SitePhotoAttachment> = emptyList(),
    val validationErrors: FdtCalculations.EntryValidationResult = FdtCalculations.EntryValidationResult(),
    val showValidationErrors: Boolean = false,
    val isSaving: Boolean = false,
    val scannedWirSourceUri: String? = null,
    val scannedConfidence: Double? = null,
    val uncertainFields: List<String> = emptyList(),
    val duplicateWirWarning: String? = null,
    val contractorRefNote: String? = null,
    val labReportNumber: String? = null,
    val labReportStatus: String = LabReportStatus.PENDING.name,
    val labReportDate: String? = null,
    val labFieldDensity: Double? = null,
    val labCompactionPct: Double? = null,
    val labReportNotes: String? = null,
    val fdtReportNumber: String = "",
    val laboratoryName: String = "",
    val testingStandard: FdtTestingStandard = FdtTestingStandard.ASTM,
    val testMethod: String = FdtTestingStandard.ASTM.defaultMethod,
    val materialSerialNumber: Long? = null,
    val materialSerialLabel: String = "",
    val qualityTestReportRef: String = ""
)

enum class ExportFormat(val ext: String, val label: String) {
    PDF("PDF", "Export PDF"),
    XLSX("XLSX", "Export Excel"),
    DOCX("DOCX", "Export Word"),
    CSV("CSV", "Export CSV")
}

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val isError: Boolean = false
)

data class ImportWizardState(
    val isLoading: Boolean = false,
    val sheetData: TabularSheetData? = null,
    val mapping: ColumnMapping = ColumnMapping(),
    val previewItems: List<ImportPreviewItem> = emptyList(),
    val skippedBlankRows: Int = 0,
    val aiNotes: String = "",
    val scannedWirEntries: List<WirEntry> = emptyList(),
    val sourceFileName: String = "",
    val sourceFileType: String = "",
    val error: String? = null
)

sealed interface SpecScanUiState {
    data object Idle : SpecScanUiState
    data class Loading(val fileName: String) : SpecScanUiState
    data class Preview(val spec: ScannedProjectSpecification) : SpecScanUiState
    data class Error(val message: String) : SpecScanUiState
}

sealed interface RequestScanUiState {
    data object Idle : RequestScanUiState
    data object Loading : RequestScanUiState
    data class Error(val message: String) : RequestScanUiState
}

sealed interface LabScanUiState {
    data object Idle : LabScanUiState
    data class Loading(val sourceLabel: String) : LabScanUiState
    data class Preview(
        val report: ScannedLabReport,
        val previewDataUri: String? = null,
        val matchedRecordId: String? = null,
        val sourceFileName: String? = null
    ) : LabScanUiState
    data class Error(val message: String) : LabScanUiState
}

sealed interface CorrectiveActionAiUiState {
    data object Idle : CorrectiveActionAiUiState
    data class Loading(val recordId: String) : CorrectiveActionAiUiState
    data class Success(val recordId: String, val advice: AiCorrectiveActionAdvice) : CorrectiveActionAiUiState
    data class Error(val recordId: String, val message: String) : CorrectiveActionAiUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class FdtViewModel(
    private val repository: FdtRepository,
    private val aiRepository: AiAssistantRepository,
    private val prefs: UserPreferences,
    networkMonitor: NetworkMonitor,
    val currentUserId: String,
    val userDisplayName: String,
    val userEmail: String,
    val userPhotoUrl: String?,
    val isGuestMode: Boolean = false,
    private val firestoreDb: FirebaseFirestore? = null,
    private val firebaseAuth: FirebaseAuth? = null,
    private val appContext: Context? = null
) : ViewModel() {

    val fieldDensityTestRepository = FieldDensityTestRepository(repository)
    val dataRepository = DataRepository(
        fdtRepository = repository,
        db = firestoreDb,
        auth = firebaseAuth,
        networkMonitor = networkMonitor
    )

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    private fun <T> Flow<T>.toDataUiState(label: String): Flow<DataUiState<T>> =
        map<T, DataUiState<T>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(DataUiState.Error(root.localizedMessage ?: "Failed to load $label"))
            }

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { e ->
            if (e is CancellationException) throw e
            Log.w(TAG, "Profile observe error", e)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val projectsState: StateFlow<DataUiState<List<FdtProject>>> = repository.observeProjects(currentUserId, userEmail)
        .toDataUiState("projects")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    private val _selectedProjectId = MutableStateFlow<String?>(null)

    val activeProject: StateFlow<FdtProject?> = combine(
        projectsState,
        prefs.selectedProjectId,
        _selectedProjectId
    ) { state, storedId, localId ->
        val list = (state as? DataUiState.Success)?.data ?: return@combine null
        val targetId = localId ?: storedId
        list.firstOrNull { it.id == targetId }
            ?: list.firstOrNull { it.active }
            ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val recordsState: StateFlow<DataUiState<List<FdtRecord>>> = activeProject
        .flatMapLatest { proj ->
            if (proj == null) flowOf(DataUiState.Success(emptyList()))
            else repository.observeFdtRecords(proj.id, currentUserId).toDataUiState("FDT records")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DataUiState.Loading)

    val auditLogs: StateFlow<List<AuditLogEntry>> = activeProject
        .flatMapLatest { proj ->
            if (proj == null) flowOf(emptyList())
            else repository.observeAuditLogs(proj.id, currentUserId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val importBatches: StateFlow<List<ImportBatch>> = activeProject
        .flatMapLatest { proj ->
            if (proj == null) flowOf(emptyList())
            else repository.observeImportBatches(proj.id, currentUserId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val wirEntries: StateFlow<List<WirEntry>> = activeProject
        .flatMapLatest { proj ->
            if (proj == null) flowOf(emptyList())
            else repository.observeWirEntries(proj.id, currentUserId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val materialTestingRequests: StateFlow<List<MaterialTestingRequest>> = activeProject
        .flatMapLatest { proj ->
            if (proj == null) flowOf(emptyList())
            else repository.observeMaterialTestingRequests(proj.id, currentUserId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val fdtMaterialQualityRegister: StateFlow<List<MaterialTestingRequest>> = materialTestingRequests
        .map { list -> list.filter { !it.archived && it.relatedToFdt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val chatMessages: StateFlow<List<ProjectChatMessage>> = activeProject
        .flatMapLatest { proj ->
            if (proj == null) flowOf(emptyList())
            else repository.observeChatMessages(proj.id, currentUserId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val popupNotificationsEnabled: StateFlow<Boolean> = prefs.popupNotificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    private val _activePopupNotification = MutableStateFlow<AppPopupNotification?>(null)
    val activePopupNotification: StateFlow<AppPopupNotification?> = _activePopupNotification.asStateFlow()

    private val _filters = MutableStateFlow(FdtFilters())
    val filters: StateFlow<FdtFilters> = _filters.asStateFlow()

    val filteredRecords: StateFlow<List<FdtRecord>> = combine(
        recordsState,
        _filters,
        activeProject
    ) { state, f, proj ->
        val list = (state as? DataUiState.Success)?.data ?: emptyList()
        FdtCalculations.applyFilters(
            records = list,
            filters = f,
            projectName = proj?.projectName,
            contractNumber = proj?.contractNumber
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val availableLocations: StateFlow<List<String>> = recordsState
        .map { state ->
            val list = (state as? DataUiState.Success)?.data ?: emptyList()
            FdtCalculations.extractDistinctLocations(list)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val availableEngineers: StateFlow<List<String>> = combine(
        recordsState,
        activeProject
    ) { state, proj ->
        val list = (state as? DataUiState.Success)?.data ?: emptyList()
        val fromRecords = list.mapNotNull { it.createdByName?.trim()?.takeIf(String::isNotBlank) }
        val fromMembers = proj?.memberEmails?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
        (fromRecords + fromMembers).distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val driveBackupFolderUri: StateFlow<String?> = prefs.driveBackupFolderUri
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val driveBackupFolderName: StateFlow<String?> = prefs.driveBackupFolderName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val themeMode: StateFlow<AppThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppThemeMode.SYSTEM)

    val appLockEnabled: StateFlow<Boolean> = prefs.appLockEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val proctorPresets: StateFlow<List<ProctorPreset>> = prefs.proctorPresets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sandConeCalibrations: StateFlow<List<SandConeCalibration>> = prefs.sandConeCalibrations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lastBackupEpochMs: StateFlow<Long?> = activeProject
        .flatMapLatest { proj ->
            if (proj == null) flowOf(null)
            else prefs.observeLastBackupEpochMs(proj.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val isBackupStale: StateFlow<Boolean> = combine(
        activeProject,
        recordsState,
        lastBackupEpochMs
    ) { proj, recState, lastMs ->
        if (proj == null) return@combine false
        val hasRecords = (recState as? DataUiState.Success)?.data?.isNotEmpty() == true
        if (!hasRecords && lastMs == null) return@combine false
        lastMs == null || (System.currentTimeMillis() - lastMs) > 86_400_000L
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val dashboardMetrics: StateFlow<DashboardMetrics> = filteredRecords
        .map { FdtCalculations.computeDashboardMetrics(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardMetrics())

    val automaticAlerts: StateFlow<List<FdtAlertItem>> = recordsState
        .map { state ->
            val list = (state as? DataUiState.Success)?.data ?: emptyList()
            FdtCalculations.computeAutomaticAlerts(list)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val fieldDensitySummary: StateFlow<FieldDensityTestSummary> = combine(
        filteredRecords,
        activeProject
    ) { records, project ->
        val tests = records.sortedWith(
            compareByDescending<FdtRecord> { it.testingDate }.thenByDescending { it.serialNumber }
        ).map { it.toFieldDensityTest(project?.projectName) }
        FieldDensityTestRepository.summarizeCompliance(tests, recentLimit = 15)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FieldDensityTestSummary())

    private val _entryForm = MutableStateFlow(FdtEntryFormState())
    val entryForm: StateFlow<FdtEntryFormState> = _entryForm.asStateFlow()

    private val _importState = MutableStateFlow(ImportWizardState())
    val importState: StateFlow<ImportWizardState> = _importState.asStateFlow()

    private val _specScanState = MutableStateFlow<SpecScanUiState>(SpecScanUiState.Idle)
    val specScanState: StateFlow<SpecScanUiState> = _specScanState.asStateFlow()

    val activeProjectSpecSummary: StateFlow<String?> = activeProject
        .flatMapLatest { proj ->
            if (proj == null) flowOf(null)
            else prefs.observeProjectSpecSummary(proj.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _requestScanState = MutableStateFlow<RequestScanUiState>(RequestScanUiState.Idle)
    val requestScanState: StateFlow<RequestScanUiState> = _requestScanState.asStateFlow()

    private val _labScanState = MutableStateFlow<LabScanUiState>(LabScanUiState.Idle)
    val labScanState: StateFlow<LabScanUiState> = _labScanState.asStateFlow()

    private val _correctiveActionAiState = MutableStateFlow<CorrectiveActionAiUiState>(CorrectiveActionAiUiState.Idle)
    val correctiveActionAiState: StateFlow<CorrectiveActionAiUiState> = _correctiveActionAiState.asStateFlow()

    private val _pendingNewEntryScanPrompt = MutableStateFlow(false)
    val pendingNewEntryScanPrompt: StateFlow<Boolean> = _pendingNewEntryScanPrompt.asStateFlow()

    private val _pendingLabReportUploadPrompt = MutableStateFlow<FdtRecord?>(null)
    val pendingLabReportUploadPrompt: StateFlow<FdtRecord?> = _pendingLabReportUploadPrompt.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiStreamingText = MutableStateFlow<String?>(null)
    val aiStreamingText: StateFlow<String?> = _aiStreamingText.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _lastExportedFile = MutableStateFlow<Pair<File, String>?>(null)
    val lastExportedFile: StateFlow<Pair<File, String>?> = _lastExportedFile.asStateFlow()

    private val lastBackupMeta: Flow<Pair<String?, String?>> = activeProject
        .flatMapLatest { proj ->
            if (proj == null) flowOf(null to null)
            else combine(
                prefs.observeLastBackupAt(proj.id),
                prefs.observeLastBackupTarget(proj.id)
            ) { at, target -> at to target }
        }

    val pendingSyncCount: StateFlow<Int> = combine(
        recordsState,
        materialTestingRequests
    ) { recState, mtrList ->
        val fdtPending = (recState as? DataUiState.Success)?.data?.count { it.pendingSync } ?: 0
        val mtrPending = mtrList.count { !it.archived && it.pendingSync }
        fdtPending + mtrPending
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val dataSyncStatus: StateFlow<DataSyncStatus> = combine(
        recordsState,
        materialTestingRequests,
        isOnline,
        dataRepository.syncStatus,
        lastBackupMeta
    ) { state, mtrs, online, repoStatus, backupPair ->
        val records = (state as? DataUiState.Success)?.data ?: emptyList()
        val pendingFdt = records.count { it.pendingSync }
        val pendingMtrSync = mtrs.count { !it.archived && it.pendingSync }
        val pendingQaReports = mtrs.count {
            !it.archived && it.relatedToFdt &&
                (it.statusEnum == MaterialTestingRequestStatus.REQUESTED ||
                    it.statusEnum == MaterialTestingRequestStatus.SAMPLE_COLLECTED ||
                    it.statusEnum == MaterialTestingRequestStatus.IN_LAB)
        }
        repoStatus.copy(
            isCloudBacked = repository.isCloudBacked,
            isOnline = online,
            pendingUploads = pendingFdt + pendingMtrSync,
            pendingMaterialReports = pendingQaReports,
            syncedRecords = (records.size - pendingFdt).coerceAtLeast(0),
            lastBackupAtDisplay = backupPair.first,
            lastBackupTarget = backupPair.second
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        DataSyncStatus(isCloudBacked = repository.isCloudBacked)
    )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, userDisplayName, userEmail, userPhotoUrl)
        }
        if (repository.isCloudBacked) {
            viewModelScope.launch {
                val claimedIds = mutableSetOf<String>()
                val lastSyncedMemberSets = mutableMapOf<String, Set<String>>()
                val cleanUserEmail = userEmail.trim().lowercase().takeIf { it.contains("@") }
                projectsState.collect { state ->
                    val projects = (state as? DataUiState.Success)?.data ?: return@collect
                    for (proj in projects) {
                        if (cleanUserEmail != null &&
                            currentUserId !in proj.memberUids &&
                            proj.memberEmails.any { it.equals(cleanUserEmail, ignoreCase = true) } &&
                            claimedIds.add(proj.id)
                        ) {
                            val claimRes = repository.claimInvitedProject(proj, currentUserId)
                            if (claimRes.isSuccess) {
                                _statusBanner.value = "Joined shared project '${proj.projectName}' as QA/QC Engineer."
                            } else {
                                claimedIds.remove(proj.id)
                            }
                        }
                        if (proj.ownerUid == currentUserId && proj.memberUids.size > 1) {
                            val memberSet = proj.memberUids.toSet()
                            if (lastSyncedMemberSets[proj.id] != memberSet) {
                                lastSyncedMemberSets[proj.id] = memberSet
                                viewModelScope.launch {
                                    repository.syncMemberUidsToProjectChildren(proj.id, proj.memberUids)
                                }
                            }
                        }
                    }
                }
            }
            viewModelScope.launch {
                var wasOffline = false
                isOnline.collect { online ->
                    if (!online) {
                        wasOffline = true
                    } else if (wasOffline) {
                        wasOffline = false
                        val pendingBefore = pendingSyncCount.value
                        val syncRes = repository.syncPendingWrites()
                        if (syncRes.isSuccess && pendingBefore > 0) {
                            _statusBanner.value = "Connection restored — synced $pendingBefore offline FDT record(s) to cloud."
                        }
                    }
                }
            }
        }
        // Instant alerts for newly failed tests, retests, and new team comments after initial load.
        viewModelScope.launch {
            var seededProjectId: String? = null
            var seenFailedOrRetestKeys = mutableSetOf<String>()
            recordsState.collect { state ->
                val projId = activeProject.value?.id ?: return@collect
                val records = (state as? DataUiState.Success)?.data ?: return@collect
                if (seededProjectId != projId) {
                    seededProjectId = projId
                    seenFailedOrRetestKeys = records
                        .filter { !it.archived && (it.overallResultEnum == FdtResult.FAIL || it.testCategoryEnum == FdtTestCategory.RETEST) }
                        .map { "${it.id}_${it.overallResult}_${it.testCategory}" }
                        .toMutableSet()
                    return@collect
                }
                for (rec in records.filter { !it.archived }) {
                    val key = "${rec.id}_${rec.overallResult}_${rec.testCategory}"
                    val isFail = rec.overallResultEnum == FdtResult.FAIL
                    val isRetest = rec.testCategoryEnum == FdtTestCategory.RETEST
                    if ((isFail || isRetest) && seenFailedOrRetestKeys.add(key)) {
                        val title = if (isFail) "FAIL Alert • ${rec.senderRefNumber}" else "Retest Logged • ${rec.senderRefNumber}"
                        val who = rec.createdByName?.takeIf { it.isNotBlank() } ?: "QA/QC Engineer"
                        val body = "${rec.layerReference ?: rec.roadStructure ?: "Road section"} (${rec.resolvedLocation()}) by $who"
                        triggerPopupNotification(
                            context = appContext,
                            title = title,
                            body = body,
                            category = if (isFail) "FAILED_TEST" else "RETEST",
                            linkedFdtRef = rec.senderRefNumber,
                            openDestinationRoute = "RETESTS"
                        )
                        break
                    }
                }
            }
        }
        viewModelScope.launch {
            var seededChatProjectId: String? = null
            var seenChatIds = mutableSetOf<String>()
            chatMessages.collect { messages ->
                val projId = activeProject.value?.id ?: return@collect
                if (seededChatProjectId != projId) {
                    seededChatProjectId = projId
                    seenChatIds = messages.map { it.id }.toMutableSet()
                    return@collect
                }
                val newIncoming = messages.firstOrNull { it.id !in seenChatIds && it.senderUid != currentUserId }
                messages.forEach { seenChatIds.add(it.id) }
                if (newIncoming != null) {
                    triggerPopupNotification(
                        context = appContext,
                        title = "${newIncoming.senderName} • ${newIncoming.activityTag}",
                        body = listOfNotNull(newIncoming.linkedFdtRef?.let { "Ref $it" }, newIncoming.messageText).joinToString(" — "),
                        category = "TEAM_CHAT",
                        linkedFdtRef = newIncoming.linkedFdtRef,
                        openDestinationRoute = "TEAM_CHAT"
                    )
                }
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun manualSyncPendingWrites() {
        if (!repository.isCloudBacked) {
            _statusBanner.value = "Guest local offline storage active on this device."
            return
        }
        if (!isOnline.value) {
            val queued = pendingSyncCount.value
            _statusBanner.value = "Offline Persistence active ($queued queued). Auto-syncs when internet returns."
            return
        }
        viewModelScope.launch {
            val pendingBefore = pendingSyncCount.value
            val res = repository.syncPendingWrites()
            res.onSuccess {
                _statusBanner.value = if (pendingBefore > 0) {
                    "Synced $pendingBefore queued offline FDT record(s) to Firestore."
                } else {
                    "All FDT records are synced with Firestore."
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Sync check failed."
            }
        }
    }

    fun selectProject(projectId: String) {
        _selectedProjectId.value = projectId
        viewModelScope.launch {
            prefs.setSelectedProjectId(projectId)
        }
    }

    fun updateFilters(transform: (FdtFilters) -> FdtFilters) {
        _filters.update(transform)
    }

    fun clearFilters() {
        _filters.value = FdtFilters()
    }

    fun seedDemoProject() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.seedReferenceDemoProject(userDisplayName)
            _isBusy.value = false
            res.onSuccess { newId ->
                selectProject(newId)
                _statusBanner.value = "Reference demo project (CMW-2016-NO15) created."
            }.onFailure {
                _statusBanner.value = "Failed to create demo project: ${it.localizedMessage}"
            }
        }
    }

    fun createProject(
        name: String,
        contractNo: String,
        employer: String,
        consultant: String,
        contractor: String,
        location: String,
        startDate: String,
        completionDate: String = "",
        description: String = "",
        prefix: String = "FDT-",
        startSeq: Long = 1L,
        defaultThreshold: Double? = 95.0,
        logoDataUri: String? = null,
        employerLogoDataUri: String? = null,
        consultantLogoDataUri: String? = null,
        contractorLogoDataUri: String? = null,
        subContractor: String = "",
        subContractorLogoDataUri: String? = null,
        consultantRequestTemplateFileName: String? = null,
        consultantRequestTemplateMimeType: String? = null,
        consultantRequestTemplateDataUri: String? = null,
        consultantRequestTemplateNotes: String? = null
    ) {
        viewModelScope.launch {
            val cleanEmail = userEmail.trim().lowercase().takeIf { it.contains("@") }
            val proj = FdtProject(
                ownerUid = currentUserId,
                ownerEmail = cleanEmail,
                memberUids = listOf(currentUserId),
                memberEmails = listOfNotNull(cleanEmail),
                memberRoles = mapOf(currentUserId to ProjectRole.Administrator.name),
                projectName = name.trim(),
                contractNumber = contractNo.trim(),
                employer = employer.ifBlank { null },
                consultant = consultant.ifBlank { null },
                contractor = contractor.ifBlank { null },
                subContractor = subContractor.ifBlank { null },
                location = location.ifBlank { null },
                startDate = startDate.ifBlank { null },
                completionDate = completionDate.ifBlank { null },
                description = description.ifBlank { null },
                active = true,
                logoDataUri = logoDataUri ?: employerLogoDataUri,
                employerLogoDataUri = employerLogoDataUri ?: logoDataUri,
                consultantLogoDataUri = consultantLogoDataUri,
                contractorLogoDataUri = contractorLogoDataUri,
                subContractorLogoDataUri = subContractorLogoDataUri,
                consultantRequestTemplateFileName = consultantRequestTemplateFileName?.ifBlank { null },
                consultantRequestTemplateMimeType = consultantRequestTemplateMimeType?.ifBlank { null },
                consultantRequestTemplateDataUri = consultantRequestTemplateDataUri?.ifBlank { null },
                consultantRequestTemplateNotes = consultantRequestTemplateNotes?.ifBlank { null },
                refPrefix = prefix.ifBlank { "FDT-" },
                nextRefSequence = startSeq.coerceAtLeast(1L),
                defaultAcceptanceCriteria = defaultThreshold,
                layerAcceptanceCriteria = if (defaultThreshold != null) {
                    mapOf(
                        "Embankment" to defaultThreshold,
                        "Formation" to defaultThreshold,
                        "Backfilling" to defaultThreshold
                    )
                } else emptyMap()
            )
            _isBusy.value = true
            val res = repository.createProject(proj)
            _isBusy.value = false
            res.onSuccess { id ->
                selectProject(id)
                _statusBanner.value = "Project '$name' created."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to create project."
            }
        }
    }

    fun updateProjectSettings(updated: FdtProject) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateProject(updated, userDisplayName)
            _isBusy.value = false
            res.onSuccess {
                _statusBanner.value = "Project settings saved."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update settings."
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteProject(projectId, userDisplayName)
            _isBusy.value = false
            res.onSuccess {
                if (_selectedProjectId.value == projectId) {
                    _selectedProjectId.value = null
                }
                _statusBanner.value = "Project and its FDT register deleted."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to delete project."
            }
        }
    }

    fun setProjectActive(projectId: String, active: Boolean) {
        viewModelScope.launch {
            val res = repository.setProjectActive(projectId, active, userDisplayName)
            res.onSuccess {
                _statusBanner.value = if (active) "Project activated." else "Project deactivated."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update project status."
            }
        }
    }

    fun addProjectDocument(doc: ProjectDocumentAttachment) {
        val proj = activeProject.value ?: return
        val updatedDocs = (proj.projectDocuments + doc).take(20)
        updateProjectSettings(proj.copy(projectDocuments = updatedDocs))
    }

    fun removeProjectDocument(docId: String) {
        val proj = activeProject.value ?: return
        updateProjectSettings(proj.copy(projectDocuments = proj.projectDocuments.filterNot { it.docId == docId }))
    }

    fun resetApplicationData(onResetComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.resetApplicationData(currentUserId)
            prefs.clearAllProjectPreferences()
            _isBusy.value = false
            res.onSuccess {
                _selectedProjectId.value = null
                _filters.value = FdtFilters()
                _entryForm.value = FdtEntryFormState()
                _importState.value = ImportWizardState()
                _specScanState.value = SpecScanUiState.Idle
                _requestScanState.value = RequestScanUiState.Idle
                _labScanState.value = LabScanUiState.Idle
                _aiMessages.value = emptyList()
                _aiStreamingText.value = null
                _lastExportedFile.value = null
                _statusBanner.value = "All project, FDT, laboratory, and cached export data cleared."
                onResetComplete()
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Reset failed."
            }
        }
    }

    fun addProjectMember(
        memberIdentifier: String,
        role: ProjectRole = ProjectRole.QA_QC_Engineer
    ) {
        val proj = activeProject.value ?: return
        val raw = memberIdentifier.trim()
        if (raw.isBlank()) {
            _statusBanner.value = "Enter a team member's Google Mail or Engineer UID."
            return
        }
        val effectiveRole = ProjectRole.QA_QC_Engineer
        if (raw.contains("@")) {
            val email = raw.lowercase()
            val emailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
            if (!emailRegex.matches(email)) {
                _statusBanner.value = "Enter a valid Google Mail address (e.g. colleague@gmail.com)."
                return
            }
            if (proj.memberEmails.any { it.equals(email, ignoreCase = true) }) {
                _statusBanner.value = "$email is already added to this project."
                return
            }
            if (proj.memberEmails.size >= 25) {
                _statusBanner.value = "Maximum 25 team member emails per project reached."
                return
            }
            val updatedEmails = (proj.memberEmails + email).map { it.trim().lowercase() }.distinct().take(25)
            viewModelScope.launch {
                _isBusy.value = true
                val res = repository.updateProject(proj.copy(memberEmails = updatedEmails), userDisplayName)
                _isBusy.value = false
                res.onSuccess {
                    _statusBanner.value = "Added $email as QA/QC Engineer. They join automatically after signing in with Google Mail."
                }.onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to add team member."
                }
            }
        } else {
            val uidRegex = Regex("^[a-zA-Z0-9_\\-]{4,128}$")
            if (!uidRegex.matches(raw)) {
                _statusBanner.value = "Enter a valid Google Mail address or Engineer UID."
                return
            }
            val updatedMembers = (proj.memberUids + raw).distinct().take(25)
            val updatedRoles = proj.memberRoles.toMutableMap().apply {
                this[raw] = if (raw == proj.ownerUid) ProjectRole.Administrator.name else effectiveRole.name
            }
            viewModelScope.launch {
                _isBusy.value = true
                val res = repository.updateProject(
                    proj.copy(memberUids = updatedMembers, memberRoles = updatedRoles),
                    userDisplayName
                )
                if (res.isSuccess && repository.isCloudBacked) {
                    repository.syncMemberUidsToProjectChildren(proj.id, updatedMembers)
                }
                _isBusy.value = false
                res.onSuccess {
                    _statusBanner.value = "Added QA/QC Engineer ($raw) and synced project access."
                }.onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to add team member."
                }
            }
        }
    }

    fun removeProjectMember(memberIdentifier: String) {
        val proj = activeProject.value ?: return
        val target = memberIdentifier.trim()
        if (target.isBlank()) return
        if (target.contains("@")) {
            val email = target.lowercase()
            if (proj.ownerEmail?.equals(email, ignoreCase = true) == true) {
                _statusBanner.value = "Project Lead email cannot be removed."
                return
            }
            val updatedEmails = proj.memberEmails.filterNot { it.equals(email, ignoreCase = true) }
            updateProjectSettings(proj.copy(memberEmails = updatedEmails))
        } else {
            if (target == proj.ownerUid) {
                _statusBanner.value = "Project Lead cannot be removed."
                return
            }
            val updatedMembers = proj.memberUids.filterNot { it == target }.ifEmpty { listOf(proj.ownerUid) }
            val updatedRoles = proj.memberRoles.toMutableMap().apply { remove(target) }
            viewModelScope.launch {
                _isBusy.value = true
                val res = repository.updateProject(
                    proj.copy(memberUids = updatedMembers, memberRoles = updatedRoles),
                    userDisplayName
                )
                if (res.isSuccess && repository.isCloudBacked) {
                    repository.syncMemberUidsToProjectChildren(proj.id, updatedMembers)
                }
                _isBusy.value = false
                res.onSuccess {
                    _statusBanner.value = "Removed team member and updated access."
                }.onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to remove team member."
                }
            }
        }
    }

    fun syncTeamAccess() {
        val proj = activeProject.value ?: return
        if (proj.ownerUid != currentUserId) {
            _statusBanner.value = "Only the Lead QA/QC Engineer can sync team access."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.syncMemberUidsToProjectChildren(proj.id, proj.memberUids)
            _isBusy.value = false
            res.onSuccess { count ->
                _statusBanner.value = if (count > 0) {
                    "Synced team access across $count project record(s)."
                } else {
                    "All project records are already shared with your QA/QC team."
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to sync team access."
            }
        }
    }

    fun assignSectionToEngineer(sectionOrWirLabel: String, engineerEmail: String) {
        val proj = activeProject.value ?: return
        val cleanSection = sectionOrWirLabel.trim().take(120)
        val cleanEngineer = engineerEmail.trim().lowercase().take(160)
        if (cleanSection.isBlank() || cleanEngineer.isBlank()) {
            _statusBanner.value = "Enter a road chainage section/WIR and select a teammate."
            return
        }
        val nextAssignments = proj.chainageAssignments.toMutableMap().apply {
            put(cleanSection, cleanEngineer)
        }
        updateProjectSettings(proj.copy(chainageAssignments = nextAssignments))
        _statusBanner.value = "Assigned '$cleanSection' to $cleanEngineer."
    }

    fun removeSectionAssignment(sectionOrWirLabel: String) {
        val proj = activeProject.value ?: return
        if (sectionOrWirLabel !in proj.chainageAssignments) return
        val nextAssignments = proj.chainageAssignments.toMutableMap().apply {
            remove(sectionOrWirLabel)
        }
        updateProjectSettings(proj.copy(chainageAssignments = nextAssignments))
        _statusBanner.value = "Removed assignment for '$sectionOrWirLabel'."
    }

    // --- FDT Entry Form Management ---

    fun prepareNewEntry(
        category: FdtTestCategory = FdtTestCategory.REGULAR,
        promptRequestScan: Boolean = false
    ) {
        val proj = activeProject.value
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val autoRef = if (proj != null) {
            FdtCalculations.formatReferenceNumber(proj.refPrefix, proj.nextRefSequence)
        } else "FDT-1"
        val resolvedThreshold = FdtCalculations.resolveAcceptanceThreshold(proj, null)
        val initialMaterial = proj?.layerOptions?.firstOrNull().orEmpty()
        val matSerial = FdtCalculations.computeNextMaterialSerial(proj, existingRecords, initialMaterial)
        val matchedReport = fdtMaterialQualityRegister.value.firstOrNull { mtr ->
            mtr.labReportNumber?.isNotBlank() == true &&
                (mtr.materialName.equals(initialMaterial, ignoreCase = true) ||
                    mtr.layerOrStructure.equals(initialMaterial, ignoreCase = true))
        }
        _requestScanState.value = RequestScanUiState.Idle
        _pendingLabReportUploadPrompt.value = null
        _pendingNewEntryScanPrompt.value = promptRequestScan
        _entryForm.value = FdtEntryFormState(
            projectName = proj?.projectName.orEmpty(),
            senderRefNumber = autoRef,
            groupingType = "Package",
            packageName = proj?.packageOptions?.firstOrNull().orEmpty(),
            roadStructure = "",
            side = proj?.sideOptions?.firstOrNull() ?: "LHS",
            layerReference = "",
            soilType = "",
            acceptanceThreshold = resolvedThreshold?.toString() ?: "",
            isAcceptanceThresholdCustom = false,
            testCategory = category,
            materialSerialNumber = matSerial.nextNumber,
            materialSerialLabel = matSerial.formattedLabel,
            qualityTestReportRef = matchedReport?.labReportNumber ?: matchedReport?.requestNumber.orEmpty()
        )
    }

    fun switchEntryFormProject(projectId: String) {
        val allProjects = (projectsState.value as? DataUiState.Success)?.data ?: return
        val newProj = allProjects.firstOrNull { it.id == projectId } ?: return
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        selectProject(projectId)
        _entryForm.update { prev ->
            val autoRef = if (prev.editingRecordId == null && !prev.isManualRefOverride) {
                FdtCalculations.formatReferenceNumber(newProj.refPrefix, newProj.nextRefSequence)
            } else prev.senderRefNumber
            val matAssignment = if (prev.editingRecordId == null) {
                FdtCalculations.computeNextMaterialSerial(
                    newProj,
                    existingRecords,
                    prev.soilType.ifBlank { prev.layerReference }
                )
            } else null
            val nextThresholdStr = if (!prev.isAcceptanceThresholdCustom) {
                FdtCalculations.resolveAcceptanceThreshold(newProj, prev.layerReference)?.toString()
                    ?: prev.acceptanceThreshold
            } else prev.acceptanceThreshold
            val threshold = nextThresholdStr.toDoubleOrNull()
            val parentMdd = FdtCalculations.validPositiveDoubleOrNull(prev.mdd.toDoubleOrNull())
            val updatedSpots = prev.spots.map { spot ->
                val effMdd = FdtCalculations.validPositiveDoubleOrNull(spot.mddOverride) ?: parentMdd
                val cleanFdd = FdtCalculations.validPositiveDoubleOrNull(spot.fieldDryDensity)
                val comp = FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
                    ?: FdtCalculations.calculateCompactionPct(cleanFdd, effMdd)
                val manualHint = if (spot.manualAssessed) spot.resultEnum else FdtResult.PENDING
                val (res, manual) = FdtCalculations.evaluateSpotResult(comp, threshold, manualHint)
                spot.copy(fieldDryDensity = cleanFdd, compactionPct = comp, result = res.name, manualAssessed = manual)
            }
            val next = prev.copy(
                projectName = newProj.projectName,
                senderRefNumber = autoRef,
                packageName = prev.packageName.ifBlank { newProj.packageOptions.firstOrNull().orEmpty() },
                acceptanceThreshold = nextThresholdStr,
                materialSerialNumber = matAssignment?.nextNumber ?: prev.materialSerialNumber,
                materialSerialLabel = matAssignment?.formattedLabel ?: prev.materialSerialLabel,
                spots = updatedSpots
            )
            next.copy(validationErrors = computeValidation(next))
        }
    }

    fun dismissNewEntryScanPrompt() {
        _pendingNewEntryScanPrompt.value = false
    }

    fun clearRequestScanError() {
        _requestScanState.value = RequestScanUiState.Idle
    }

    fun scanFdtRequestPage(
        context: Context,
        uri: Uri? = null,
        mimeType: String? = null,
        capturedPhotoDataUri: String? = null
    ) {
        _pendingNewEntryScanPrompt.value = false
        val proj = activeProject.value
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _requestScanState.value = RequestScanUiState.Loading
            val resolvedPreviewUri = capturedPhotoDataUri ?: if (uri != null && mimeType?.startsWith("image/") == true) {
                SitePhotoUtils.compressUriToDataUri(context, uri, AttachmentKind.WIR_FORM, enhanceContrast = true)
            } else null

            val res = aiRepository.scanFdtRequestPage(
                context = context,
                project = proj,
                uri = uri,
                mimeType = mimeType,
                capturedPhotoDataUri = capturedPhotoDataUri
            )
            res.onSuccess { scanned ->
                _requestScanState.value = RequestScanUiState.Idle
                val dupWir = scanned.wirNumber?.trim()?.takeIf { it.isNotBlank() }?.let { wir ->
                    existingRecords.firstOrNull {
                        it.id != _entryForm.value.editingRecordId &&
                            it.wirNumber?.trim()?.equals(wir, ignoreCase = true) == true
                    }
                }
                _entryForm.update { prev ->
                    var merged = mergeScannedRequestIntoForm(prev, scanned, proj)
                    if (resolvedPreviewUri != null && merged.sitePhotos.size < 8) {
                        val wirAtt = SitePhotoAttachment(
                            photoId = "wir_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                            dataUri = resolvedPreviewUri,
                            caption = "Scanned WIR ${scanned.wirNumber.orEmpty()}".trim(),
                            attachmentType = AttachmentKind.WIR_FORM.name,
                            capturedByUid = currentUserId,
                            capturedByName = userDisplayName,
                            capturedAtDisplay = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                        )
                        val withoutOldWir = merged.sitePhotos.filterNot { it.attachmentKindEnum == AttachmentKind.WIR_FORM }
                        merged = merged.copy(
                            sitePhotos = (listOf(wirAtt) + withoutOldWir).take(8),
                            scannedWirSourceUri = resolvedPreviewUri
                        )
                    } else if (resolvedPreviewUri != null) {
                        merged = merged.copy(scannedWirSourceUri = resolvedPreviewUri)
                    }
                    merged = merged.copy(
                        scannedConfidence = scanned.confidenceScore,
                        uncertainFields = scanned.uncertainFields,
                        duplicateWirWarning = dupWir?.let {
                            "Duplicate WIR detected: '${scanned.wirNumber}' already exists on ${it.senderRefNumber}."
                        }
                    )
                    merged.copy(validationErrors = computeValidation(merged))
                }
                val spotMsg = if (scanned.spots.isNotEmpty()) "${scanned.spots.size} spot(s)" else "general info"
                _statusBanner.value = if (dupWir != null) {
                    "Extracted WIR (${scanned.wirNumber}) — Warning: duplicate WIR already logged."
                } else {
                    "Auto-filled FDT form ($spotMsg) from scanned WIR / Request."
                }
            }.onFailure { err ->
                _requestScanState.value = RequestScanUiState.Error(
                    err.localizedMessage ?: "Failed to scan FDT request page."
                )
            }
        }
    }

    fun prepareEditEntry(record: FdtRecord) {
        _pendingNewEntryScanPrompt.value = false
        _pendingLabReportUploadPrompt.value = null
        _requestScanState.value = RequestScanUiState.Idle
        val proj = activeProject.value
        val loc = record.resolvedLocation().takeIf { it != "-" }.orEmpty()
        val firstSpot = record.spots.firstOrNull()
        val pkgVal = record.packageName.orEmpty()
        val inferredGroupingType = when {
            pkgVal.isNotBlank() && pkgVal.equals(firstSpot?.zone, ignoreCase = true) -> "Zone"
            pkgVal.isNotBlank() && pkgVal.equals(firstSpot?.sheetNo, ignoreCase = true) -> "Sheet"
            pkgVal.startsWith("Zone", ignoreCase = true) -> "Zone"
            pkgVal.startsWith("Sheet", ignoreCase = true) -> "Sheet"
            else -> "Package"
        }
        val layerRef = record.layerReference?.takeIf { it.isNotBlank() }
            ?: record.soilType?.takeIf { it.isNotBlank() }
            ?: FdtCalculations.DEFAULT_SOIL_TYPES.first()
        val resolvedThreshold = record.acceptanceThreshold
            ?: FdtCalculations.resolveAcceptanceThreshold(proj, layerRef)

        _entryForm.value = FdtEntryFormState(
            editingRecordId = record.id,
            projectName = proj?.projectName.orEmpty(),
            testingDate = record.testingDate,
            wirNumber = record.wirNumber.orEmpty(),
            senderRefNumber = record.senderRefNumber,
            isManualRefOverride = true,
            groupingType = inferredGroupingType,
            packageName = pkgVal,
            roadStructure = record.roadStructure.orEmpty(),
            testLocation = loc,
            chainageFrom = record.chainageFrom.orEmpty(),
            chainageTo = record.chainageTo.orEmpty(),
            side = record.side ?: "LHS",
            zone = firstSpot?.zone.orEmpty(),
            sheetNo = firstSpot?.sheetNo.orEmpty(),
            trenchNo = firstSpot?.trenchNo.orEmpty(),
            layerRefNo = record.layerRefNo.orEmpty(),
            layerReference = layerRef,
            soilType = record.soilType?.takeIf { it.isNotBlank() } ?: layerRef,
            layerThicknessMm = record.layerThicknessMm?.toInt()?.toString().orEmpty(),
            mdd = record.mdd?.toString().orEmpty(),
            omc = record.omc?.toString().orEmpty(),
            acceptanceThreshold = resolvedThreshold?.toString().orEmpty(),
            isAcceptanceThresholdCustom = record.acceptanceThreshold != null,
            requiredTests = record.requiredTests.toString(),
            testCategory = record.testCategoryEnum,
            parentFdtId = record.parentFdtId,
            parentFdtRef = record.parentFdtRef,
            correctiveAction = record.correctiveAction.orEmpty(),
            remarks = record.remarks.orEmpty(),
            spots = (record.spots.ifEmpty { listOf(FdtTestSpot(spotPosition = "CL", testNo = 1)) }).mapIndexed { idx, s ->
                val effMdd = FdtCalculations.validPositiveDoubleOrNull(s.mddOverride)
                    ?: FdtCalculations.validPositiveDoubleOrNull(record.mdd)
                val cleanFdd = FdtCalculations.validPositiveDoubleOrNull(s.fieldDryDensity)
                val cleanComp = FdtCalculations.validPositiveDoubleOrNull(s.compactionPct)
                    ?: FdtCalculations.calculateCompactionPct(cleanFdd, effMdd)
                val manualHint = if (s.manualAssessed) s.resultEnum else FdtResult.PENDING
                val (evalRes, manual) = FdtCalculations.evaluateSpotResult(cleanComp, resolvedThreshold, manualHint)
                s.copy(
                    fieldDryDensity = cleanFdd,
                    compactionPct = cleanComp,
                    result = evalRes.name,
                    manualAssessed = manual,
                    testNo = s.testNo ?: (idx + 1)
                )
            },
            sitePhotos = record.sitePhotos,
            scannedWirSourceUri = record.sitePhotos.firstOrNull { it.attachmentKindEnum == AttachmentKind.WIR_FORM }?.dataUri,
            labReportNumber = record.labReportNumber,
            labReportStatus = record.labReportStatus,
            labReportDate = record.labReportDate,
            labFieldDensity = record.labFieldDensity,
            labCompactionPct = record.labCompactionPct,
            labReportNotes = record.labReportNotes,
            fdtReportNumber = record.fdtReportNumber.orEmpty(),
            laboratoryName = record.laboratoryName.orEmpty(),
            testingStandard = record.resolvedTestingStandard(),
            testMethod = record.resolvedTestingStandard().code,
            materialSerialNumber = record.materialSerialNumber,
            materialSerialLabel = record.materialSerialLabel.orEmpty(),
            qualityTestReportRef = record.qualityTestReportRef.orEmpty()
        )
    }

    fun prepareRetestFromFailed(failedRecord: FdtRecord) {
        _pendingNewEntryScanPrompt.value = false
        _pendingLabReportUploadPrompt.value = null
        _requestScanState.value = RequestScanUiState.Idle
        val proj = activeProject.value
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val (revRef, revNum) = FdtCalculations.formatRetestRevisionRef(
            parentRef = failedRecord.senderRefNumber,
            existingRecords = existingRecords,
            parentId = failedRecord.id
        )
        val revLabel = revNum.toString().padStart(2, '0')

        val failedSpots = failedRecord.spots.filter { it.resultEnum == FdtResult.FAIL }
        val prefillSpots = (failedSpots.ifEmpty { failedRecord.spots }).map { s ->
            FdtTestSpot(
                spotChainage = s.spotChainage,
                spotPosition = s.spotPosition,
                mddOverride = s.mddOverride,
                omcOverride = s.omcOverride,
                fieldDryDensity = null,
                compactionPct = null,
                result = FdtResult.PENDING.name,
                remarks = "Retest Rev $revLabel of ${failedRecord.senderRefNumber}"
            )
        }
        val loc = failedRecord.resolvedLocation().takeIf { it != "-" }.orEmpty()
        val layerRef = failedRecord.layerReference?.takeIf { it.isNotBlank() }
            ?: failedRecord.soilType?.takeIf { it.isNotBlank() }
            ?: ""
        val resolvedThreshold = failedRecord.acceptanceThreshold
            ?: FdtCalculations.resolveAcceptanceThreshold(proj, layerRef)

        _entryForm.value = FdtEntryFormState(
            editingRecordId = null,
            projectName = proj?.projectName.orEmpty(),
            wirNumber = failedRecord.wirNumber.orEmpty(),
            senderRefNumber = revRef,
            isManualRefOverride = true,
            groupingType = "Package",
            packageName = failedRecord.packageName.orEmpty(),
            roadStructure = failedRecord.roadStructure.orEmpty(),
            testLocation = loc,
            chainageFrom = failedRecord.chainageFrom.orEmpty(),
            chainageTo = failedRecord.chainageTo.orEmpty(),
            side = failedRecord.side ?: "LHS",
            layerRefNo = failedRecord.layerRefNo.orEmpty(),
            layerReference = layerRef,
            soilType = failedRecord.soilType?.takeIf { it.isNotBlank() } ?: layerRef,
            layerThicknessMm = failedRecord.layerThicknessMm?.toInt()?.toString().orEmpty(),
            mdd = failedRecord.mdd?.toString().orEmpty(),
            omc = failedRecord.omc?.toString().orEmpty(),
            acceptanceThreshold = resolvedThreshold?.toString().orEmpty(),
            isAcceptanceThresholdCustom = failedRecord.acceptanceThreshold != null,
            requiredTests = prefillSpots.size.coerceAtLeast(1).toString(),
            testCategory = FdtTestCategory.RETEST,
            parentFdtId = failedRecord.id,
            parentFdtRef = failedRecord.senderRefNumber,
            remarks = "RETEST (Rev $revLabel) - ${failedRecord.senderRefNumber}",
            testingStandard = failedRecord.resolvedTestingStandard(),
            testMethod = failedRecord.resolvedTestingStandard().code,
            materialSerialNumber = failedRecord.materialSerialNumber,
            materialSerialLabel = failedRecord.materialSerialLabel.orEmpty(),
            qualityTestReportRef = failedRecord.qualityTestReportRef.orEmpty(),
            spots = prefillSpots
        )
        _statusBanner.value = "Linked retest to ${failedRecord.senderRefNumber} as $revRef."
    }

    /**
     * One-tap duplicate of an existing FDT test with automatic chainage increment (+25m default),
     * clearing readings/attachments so engineers can rapidly log consecutive road-layer tests.
     */
    fun prepareDuplicateEntry(source: FdtRecord, stepMeters: Double = 25.0) {
        _pendingNewEntryScanPrompt.value = false
        _pendingLabReportUploadPrompt.value = null
        _requestScanState.value = RequestScanUiState.Idle
        val proj = activeProject.value
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val nextRef = if (proj != null) {
            FdtCalculations.formatReferenceNumber(proj.refPrefix, proj.nextRefSequence)
        } else {
            "FDT-${existingRecords.size + 1}"
        }
        val layerRef = source.layerReference?.takeIf { it.isNotBlank() }
            ?: source.soilType?.takeIf { it.isNotBlank() }
            ?: ""
        val resolvedThreshold = source.acceptanceThreshold
            ?: FdtCalculations.resolveAcceptanceThreshold(proj, layerRef)

        val nextChFrom = source.chainageFrom?.let { com.example.domain.FieldWorkflowHelpers.incrementChainage(it, stepMeters) }.orEmpty()
        val nextChTo = source.chainageTo?.let { com.example.domain.FieldWorkflowHelpers.incrementChainage(it, stepMeters) }.orEmpty()
        val nextLoc = source.resolvedLocation().takeIf { it != "-" }
            ?.let { com.example.domain.FieldWorkflowHelpers.incrementChainage(it, stepMeters) }
            .orEmpty()

        val nextSpots = source.spots.ifEmpty {
            listOf(FdtTestSpot(spotChainage = nextChFrom.ifBlank { nextLoc }, spotPosition = "CL"))
        }.map { s ->
            FdtTestSpot(
                spotChainage = com.example.domain.FieldWorkflowHelpers.incrementChainage(s.spotChainage, stepMeters),
                spotPosition = s.spotPosition,
                mddOverride = s.mddOverride,
                omcOverride = s.omcOverride,
                zone = s.zone,
                sheetNo = s.sheetNo,
                result = FdtResult.PENDING.name
            )
        }

        _entryForm.value = FdtEntryFormState(
            editingRecordId = null,
            projectName = proj?.projectName.orEmpty(),
            wirNumber = source.wirNumber.orEmpty(),
            senderRefNumber = nextRef,
            isManualRefOverride = false,
            groupingType = "Package",
            packageName = source.packageName.orEmpty(),
            roadStructure = source.roadStructure.orEmpty(),
            testLocation = nextLoc,
            chainageFrom = nextChFrom,
            chainageTo = nextChTo,
            side = source.side ?: "LHS",
            layerRefNo = source.layerRefNo.orEmpty(),
            layerReference = layerRef,
            soilType = source.soilType?.takeIf { it.isNotBlank() } ?: layerRef,
            layerThicknessMm = source.layerThicknessMm?.toInt()?.toString().orEmpty(),
            mdd = source.mdd?.toString().orEmpty(),
            omc = source.omc?.toString().orEmpty(),
            acceptanceThreshold = resolvedThreshold?.toString().orEmpty(),
            isAcceptanceThresholdCustom = source.acceptanceThreshold != null,
            requiredTests = nextSpots.size.coerceAtLeast(1).toString(),
            laboratoryName = source.laboratoryName.orEmpty(),
            testingStandard = source.resolvedTestingStandard(),
            testMethod = source.resolvedTestingStandard().code,
            qualityTestReportRef = source.qualityTestReportRef.orEmpty(),
            remarks = "Duplicated from ${source.senderRefNumber} (+${stepMeters.toInt()}m)",
            spots = nextSpots
        )
        _statusBanner.value = "Duplicated ${source.senderRefNumber} (+${stepMeters.toInt()}m chainage) as $nextRef."
    }

    fun applyBulkSpots(spots: List<FdtTestSpot>) {
        if (spots.isEmpty()) return
        _entryForm.update { state ->
            state.copy(
                spots = spots,
                requiredTests = spots.size.toString()
            )
        }
        _statusBanner.value = "Applied ${spots.size} spot(s) from bulk entry grid."
    }

    fun linkRetestToParentRecord(parentRecord: FdtRecord) {
        val proj = activeProject.value
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val (revRef, revNum) = FdtCalculations.formatRetestRevisionRef(
            parentRef = parentRecord.senderRefNumber,
            existingRecords = existingRecords,
            parentId = parentRecord.id
        )
        val revLabel = revNum.toString().padStart(2, '0')
        val loc = parentRecord.resolvedLocation().takeIf { it != "-" }.orEmpty()
        val layerRef = parentRecord.layerReference?.takeIf { it.isNotBlank() }
            ?: parentRecord.soilType?.takeIf { it.isNotBlank() }
            ?: ""
        val resolvedThreshold = parentRecord.acceptanceThreshold
            ?: FdtCalculations.resolveAcceptanceThreshold(proj, layerRef)

        _entryForm.update { state ->
            val parentStd = parentRecord.resolvedTestingStandard()
            val next = state.copy(
                testCategory = FdtTestCategory.RETEST,
                parentFdtId = parentRecord.id,
                parentFdtRef = parentRecord.senderRefNumber,
                senderRefNumber = revRef,
                isManualRefOverride = true,
                wirNumber = state.wirNumber.ifBlank { parentRecord.wirNumber.orEmpty() },
                packageName = state.packageName.ifBlank { parentRecord.packageName.orEmpty() },
                roadStructure = state.roadStructure.ifBlank { parentRecord.roadStructure.orEmpty() },
                testLocation = state.testLocation.ifBlank { loc },
                chainageFrom = state.chainageFrom.ifBlank { parentRecord.chainageFrom.orEmpty() },
                chainageTo = state.chainageTo.ifBlank { parentRecord.chainageTo.orEmpty() },
                side = state.side.ifBlank { parentRecord.side ?: "LHS" },
                layerRefNo = state.layerRefNo.ifBlank { parentRecord.layerRefNo.orEmpty() },
                layerReference = state.layerReference.ifBlank { layerRef },
                soilType = state.soilType.ifBlank { parentRecord.soilType ?: layerRef },
                layerThicknessMm = state.layerThicknessMm.ifBlank { parentRecord.layerThicknessMm?.toInt()?.toString().orEmpty() },
                mdd = state.mdd.ifBlank { parentRecord.mdd?.toString().orEmpty() },
                omc = state.omc.ifBlank { parentRecord.omc?.toString().orEmpty() },
                acceptanceThreshold = if (state.isAcceptanceThresholdCustom) state.acceptanceThreshold else (resolvedThreshold?.toString() ?: state.acceptanceThreshold),
                testingStandard = parentStd,
                testMethod = parentStd.code,
                remarks = state.remarks.ifBlank { "RETEST (Rev $revLabel) - ${parentRecord.senderRefNumber}" }
            )
            next.copy(validationErrors = computeValidation(next))
        }
        _statusBanner.value = "Connected retest to ${parentRecord.senderRefNumber} ($revRef)."
    }

    fun saveQuickFieldDensityTest(
        test: FieldDensityTest,
        onSaved: () -> Unit
    ) {
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            var proj = activeProject.value
                ?: (projectsState.value as? DataUiState.Success)?.data?.firstOrNull()
            if (proj == null) {
                val newProj = FdtProject(
                    ownerUid = currentUserId,
                    memberUids = listOf(currentUserId),
                    memberRoles = mapOf(currentUserId to ProjectRole.Administrator.name),
                    projectName = "Field Density Project",
                    contractNumber = "CON-FDT-01",
                    refPrefix = "FDT-",
                    nextRefSequence = 1L,
                    defaultAcceptanceCriteria = 95.0
                )
                val createdRes = repository.createProject(newProj)
                val createdId = createdRes.getOrElse { err ->
                    _isBusy.value = false
                    _statusBanner.value = err.localizedMessage ?: "Failed to create project."
                    return@launch
                }
                selectProject(createdId)
                proj = newProj.copy(id = createdId)
            }

            val matLabelSource = test.soilType?.takeIf { it.isNotBlank() } ?: "Embankment"
            val matAssignment = FdtCalculations.computeNextMaterialSerial(proj, existingRecords, matLabelSource)
            val testWithSerial = if (test.materialSerialLabel.isNullOrBlank()) {
                test.copy(materialSerialLabel = matAssignment.formattedLabel)
            } else test
            val fieldRepo = FieldDensityTestRepository(repository)
            val result = fieldRepo.createFieldDensityTest(
                project = proj,
                test = testWithSerial.copy(
                    projectId = proj.id,
                    ownerUid = proj.ownerUid,
                    memberUids = proj.memberUids,
                    createdBy = currentUserId
                ),
                existingRecords = existingRecords,
                actorUid = currentUserId,
                actorName = userDisplayName,
                layerReference = matLabelSource
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBanner.value = "Saved ${matAssignment.formattedLabel} (${testWithSerial.station.ifBlank { testWithSerial.location }}) to Firestore."
                onSaved()
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save Field Density Test."
            }
        }
    }

    fun saveDataEntryTest(
        test: FieldDensityTest,
        onSaved: () -> Unit
    ) {
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            var proj = activeProject.value
                ?: (projectsState.value as? DataUiState.Success)?.data?.firstOrNull()
            if (proj == null) {
                val newProj = FdtProject(
                    ownerUid = currentUserId,
                    memberUids = listOf(currentUserId),
                    memberRoles = mapOf(currentUserId to ProjectRole.Administrator.name),
                    projectName = "Field Density Project",
                    contractNumber = "CON-FDT-01",
                    refPrefix = "FDT-",
                    nextRefSequence = 1L,
                    defaultAcceptanceCriteria = 95.0
                )
                val createdRes = repository.createProject(newProj)
                val createdId = createdRes.getOrElse { err ->
                    _isBusy.value = false
                    _statusBanner.value = err.localizedMessage ?: "Failed to create project."
                    return@launch
                }
                selectProject(createdId)
                proj = newProj.copy(id = createdId)
            }

            val matLabelSource = test.soilType?.takeIf { it.isNotBlank() } ?: "Embankment"
            val matAssignment = FdtCalculations.computeNextMaterialSerial(proj, existingRecords, matLabelSource)
            val testWithSerial = if (test.materialSerialLabel.isNullOrBlank()) {
                test.copy(materialSerialLabel = matAssignment.formattedLabel)
            } else test
            val result = dataRepository.storeDensityTest(
                project = proj,
                test = testWithSerial.copy(
                    projectId = proj.id,
                    ownerUid = proj.ownerUid,
                    memberUids = proj.memberUids,
                    createdBy = currentUserId
                ),
                existingRecords = existingRecords,
                actorUid = currentUserId,
                actorName = userDisplayName,
                layerReference = matLabelSource
            )
            _isBusy.value = false
            result.onSuccess {
                val methodTag = testWithSerial.testMethodEnum.shortLabel
                _statusBanner.value = "Saved $methodTag (${matAssignment.formattedLabel}) at ${testWithSerial.station.ifBlank { testWithSerial.location }}."
                onSaved()
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save test entry."
            }
        }
    }

    fun syncProjectDataToCloud() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = dataRepository.syncProjectToCloud()
            _isBusy.value = false
            res.onSuccess { status ->
                _statusBanner.value = when {
                    !status.isCloudBacked -> "Local offline backup updated."
                    !status.isOnline -> status.lastError ?: "Offline cache active — pending writes queued."
                    else -> "Cloud sync completed (${status.syncedRecords} record(s) synced)."
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Cloud sync failed."
            }
        }
    }

    fun exportCloudBackup(context: Context) {
        val proj = activeProject.value ?: run {
            _statusBanner.value = "Select or create a project before exporting a backup."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = dataRepository.exportProjectCloudBackup(context, proj, currentUserId)
            _isBusy.value = false
            res.onSuccess { file ->
                _lastExportedFile.value = file to "application/json"
                ImportExportManager.shareExportedFile(
                    context = context,
                    file = file,
                    mimeType = "application/json",
                    chooserTitle = "Share FDT Cloud Backup",
                    subject = "${proj.projectName} — FDT Cloud Backup (${proj.contractNumber})"
                )
                _statusBanner.value = "Cloud backup JSON ready: ${file.name}"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to export cloud backup."
            }
        }
    }

    fun restoreCloudBackupFromUri(context: Context, uri: Uri) {
        val proj = activeProject.value ?: run {
            _statusBanner.value = "Select or create a target project before restoring a backup."
            return
        }
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            val res = dataRepository.restoreProjectBackupFromUri(
                context = context,
                uri = uri,
                targetProject = proj,
                existingRecords = existingRecords,
                actorUid = currentUserId,
                actorName = userDisplayName
            )
            _isBusy.value = false
            res.onSuccess { restored ->
                _statusBanner.value = if (restored > 0) {
                    "Restored $restored FDT record(s) into ${proj.projectName} and synced."
                } else {
                    "Backup verified — all records already exist in ${proj.projectName}."
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to restore backup file."
            }
        }
    }

    private fun computeValidation(
        state: FdtEntryFormState,
        requireCompleted: Boolean = state.showValidationErrors
    ): FdtCalculations.EntryValidationResult = FdtCalculations.validateEntryFields(
        projectName = state.projectName,
        testLocation = state.testLocation,
        senderRefNumber = state.senderRefNumber,
        mddRaw = state.mdd,
        omcRaw = state.omc,
        spots = state.spots,
        requireCompletedMeasurements = requireCompleted,
        acceptanceThresholdRaw = state.acceptanceThreshold
    )

    fun updateEntryForm(transform: (FdtEntryFormState) -> FdtEntryFormState) {
        val proj = activeProject.value
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        _entryForm.update { prev ->
            var next = transform(prev)
            // Keep testLocation synced with chainage range if user edits chainageFrom/chainageTo while testLocation matches previous auto-range
            val prevAutoRange = listOf(prev.chainageFrom.trim(), prev.chainageTo.trim())
                .filter { it.isNotEmpty() }.joinToString(" to ")
            if ((next.chainageFrom != prev.chainageFrom || next.chainageTo != prev.chainageTo) &&
                (prev.testLocation.isBlank() || prev.testLocation == prevAutoRange)
            ) {
                val newAutoRange = listOf(next.chainageFrom.trim(), next.chainageTo.trim())
                    .filter { it.isNotEmpty() }.joinToString(" to ")
                next = next.copy(testLocation = newAutoRange)
            }

            if (next.layerReference != prev.layerReference || next.soilType != prev.soilType) {
                if (next.editingRecordId == null) {
                    val matLabel = next.soilType.ifBlank { next.layerReference }
                    val assign = FdtCalculations.computeNextMaterialSerial(proj, existingRecords, matLabel)
                    next = next.copy(
                        materialSerialNumber = assign.nextNumber,
                        materialSerialLabel = assign.formattedLabel
                    )
                }
                if (next.qualityTestReportRef.isBlank()) {
                    val matName = next.soilType.ifBlank { next.layerReference }
                    val matched = fdtMaterialQualityRegister.value.firstOrNull { mtr ->
                        mtr.materialName.contains(matName, ignoreCase = true) ||
                            matName.contains(mtr.materialName, ignoreCase = true) ||
                            mtr.layerOrStructure.equals(matName, ignoreCase = true)
                    }
                    val autoRpt = matched?.labReportNumber?.takeIf { it.isNotBlank() }
                        ?: matched?.requestNumber?.takeIf { it.isNotBlank() }
                    if (!autoRpt.isNullOrBlank()) {
                        next = next.copy(qualityTestReportRef = autoRpt)
                    }
                }
            }

            if (next.layerReference != prev.layerReference && !next.isAcceptanceThresholdCustom) {
                val projThreshold = FdtCalculations.resolveAcceptanceThreshold(proj, next.layerReference)
                if (projThreshold != null) {
                    next = next.copy(acceptanceThreshold = projThreshold.toString())
                }
            }

            if (next.mdd != prev.mdd ||
                next.layerReference != prev.layerReference ||
                next.acceptanceThreshold != prev.acceptanceThreshold
            ) {
                val threshold = next.acceptanceThreshold.trim().toDoubleOrNull()
                val parentMdd = FdtCalculations.validPositiveDoubleOrNull(next.mdd.toDoubleOrNull())
                val updatedSpots = next.spots.map { spot ->
                    val effMdd = FdtCalculations.validPositiveDoubleOrNull(spot.mddOverride) ?: parentMdd
                    val cleanFdd = FdtCalculations.validPositiveDoubleOrNull(spot.fieldDryDensity)
                    val newComp = if (cleanFdd != null && effMdd != null) {
                        FdtCalculations.calculateCompactionPct(cleanFdd, effMdd)
                    } else FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
                    val manualHint = if (spot.manualAssessed) spot.resultEnum else FdtResult.PENDING
                    val (res, manual) = FdtCalculations.evaluateSpotResult(newComp, threshold, manualHint)
                    spot.copy(fieldDryDensity = cleanFdd, compactionPct = newComp, result = res.name, manualAssessed = manual)
                }
                next = next.copy(spots = updatedSpots)
            }
            next.copy(validationErrors = computeValidation(next))
        }
    }

    fun addSitePhoto(
        dataUri: String,
        caption: String,
        attachmentKind: AttachmentKind = AttachmentKind.SITE_PHOTO,
        fileName: String = "",
        mimeType: String = ""
    ) {
        if (dataUri.isBlank()) return
        val currentCount = _entryForm.value.sitePhotos.size
        if (currentCount >= 20) {
            _statusBanner.value = "Maximum 20 attachments allowed per FDT report."
            return
        }
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val resolvedMime = mimeType.ifBlank {
            if (dataUri.startsWith("data:application/pdf", ignoreCase = true)) "application/pdf" else "image/jpeg"
        }
        val attachment = SitePhotoAttachment(
            photoId = "photo_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            dataUri = dataUri,
            caption = caption.trim(),
            attachmentType = attachmentKind.name,
            capturedByUid = currentUserId,
            capturedByName = userDisplayName,
            capturedAtDisplay = timestamp,
            fileName = fileName,
            mimeType = resolvedMime
        )
        _entryForm.update { it.copy(sitePhotos = it.sitePhotos + attachment) }
    }

    fun prepareNewEntryFromSiteCalc(
        wetDensity: Double,
        moisture: Double?,
        dryDensity: Double?,
        mdd: Double?,
        compaction: Double?,
        layer: String,
        result: FdtResult,
        thresholdPct: Double? = null,
        testMethod: String = FdtTestingStandard.ASTM.defaultMethod
    ) {
        prepareNewEntry(FdtTestCategory.REGULAR, promptRequestScan = false)
        val proj = activeProject.value
        val threshold = thresholdPct ?: FdtCalculations.resolveAcceptanceThreshold(proj, layer)
        val (evalRes, manual) = FdtCalculations.evaluateSpotResult(compaction, threshold, result)
        val resolvedStd = FdtTestingStandard.fromRaw(testMethod)
        val spot = FdtTestSpot(
            spotPosition = proj?.spotPositionOptions?.firstOrNull() ?: "L",
            wetDensity = wetDensity,
            moistureContentPct = moisture,
            fieldDryDensity = dryDensity,
            compactionPct = compaction,
            result = evalRes.name,
            manualAssessed = manual
        )
        _entryForm.update { prev ->
            val next = prev.copy(
                layerReference = layer,
                soilType = layer,
                mdd = mdd?.toString() ?: prev.mdd,
                acceptanceThreshold = threshold?.toString() ?: prev.acceptanceThreshold,
                isAcceptanceThresholdCustom = thresholdPct != null,
                testingStandard = resolvedStd,
                testMethod = resolvedStd.code,
                spots = listOf(spot)
            )
            next.copy(validationErrors = computeValidation(next))
        }
    }

    fun applySiteCalcToSpot(
        wetDensity: Double,
        moisture: Double?,
        dryDensity: Double?,
        mdd: Double?,
        compaction: Double?,
        layer: String,
        result: FdtResult
    ) {
        val threshold = _entryForm.value.acceptanceThreshold.trim().toDoubleOrNull()
            ?: FdtCalculations.resolveAcceptanceThreshold(activeProject.value, layer)
        val (evalRes, manual) = FdtCalculations.evaluateSpotResult(compaction, threshold, result)
        _entryForm.update { prev ->
            val targetIdx = prev.spots.indexOfFirst {
                it.wetDensity == null && it.fieldDryDensity == null
            }.takeIf { it >= 0 } ?: 0
            val updatedSpots = prev.spots.mapIndexed { idx, spot ->
                if (idx != targetIdx) spot
                else spot.copy(
                    wetDensity = wetDensity,
                    moistureContentPct = moisture ?: spot.moistureContentPct,
                    fieldDryDensity = dryDensity ?: spot.fieldDryDensity,
                    compactionPct = compaction ?: spot.compactionPct,
                    result = evalRes.name,
                    manualAssessed = manual
                )
            }
            val next = prev.copy(
                layerReference = layer,
                mdd = if (mdd != null) mdd.toString() else prev.mdd,
                spots = updatedSpots
            )
            next.copy(validationErrors = computeValidation(next))
        }
        _statusBanner.value = "Applied calculated Wet Density (${FdtCalculations.formatNumber(wetDensity, 3)} g/cc) to Spot."
    }

    fun removeSitePhoto(photoId: String) {
        _entryForm.update { state ->
            state.copy(sitePhotos = state.sitePhotos.filterNot { it.photoId == photoId })
        }
    }

    fun updateSitePhotoCaption(photoId: String, caption: String) {
        _entryForm.update { state ->
            state.copy(
                sitePhotos = state.sitePhotos.map { photo ->
                    if (photo.photoId == photoId) photo.copy(caption = caption.take(200)) else photo
                }
            )
        }
    }

    fun addTestSpot() {
        val proj = activeProject.value
        val form = _entryForm.value
        val nextNum = form.spots.size + 1
        val defaultPos = proj?.spotPositionOptions?.getOrNull(
            form.spots.size % (proj.spotPositionOptions.size.coerceAtLeast(1))
        ) ?: "CL"
        _entryForm.update { state ->
            val effectiveZone = if (state.groupingType.equals("Zone", true) && state.zone.isBlank()) state.packageName else state.zone
            val effectiveSheet = if (state.groupingType.equals("Sheet", true) && state.sheetNo.isBlank()) state.packageName else state.sheetNo
            state.copy(
                spots = state.spots + FdtTestSpot(
                    spotPosition = defaultPos,
                    zone = effectiveZone,
                    sheetNo = effectiveSheet,
                    trenchNo = state.trenchNo,
                    testNo = nextNum
                )
            )
        }
    }

    fun removeTestSpot(spotId: String) {
        _entryForm.update { state ->
            if (state.spots.size <= 1) state
            else state.copy(spots = state.spots.filterNot { it.spotId == spotId })
        }
    }

    fun updateSpot(
        spotId: String,
        chainage: String? = null,
        position: String? = null,
        mddOverrideStr: String? = null,
        omcOverrideStr: String? = null,
        wetDensityStr: String? = null,
        moistureContentStr: String? = null,
        sandWeightStr: String? = null,
        fddStr: String? = null,
        compactionStr: String? = null,
        manualResult: FdtResult? = null,
        remarks: String? = null,
        zone: String? = null,
        sheetNo: String? = null,
        trenchNo: String? = null
    ) {
        val form = _entryForm.value
        val threshold = form.acceptanceThreshold.trim().toDoubleOrNull()
        val parentMdd = form.mdd.toDoubleOrNull()

        _entryForm.update { state ->
            val updatedSpots = state.spots.map { spot ->
                if (spot.spotId != spotId) spot
                else {
                    val newMdd = if (mddOverrideStr != null) FdtCalculations.validPositiveDoubleOrNull(mddOverrideStr.toDoubleOrNull()) else FdtCalculations.validPositiveDoubleOrNull(spot.mddOverride)
                    val newOmc = if (omcOverrideStr != null) omcOverrideStr.toDoubleOrNull() else spot.omcOverride
                    val newWet = if (wetDensityStr != null) FdtCalculations.validPositiveDoubleOrNull(wetDensityStr.toDoubleOrNull()) else FdtCalculations.validPositiveDoubleOrNull(spot.wetDensity)
                    val newMoisture = if (moistureContentStr != null) moistureContentStr.toDoubleOrNull() else spot.moistureContentPct
                    val newSandWt = if (sandWeightStr != null) FdtCalculations.validPositiveDoubleOrNull(sandWeightStr.toDoubleOrNull()) else FdtCalculations.validPositiveDoubleOrNull(spot.sandWeightGrams)

                    val wetOrMoistureEdited = wetDensityStr != null || moistureContentStr != null
                    val autoFdd = if (wetOrMoistureEdited) {
                        FdtCalculations.calculateDryDensity(newWet, newMoisture)
                    } else null

                    val newFdd = when {
                        fddStr != null -> FdtCalculations.validPositiveDoubleOrNull(fddStr.toDoubleOrNull())
                        autoFdd != null -> autoFdd
                        wetOrMoistureEdited && (newWet == null || newMoisture == null) -> null
                        else -> FdtCalculations.validPositiveDoubleOrNull(spot.fieldDryDensity)
                    }
                    val effectiveMdd = newMdd ?: FdtCalculations.validPositiveDoubleOrNull(parentMdd)

                    val newComp = when {
                        compactionStr != null -> FdtCalculations.validPositiveDoubleOrNull(compactionStr.toDoubleOrNull())
                        fddStr != null || mddOverrideStr != null || wetOrMoistureEdited -> {
                            FdtCalculations.calculateCompactionPct(newFdd, effectiveMdd)
                                ?: if (newFdd == null && spot.fieldDryDensity != null) null else FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
                        }
                        else -> FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
                    }

                    val manualHint = manualResult ?: if (spot.manualAssessed) spot.resultEnum else FdtResult.PENDING
                    val (evalRes, isManual) = FdtCalculations.evaluateSpotResult(
                        compactionPct = newComp,
                        acceptanceThreshold = threshold,
                        manualSelection = manualHint
                    )

                    spot.copy(
                        spotChainage = chainage ?: spot.spotChainage,
                        spotPosition = position ?: spot.spotPosition,
                        mddOverride = newMdd,
                        omcOverride = newOmc,
                        wetDensity = newWet,
                        moistureContentPct = newMoisture,
                        sandWeightGrams = newSandWt,
                        fieldDryDensity = newFdd,
                        compactionPct = newComp,
                        result = evalRes.name,
                        manualAssessed = isManual,
                        remarks = remarks ?: spot.remarks,
                        zone = zone ?: spot.zone,
                        sheetNo = sheetNo ?: spot.sheetNo,
                        trenchNo = trenchNo ?: spot.trenchNo
                    )
                }
            }
            val updatedState = state.copy(spots = updatedSpots)
            updatedState.copy(validationErrors = computeValidation(updatedState))
        }
    }

    fun saveEntry(targetStatus: FdtStatus, addAnother: Boolean, onSaved: () -> Unit) {
        val form = _entryForm.value
        val requireCompletedMeasurements = targetStatus != FdtStatus.DRAFT
        val validation = computeValidation(form, requireCompleted = requireCompletedMeasurements)
        if (!validation.isValid) {
            _entryForm.update {
                it.copy(
                    validationErrors = validation,
                    showValidationErrors = true
                )
            }
            _statusBanner.value = validation.firstErrorSummary()
                ?: "Please fix highlighted engineering validation errors."
            return
        }

        val allExisting = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()

        viewModelScope.launch {
            _entryForm.update { it.copy(isSaving = true) }
            var proj = activeProject.value
            if (proj == null) {
                val cleanProjectName = form.projectName.trim()
                val newProj = FdtProject(
                    ownerUid = currentUserId,
                    memberUids = listOf(currentUserId),
                    memberRoles = mapOf(currentUserId to ProjectRole.Administrator.name),
                    projectName = cleanProjectName,
                    contractNumber = "CON-FDT-01",
                    refPrefix = "FDT-",
                    nextRefSequence = 1L,
                    defaultAcceptanceCriteria = 95.0
                )
                val createProjRes = repository.createProject(newProj)
                val createdId = createProjRes.getOrElse { err ->
                    _entryForm.update { it.copy(isSaving = false) }
                    _statusBanner.value = err.localizedMessage ?: "Failed to create project."
                    return@launch
                }
                selectProject(createdId)
                proj = newProj.copy(id = createdId)
            }

            val threshold = form.acceptanceThreshold.trim().toDoubleOrNull()
            val hasCriteria = threshold != null
            val reqCount = form.requiredTests.toIntOrNull()?.coerceIn(1, 100) ?: 1

            val defaultZone = form.zone.trim().ifBlank {
                if (form.groupingType.equals("Zone", true)) form.packageName.trim() else ""
            }
            val defaultSheet = form.sheetNo.trim().ifBlank {
                if (form.groupingType.equals("Sheet", true)) form.packageName.trim() else ""
            }

            // Re-evaluate all spots against editable acceptance threshold via DensityCalculator
            val parentMddClean = FdtCalculations.validPositiveDoubleOrNull(form.mdd.toDoubleOrNull())
            val evaluatedSpots = form.spots.mapIndexed { idx, s ->
                val eval = DensityCalculator.evaluateSpot(s, parentMddClean, threshold)
                val manualHint = if (s.manualAssessed) s.resultEnum else FdtResult.PENDING
                val (res, manual) = FdtCalculations.evaluateSpotResult(eval.compactionPct, threshold, manualHint)
                s.copy(
                    fieldDryDensity = eval.fieldDryDensity ?: FdtCalculations.validPositiveDoubleOrNull(s.fieldDryDensity),
                    compactionPct = eval.compactionPct,
                    result = res.name,
                    manualAssessed = manual,
                    zone = s.zone.ifBlank { defaultZone },
                    sheetNo = s.sheetNo.ifBlank { defaultSheet },
                    trenchNo = s.trenchNo.ifBlank { form.trenchNo.trim() },
                    testNo = s.testNo ?: (idx + 1)
                )
            }

            val existingRec = form.editingRecordId?.let { id -> allExisting.firstOrNull { it.id == id } }
            val overall = FdtCalculations.evaluateOverallResult(
                spots = evaluatedSpots,
                requiredTests = reqCount,
                status = targetStatus,
                hasConfiguredCriteria = hasCriteria
            )

            val matLabelSource = form.soilType.trim().ifBlank { form.layerReference.trim() }
            val matAssignment = if (form.editingRecordId == null) {
                FdtCalculations.computeNextMaterialSerial(proj, allExisting, matLabelSource)
            } else null
            val resolvedMaterialSerialNumber = existingRec?.materialSerialNumber
                ?: form.materialSerialNumber
                ?: matAssignment?.nextNumber
            val resolvedMaterialSerialLabel = existingRec?.materialSerialLabel?.takeIf { it.isNotBlank() }
                ?: form.materialSerialLabel.trim().takeIf { it.isNotBlank() }
                ?: matAssignment?.formattedLabel
            val updatedMaterialCounters = if (form.editingRecordId == null && matAssignment != null) {
                proj.materialSerialCounters.toMutableMap().apply {
                    val prevMax = this[matAssignment.categoryKey] ?: 0L
                    this[matAssignment.categoryKey] = maxOf(prevMax, matAssignment.nextNumber)
                }
            } else null

            val record = FdtRecord(
                id = form.editingRecordId.orEmpty(),
                projectId = proj.id,
                serialNumber = existingRec?.serialNumber ?: 1L,
                materialSerialNumber = resolvedMaterialSerialNumber,
                materialSerialLabel = resolvedMaterialSerialLabel,
                qualityTestReportRef = form.qualityTestReportRef.trim().ifBlank { null },
                testingDate = form.testingDate.ifBlank { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) },
                wirNumber = form.wirNumber.ifBlank { null },
                senderRefNumber = form.senderRefNumber.trim(),
                packageName = form.packageName.ifBlank { null },
                roadStructure = form.roadStructure.ifBlank { null },
                chainageFrom = form.chainageFrom.ifBlank { null },
                chainageTo = form.chainageTo.ifBlank { null },
                locationDisplay = form.testLocation.trim().ifBlank { null },
                side = form.side.ifBlank { null },
                requiredTests = reqCount.toLong(),
                totalTestsDone = evaluatedSpots.size.toLong(),
                layerRefNo = form.layerRefNo.ifBlank { null },
                layerReference = form.layerReference.ifBlank { null },
                soilType = form.soilType.trim().ifBlank { null },
                layerThicknessMm = form.layerThicknessMm.toDoubleOrNull(),
                mdd = form.mdd.toDoubleOrNull(),
                omc = form.omc.toDoubleOrNull(),
                acceptanceThreshold = threshold,
                hasConfiguredCriteria = hasCriteria,
                overallResult = overall.name,
                testCategory = form.testCategory.name,
                status = targetStatus.name,
                parentFdtId = form.parentFdtId,
                parentFdtRef = form.parentFdtRef,
                retestCount = existingRec?.retestCount ?: 0L,
                correctiveAction = form.correctiveAction.ifBlank { null },
                remarks = form.remarks.ifBlank { null },
                spots = evaluatedSpots,
                sitePhotos = form.sitePhotos,
                importBatchId = existingRec?.importBatchId,
                sourceFileName = existingRec?.sourceFileName,
                labReportNumber = form.labReportNumber,
                labReportStatus = form.labReportStatus,
                labReportDate = form.labReportDate,
                labFieldDensity = form.labFieldDensity,
                labCompactionPct = form.labCompactionPct,
                labReportNotes = form.labReportNotes,
                fdtReportNumber = form.fdtReportNumber.trim().ifBlank { null },
                laboratoryName = form.laboratoryName.trim().ifBlank { null },
                testMethod = form.testingStandard.code,
                consultantApprovalStatus = existingRec?.consultantApprovalStatus ?: ConsultantApprovalStatus.PENDING.name,
                consultantApprovedBy = existingRec?.consultantApprovedBy,
                consultantApprovedDate = existingRec?.consultantApprovedDate,
                consultantApprovalRemarks = existingRec?.consultantApprovalRemarks,
                softCopyReceived = existingRec?.softCopyReceived ?: false,
                softCopyReceivedDate = existingRec?.softCopyReceivedDate,
                softCopyFileName = existingRec?.softCopyFileName,
                softCopyAttachmentId = existingRec?.softCopyAttachmentId,
                originalHardCopyStatus = existingRec?.originalHardCopyStatus ?: OriginalHardCopyStatus.PENDING.name,
                originalReceivedDate = existingRec?.originalReceivedDate,
                originalReceivedTimestamp = existingRec?.originalReceivedTimestamp,
                originalReceivedBy = existingRec?.originalReceivedBy,
                originalReceivedByUid = existingRec?.originalReceivedByUid,
                originalScanFileName = existingRec?.originalScanFileName,
                originalScanAttachmentId = existingRec?.originalScanAttachmentId,
                originalVerificationStatus = existingRec?.originalVerificationStatus ?: OriginalVerificationStatus.NOT_APPLICABLE.name,
                originalVerifiedBy = existingRec?.originalVerifiedBy,
                originalVerifiedDate = existingRec?.originalVerifiedDate,
                docControlStatus = existingRec?.docControlStatus ?: DocumentControlStatus.MISSING_SOFT_COPY.name,
                docControllerRemarks = existingRec?.docControllerRemarks
            )

            val bumpSeq = if (form.editingRecordId == null && !form.isManualRefOverride) {
                proj.nextRefSequence + 1L
            } else null

            val result = if (form.editingRecordId == null &&
                form.testCategory == FdtTestCategory.RETEST &&
                !form.parentFdtId.isNullOrBlank()
            ) {
                val orig = allExisting.firstOrNull { it.id == form.parentFdtId }
                if (orig != null) {
                    repository.createRetest(proj, orig, record, allExisting, userDisplayName, bumpSeq, updatedMaterialCounters)
                } else {
                    repository.saveFdtRecord(proj, record, allExisting, userDisplayName, bumpSeq, updatedMaterialCounters)
                }
            } else {
                repository.saveFdtRecord(proj, record, allExisting, userDisplayName, bumpSeq, updatedMaterialCounters)
            }
            _entryForm.update { it.copy(isSaving = false) }

            result.onSuccess { savedId ->
                val savedRecord = record.copy(id = savedId.ifBlank { record.id })
                val serialNote = savedRecord.materialSerialLabel?.let { " [$it]" }.orEmpty()
                _statusBanner.value = "Saved ${savedRecord.senderRefNumber}$serialNote (${overall.label})."
                if (popupNotificationsEnabled.value) {
                    _activePopupNotification.value = AppPopupNotification(
                        title = "FDT ${savedRecord.senderRefNumber}$serialNote Saved",
                        body = "${savedRecord.resolvedSoilType()} at ${savedRecord.resolvedLocation()} • Result: ${overall.label}",
                        category = "FDT_SAVED",
                        linkedFdtRef = savedRecord.senderRefNumber
                    )
                }
                if (addAnother) {
                    prepareNewEntry(form.testCategory, promptRequestScan = false)
                } else if (targetStatus != FdtStatus.DRAFT &&
                    savedRecord.labReportStatusEnum == LabReportStatus.PENDING &&
                    savedRecord.labReportNumber.isNullOrBlank()
                ) {
                    _entryForm.update {
                        it.copy(
                            editingRecordId = savedRecord.id,
                            isManualRefOverride = true
                        )
                    }
                    _pendingLabReportUploadPrompt.value = savedRecord
                } else {
                    onSaved()
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save FDT record."
            }
        }
    }

    fun dismissLabReportUploadPrompt() {
        _pendingLabReportUploadPrompt.value = null
    }

    fun applyPreviousRecordReference(prev: FdtRecord) {
        val proj = activeProject.value
        val prevSoil = prev.soilType?.takeIf { it.isNotBlank() }
            ?: prev.layerReference?.takeIf { it.isNotBlank() }
        val prevLayer = prev.layerReference?.takeIf { it.isNotBlank() } ?: prevSoil
        val prevThreshold = prev.acceptanceThreshold
            ?: FdtCalculations.resolveAcceptanceThreshold(proj, prevLayer)

        _entryForm.update { state ->
            val nextMddStr = prev.mdd?.toString() ?: state.mdd
            val nextOmcStr = prev.omc?.toString() ?: state.omc
            val nextThreshStr = prevThreshold?.toString() ?: state.acceptanceThreshold
            val threshold = nextThreshStr.toDoubleOrNull()
            val parentMdd = FdtCalculations.validPositiveDoubleOrNull(nextMddStr.toDoubleOrNull())
            val updatedSpots = state.spots.map { spot ->
                val effMdd = FdtCalculations.validPositiveDoubleOrNull(spot.mddOverride) ?: parentMdd
                val cleanFdd = FdtCalculations.validPositiveDoubleOrNull(spot.fieldDryDensity)
                val comp = FdtCalculations.validPositiveDoubleOrNull(spot.compactionPct)
                    ?: FdtCalculations.calculateCompactionPct(cleanFdd, effMdd)
                val manualHint = if (spot.manualAssessed) spot.resultEnum else FdtResult.PENDING
                val (res, manual) = FdtCalculations.evaluateSpotResult(comp, threshold, manualHint)
                spot.copy(fieldDryDensity = cleanFdd, compactionPct = comp, result = res.name, manualAssessed = manual)
            }
            val next = state.copy(
                packageName = prev.packageName?.takeIf { it.isNotBlank() } ?: state.packageName,
                roadStructure = prev.roadStructure?.takeIf { it.isNotBlank() } ?: state.roadStructure,
                layerReference = prevLayer ?: state.layerReference,
                soilType = prevSoil ?: state.soilType,
                layerThicknessMm = prev.layerThicknessMm?.toInt()?.toString() ?: state.layerThicknessMm,
                mdd = nextMddStr,
                omc = nextOmcStr,
                acceptanceThreshold = nextThreshStr,
                isAcceptanceThresholdCustom = prev.acceptanceThreshold != null || state.isAcceptanceThresholdCustom,
                spots = updatedSpots
            )
            next.copy(validationErrors = computeValidation(next))
        }
        _statusBanner.value = "Applied Soil Type, MDD/OMC & Criteria reference from ${prev.senderRefNumber}."
    }

    fun updateCorrectiveAction(record: FdtRecord, action: String, remarks: String) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            val res = repository.updateCorrectiveAction(proj, record, action, remarks, userDisplayName)
            res.onSuccess { _statusBanner.value = "Corrective action updated for ${record.senderRefNumber}." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Update failed." }
        }
    }

    fun requestCorrectiveActionAdvice(record: FdtRecord) {
        val proj = activeProject.value
        val allRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val specSummary = activeProjectSpecSummary.value
        val targetKey = record.id.ifBlank { record.senderRefNumber }
        _correctiveActionAiState.value = CorrectiveActionAiUiState.Loading(targetKey)
        viewModelScope.launch {
            val res = aiRepository.draftCorrectiveActionAdvice(
                project = proj,
                record = record,
                allRecords = allRecords,
                specSummary = specSummary
            )
            res.onSuccess { advice ->
                _correctiveActionAiState.value = CorrectiveActionAiUiState.Success(targetKey, advice)
            }.onFailure { err ->
                _correctiveActionAiState.value = CorrectiveActionAiUiState.Error(
                    recordId = targetKey,
                    message = err.localizedMessage ?: "Failed to draft AI corrective action."
                )
            }
        }
    }

    fun clearCorrectiveActionAdvice() {
        _correctiveActionAiState.value = CorrectiveActionAiUiState.Idle
    }

    fun softDeleteRecord(record: FdtRecord, reason: String) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            val res = repository.softDeleteFdtRecord(proj, record, reason, userDisplayName)
            res.onSuccess { _statusBanner.value = "${record.senderRefNumber} archived." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Archive failed." }
        }
    }

    fun attachNoteOrSketchToRecord(
        record: FdtRecord,
        dataUri: String,
        caption: String,
        attachmentKind: AttachmentKind,
        fileName: String = "",
        mimeType: String = ""
    ) {
        val proj = activeProject.value ?: return
        if (dataUri.isBlank()) return
        if (record.sitePhotos.size >= 20) {
            _statusBanner.value = "Maximum 20 attachments reached for ${record.senderRefNumber}."
            return
        }
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val cleanCaption = caption.trim().ifBlank { attachmentKind.badgeLabel }
        val resolvedMime = mimeType.ifBlank {
            if (dataUri.startsWith("data:application/pdf", ignoreCase = true)) "application/pdf" else "image/jpeg"
        }
        val attachment = SitePhotoAttachment(
            photoId = "att_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            dataUri = dataUri,
            caption = cleanCaption,
            attachmentType = attachmentKind.name,
            capturedByUid = currentUserId,
            capturedByName = userDisplayName,
            capturedAtDisplay = timestamp,
            fileName = fileName,
            mimeType = resolvedMime
        )
        val updatedList = record.sitePhotos + attachment
        viewModelScope.launch {
            val res = repository.updateRecordAttachments(
                project = proj,
                record = record,
                attachments = updatedList,
                actionNote = "${attachmentKind.label}: $cleanCaption",
                actorName = userDisplayName
            )
            res.onSuccess {
                _statusBanner.value = "Attached ${attachmentKind.badgeLabel} to ${record.senderRefNumber}."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to attach ${attachmentKind.badgeLabel}."
            }
        }
    }

    fun removeAttachmentFromRecord(record: FdtRecord, photoId: String) {
        val proj = activeProject.value ?: return
        val target = record.sitePhotos.firstOrNull { it.photoId == photoId }
        val isProtectedDoc = target != null && (
            target.attachmentKindEnum == AttachmentKind.LAB_REPORT ||
                target.attachmentKindEnum == AttachmentKind.ORIGINAL_LAB_SCAN
            )
        if (isProtectedDoc && !proj.roleFor(currentUserId).canDeleteProtectedDocs) {
            _statusBanner.value = "Protected laboratory documents can only be deleted by an Administrator."
            return
        }
        val updatedList = record.sitePhotos.filterNot { it.photoId == photoId }
        viewModelScope.launch {
            val res = repository.updateRecordAttachments(
                project = proj,
                record = record,
                attachments = updatedList,
                actionNote = "Removed attachment $photoId",
                actorName = userDisplayName
            )
            res.onSuccess {
                _statusBanner.value = "Removed attachment from ${record.senderRefNumber}."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to remove attachment."
            }
        }
    }

    // --- Historical Import & WIR Scanner ---

    fun startTabularImport(context: Context, uri: Uri) {
        val proj = activeProject.value ?: return
        val existing = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _importState.value = ImportWizardState(isLoading = true)
            val parsed = ImportExportManager.parseTabularFile(context, uri)
            parsed.onSuccess { sheet ->
                val mapping = ImportExportManager.inferColumnMapping(sheet.headers)
                val summary = ImportExportManager.buildImportPreview(sheet, mapping, proj, existing)
                _importState.value = ImportWizardState(
                    isLoading = false,
                    sheetData = sheet,
                    mapping = mapping,
                    previewItems = summary.items,
                    skippedBlankRows = summary.skippedBlankRows,
                    sourceFileName = sheet.fileName,
                    sourceFileType = sheet.fileType
                )
            }.onFailure { err ->
                _importState.value = ImportWizardState(
                    isLoading = false,
                    error = err.localizedMessage ?: "Could not parse file."
                )
            }
        }
    }

    fun updateImportMapping(newMapping: ColumnMapping) {
        val sheet = _importState.value.sheetData ?: return
        val proj = activeProject.value ?: return
        val existing = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val summary = ImportExportManager.buildImportPreview(sheet, newMapping, proj, existing)
        _importState.update {
            it.copy(
                mapping = newMapping,
                previewItems = summary.items,
                skippedBlankRows = summary.skippedBlankRows
            )
        }
    }

    fun startPdfOrImageImport(context: Context, uri: Uri, mimeType: String) {
        val proj = activeProject.value ?: return
        val existing = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val fileName = ImportExportManager.resolveFileName(context, uri)
        viewModelScope.launch {
            _importState.value = ImportWizardState(
                isLoading = true,
                sourceFileName = fileName,
                sourceFileType = if (mimeType.contains("pdf", true)) "PDF" else "IMAGE"
            )
            val res = aiRepository.extractFdtFromPdfOrImage(context, uri, mimeType, proj)
            res.onSuccess { batch ->
                val existingRefs = existing.map { it.senderRefNumber.lowercase() }.toSet()
                val items = batch.records.mapIndexed { idx, rec ->
                    val missing = mutableListOf<String>()
                    if (rec.testingDate.isBlank() || rec.testingDate == "Unknown") missing.add("Date")
                    if (rec.spots.isEmpty()) missing.add("Spots")
                    val dup = existingRefs.contains(rec.senderRefNumber.lowercase())
                    ImportPreviewItem(
                        previewId = "ai_$idx",
                        record = rec,
                        isDuplicateRef = dup,
                        missingFields = missing,
                        includeInImport = !dup
                    )
                }
                _importState.update {
                    it.copy(
                        isLoading = false,
                        previewItems = items,
                        skippedBlankRows = batch.skippedBlankCount,
                        aiNotes = batch.notes
                    )
                }
            }.onFailure { err ->
                _importState.update {
                    it.copy(isLoading = false, error = err.localizedMessage ?: "PDF extraction failed.")
                }
            }
        }
    }

    fun toggleImportItem(previewId: String) {
        _importState.update { state ->
            state.copy(
                previewItems = state.previewItems.map { item ->
                    if (item.previewId == previewId) item.copy(includeInImport = !item.includeInImport)
                    else item
                }
            )
        }
    }

    fun updatePreviewItemRefAndDate(previewId: String, newRef: String, newDate: String) {
        val existing = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val existingRefs = existing.map { it.senderRefNumber.lowercase() }.toSet()
        _importState.update { state ->
            state.copy(
                previewItems = state.previewItems.map { item ->
                    if (item.previewId != previewId) item
                    else {
                        val updatedRec = item.record.copy(
                            senderRefNumber = newRef.trim(),
                            testingDate = newDate.trim()
                        )
                        val missing = mutableListOf<String>()
                        if (updatedRec.testingDate.isBlank()) missing.add("Date")
                        if (updatedRec.senderRefNumber.isBlank()) missing.add("Ref")
                        item.copy(
                            record = updatedRec,
                            isDuplicateRef = existingRefs.contains(updatedRec.senderRefNumber.lowercase()),
                            missingFields = missing
                        )
                    }
                }
            )
        }
    }

    fun confirmImport() {
        val proj = activeProject.value ?: return
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val state = _importState.value
        val selectedRaw = state.previewItems.filter { it.includeInImport && !it.isDuplicateRef }.map { it.record }
        val dupCount = state.previewItems.count { it.isDuplicateRef }
        val flagged = state.previewItems.count { it.missingFields.isNotEmpty() }

        val counters = proj.materialSerialCounters.toMutableMap()
        existingRecords.filter { !it.archived }.forEach { rec ->
            val (key, _) = FdtCalculations.materialCategoryKeyAndPrefix(rec.layerReference ?: rec.soilType)
            val existingNum = rec.materialSerialNumber ?: rec.materialSerialLabel?.substringAfterLast('-', "")?.toLongOrNull() ?: 0L
            counters[key] = maxOf(counters[key] ?: 0L, existingNum)
        }
        val enrichedSelected = selectedRaw.map { rec ->
            val (key, prefix) = FdtCalculations.materialCategoryKeyAndPrefix(rec.layerReference ?: rec.soilType)
            val nextMatNum = (counters[key] ?: 0L) + 1L
            counters[key] = nextMatNum
            val matLabel = rec.materialSerialLabel?.takeIf { it.isNotBlank() }
                ?: "$prefix-${nextMatNum.toString().padStart(3, '0')}"
            rec.copy(
                materialSerialNumber = rec.materialSerialNumber ?: nextMatNum,
                materialSerialLabel = matLabel
            )
        }

        val maxImportedRefNum = enrichedSelected.mapNotNull { rec ->
            Regex("(\\d+)").findAll(rec.senderRefNumber).lastOrNull()?.value?.toLongOrNull()
        }.maxOrNull() ?: 0L
        val nextProjectSeq = maxOf(proj.nextRefSequence, maxImportedRefNum + 1L, (existingRecords.size + enrichedSelected.size + 1).toLong())

        viewModelScope.launch {
            _importState.update { it.copy(isLoading = true) }
            val res = repository.commitHistoricalImport(
                project = proj,
                recordsToImport = enrichedSelected,
                fileName = state.sourceFileName.ifBlank { "import" },
                fileType = state.sourceFileType.ifBlank { "CSV" },
                totalRowsParsed = state.previewItems.size + state.skippedBlankRows,
                skippedBlankCount = state.skippedBlankRows,
                flaggedCount = flagged,
                duplicateCount = dupCount,
                actorName = userDisplayName,
                bumpSequenceTo = nextProjectSeq,
                updatedMaterialCounters = counters
            )
            res.onSuccess { count ->
                _importState.value = ImportWizardState()
                _statusBanner.value = "Merged $count FDT records safely without deleting existing data (skipped ${state.skippedBlankRows} blank, $dupCount duplicate)."
            }.onFailure { err ->
                _importState.update { it.copy(isLoading = false, error = err.localizedMessage) }
            }
        }
    }

    fun scanWirRegister(context: Context, uri: Uri, mimeType: String) {
        val proj = activeProject.value ?: return
        val fileName = ImportExportManager.resolveFileName(context, uri)
        viewModelScope.launch {
            _importState.update {
                it.copy(isLoading = true, sourceFileName = fileName, error = null)
            }
            val tabularFallback = if (fileName.endsWith(".csv", true) || fileName.endsWith(".xlsx", true)) {
                ImportExportManager.parseTabularFile(context, uri).getOrNull()?.let { sheet ->
                    (listOf(sheet.headers) + sheet.rows).joinToString("\n") { it.joinToString(" | ") }
                }
            } else null

            val scanRes = aiRepository.scanWirRegister(context, uri, mimeType, tabularFallback, proj)
            scanRes.onSuccess { entries ->
                _importState.update { it.copy(isLoading = false, scannedWirEntries = entries) }
                if (entries.isNotEmpty()) {
                    repository.saveScannedWirEntries(proj, entries, fileName, userDisplayName)
                    _statusBanner.value = "Scanned and saved ${entries.size} WIR register entries."
                } else {
                    _statusBanner.value = "No WIR entries detected in $fileName."
                }
            }.onFailure { err ->
                _importState.update { it.copy(isLoading = false, error = err.localizedMessage) }
            }
        }
    }

    fun prepareNewFdtFromWir(wir: WirEntry) {
        prepareNewEntry(FdtTestCategory.REGULAR, promptRequestScan = false)
        _entryForm.update {
            it.copy(
                wirNumber = wir.wirNumber,
                packageName = wir.packageName ?: it.packageName,
                roadStructure = wir.roadStructure ?: it.roadStructure,
                testLocation = wir.location.orEmpty(),
                chainageFrom = wir.location.orEmpty(),
                layerReference = wir.materialCategory,
                remarks = "From WIR ${wir.wirNumber} (${wir.materialCategory})"
            )
        }
    }

    // --- Project Specification Scanner ---

    fun scanProjectSpecification(context: Context, uri: Uri, mimeType: String) {
        val proj = activeProject.value ?: return
        val fileName = ImportExportManager.resolveFileName(context, uri)
        viewModelScope.launch {
            _specScanState.value = SpecScanUiState.Loading(fileName)
            val res = aiRepository.scanProjectSpecification(context, uri, mimeType, proj)
            res.onSuccess { scanned ->
                _specScanState.value = SpecScanUiState.Preview(scanned)
            }.onFailure { err ->
                _specScanState.value = SpecScanUiState.Error(
                    err.localizedMessage ?: "Failed to extract FDT criteria from specification."
                )
            }
        }
    }

    fun applyScannedSpecification(spec: ScannedProjectSpecification) {
        val proj = activeProject.value ?: return
        val updatedProject = mergeSpecificationIntoProject(proj, spec)
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateProject(updatedProject, userDisplayName)
            _isBusy.value = false
            res.onSuccess {
                prefs.saveProjectSpecSummary(proj.id, formatSpecSummary(spec))
                _specScanState.value = SpecScanUiState.Idle
                _statusBanner.value = "Applied FDT criteria from ${spec.sourceFileName} (${spec.layerCriteria.size} layer rule(s))."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save scanned specification."
            }
        }
    }

    fun clearSpecScanState() {
        _specScanState.value = SpecScanUiState.Idle
    }

    // --- Laboratory Reports AI Scanner & Tracking (Module 5) ---

    fun scanLabReport(
        context: Context,
        uri: Uri? = null,
        mimeType: String? = null,
        capturedPhotoDataUri: String? = null,
        targetRecordId: String? = null
    ) {
        val proj = activeProject.value
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val label = when {
            uri != null -> ImportExportManager.resolveFileName(context, uri)
            else -> "Captured Lab Report"
        }
        val isPdf = mimeType?.contains("pdf", ignoreCase = true) == true ||
            label.endsWith(".pdf", ignoreCase = true)
        viewModelScope.launch {
            _labScanState.value = LabScanUiState.Loading(label)
            val previewDataUri = capturedPhotoDataUri ?: when {
                uri != null && isPdf -> SitePhotoUtils.renderPdfFirstPageToDataUri(
                    context = context,
                    uri = uri,
                    enhanceContrast = true
                )
                uri != null && mimeType?.startsWith("image/") == true -> SitePhotoUtils.compressUriToDataUri(
                    context = context,
                    uri = uri,
                    kind = AttachmentKind.LAB_REPORT,
                    enhanceContrast = true
                )
                else -> null
            }

            val res = aiRepository.scanLabReport(
                context = context,
                project = proj,
                uri = uri,
                mimeType = mimeType,
                capturedPhotoDataUri = capturedPhotoDataUri
            )
            res.onSuccess { report ->
                val matched = existingRecords.firstOrNull { rec ->
                    (!report.wirNumber.isNullOrBlank() &&
                        rec.wirNumber?.trim()?.equals(report.wirNumber.trim(), ignoreCase = true) == true) ||
                        (!report.senderRefNumber.isNullOrBlank() &&
                            rec.senderRefNumber.trim().equals(report.senderRefNumber.trim(), ignoreCase = true))
                }
                _labScanState.value = LabScanUiState.Preview(
                    report = report.copy(sourceFileName = label),
                    previewDataUri = previewDataUri,
                    matchedRecordId = targetRecordId ?: matched?.id,
                    sourceFileName = label
                )
            }.onFailure { err ->
                _labScanState.value = LabScanUiState.Error(
                    err.localizedMessage ?: "Failed to extract laboratory report."
                )
            }
        }
    }

    fun clearLabScanState() {
        _labScanState.value = LabScanUiState.Idle
    }

    fun saveScannedLabReportToRecord(
        targetRecord: FdtRecord,
        reportNumber: String?,
        status: LabReportStatus,
        reportDate: String?,
        fieldDensity: Double?,
        compactionPct: Double?,
        notes: String?,
        attachedDataUri: String?,
        mdd: Double? = null,
        omc: Double? = null,
        wetDensity: Double? = null,
        moistureContentPct: Double? = null,
        applyToRegister: Boolean = true,
        onSavedDone: (() -> Unit)? = null
    ) {
        val proj = activeProject.value ?: return
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val attachment = attachedDataUri?.takeIf { it.isNotBlank() }?.let { uriStr ->
            SitePhotoAttachment(
                photoId = "lab_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                dataUri = uriStr,
                caption = reportNumber?.takeIf { it.isNotBlank() }?.let { "Lab Report $it" } ?: "Laboratory Test Report",
                attachmentType = AttachmentKind.LAB_REPORT.name,
                capturedByUid = currentUserId,
                capturedByName = userDisplayName,
                capturedAtDisplay = timestamp
            )
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateLabReport(
                project = proj,
                record = targetRecord,
                labReportNumber = reportNumber?.trim()?.ifBlank { null },
                labReportStatus = status,
                labReportDate = reportDate?.trim()?.ifBlank { null },
                labFieldDensity = fieldDensity,
                labCompactionPct = compactionPct,
                labReportNotes = notes?.trim()?.ifBlank { null },
                attachedReport = attachment,
                actorName = userDisplayName,
                mdd = mdd,
                omc = omc,
                wetDensity = wetDensity,
                moistureContentPct = moistureContentPct,
                applyToRegister = applyToRegister
            )
            _isBusy.value = false
            res.onSuccess {
                _labScanState.value = LabScanUiState.Idle
                _pendingLabReportUploadPrompt.value = null
                if (_entryForm.value.editingRecordId == targetRecord.id) {
                    val merged = FdtCalculations.applyLabReportToRecord(
                        project = proj,
                        record = targetRecord,
                        labReportNumber = reportNumber,
                        labReportStatus = status,
                        labReportDate = reportDate,
                        labFieldDensity = fieldDensity,
                        labCompactionPct = compactionPct,
                        labReportNotes = notes,
                        mdd = mdd,
                        omc = omc,
                        wetDensity = wetDensity,
                        moistureContentPct = moistureContentPct,
                        applyToRegister = applyToRegister
                    )
                    _entryForm.update { state ->
                        val updatedPhotos = if (attachment != null) (state.sitePhotos + attachment).takeLast(20) else state.sitePhotos
                        val next = state.copy(
                            mdd = merged.mdd?.toString() ?: state.mdd,
                            omc = merged.omc?.toString() ?: state.omc,
                            spots = merged.spots,
                            sitePhotos = updatedPhotos,
                            labReportNumber = merged.labReportNumber,
                            labReportStatus = merged.labReportStatus,
                            labReportDate = merged.labReportDate,
                            labFieldDensity = merged.labFieldDensity,
                            labCompactionPct = merged.labCompactionPct,
                            labReportNotes = merged.labReportNotes
                        )
                        next.copy(validationErrors = computeValidation(next))
                    }
                }
                _statusBanner.value = if (applyToRegister) {
                    "Lab report (${status.label}) collected into FDT Register for ${targetRecord.senderRefNumber}."
                } else {
                    "Lab report (${status.label}) linked to ${targetRecord.senderRefNumber}."
                }
                onSavedDone?.invoke()
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save lab report."
            }
        }
    }

    fun applyScannedLabReportToCurrentForm(
        reportNumber: String?,
        status: LabReportStatus,
        reportDate: String?,
        fieldDensity: Double?,
        compactionPct: Double?,
        notes: String?,
        attachedDataUri: String?,
        mdd: Double? = null,
        omc: Double? = null,
        wetDensity: Double? = null,
        moistureContentPct: Double? = null
    ) {
        val proj = activeProject.value
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val attachment = attachedDataUri?.takeIf { it.isNotBlank() }?.let { uriStr ->
            SitePhotoAttachment(
                photoId = "lab_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                dataUri = uriStr,
                caption = reportNumber?.takeIf { it.isNotBlank() }?.let { "Lab Report $it" } ?: "Laboratory Test Report",
                attachmentType = AttachmentKind.LAB_REPORT.name,
                capturedByUid = currentUserId,
                capturedByName = userDisplayName,
                capturedAtDisplay = timestamp
            )
        }
        _entryForm.update { state ->
            val currentRecord = FdtRecord(
                id = state.editingRecordId.orEmpty(),
                projectId = proj?.id.orEmpty(),
                senderRefNumber = state.senderRefNumber,
                testingDate = state.testingDate,
                layerReference = state.layerReference,
                soilType = state.soilType,
                mdd = state.mdd.toDoubleOrNull(),
                omc = state.omc.toDoubleOrNull(),
                acceptanceThreshold = state.acceptanceThreshold.toDoubleOrNull(),
                hasConfiguredCriteria = state.acceptanceThreshold.toDoubleOrNull() != null,
                requiredTests = state.requiredTests.toLongOrNull() ?: 1L,
                spots = state.spots
            )
            val merged = FdtCalculations.applyLabReportToRecord(
                project = proj,
                record = currentRecord,
                labReportNumber = reportNumber,
                labReportStatus = status,
                labReportDate = reportDate,
                labFieldDensity = fieldDensity,
                labCompactionPct = compactionPct,
                labReportNotes = notes,
                mdd = mdd,
                omc = omc,
                wetDensity = wetDensity,
                moistureContentPct = moistureContentPct,
                applyToRegister = true
            )
            val updatedPhotos = if (attachment != null && state.sitePhotos.size < 20) {
                state.sitePhotos + attachment
            } else state.sitePhotos
            val next = state.copy(
                mdd = merged.mdd?.toString() ?: state.mdd,
                omc = merged.omc?.toString() ?: state.omc,
                spots = merged.spots,
                sitePhotos = updatedPhotos,
                labReportNumber = merged.labReportNumber,
                labReportStatus = merged.labReportStatus,
                labReportDate = merged.labReportDate,
                labFieldDensity = merged.labFieldDensity,
                labCompactionPct = merged.labCompactionPct,
                labReportNotes = merged.labReportNotes
            )
            next.copy(validationErrors = computeValidation(next))
        }
        _labScanState.value = LabScanUiState.Idle
        _statusBanner.value = "Collected Lab PDF OCR values into FDT form."
    }

    fun updateLabReportQuickStatus(
        record: FdtRecord,
        status: LabReportStatus,
        notes: String? = record.labReportNotes
    ) {
        val proj = activeProject.value ?: return
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        viewModelScope.launch {
            val res = repository.updateLabReport(
                project = proj,
                record = record,
                labReportNumber = record.labReportNumber,
                labReportStatus = status,
                labReportDate = record.labReportDate ?: today,
                labFieldDensity = record.labFieldDensity,
                labCompactionPct = record.labCompactionPct,
                labReportNotes = notes,
                attachedReport = null,
                actorName = userDisplayName
            )
            res.onSuccess {
                _statusBanner.value = "${record.senderRefNumber} lab status updated to ${status.label}."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to update lab status."
            }
        }
    }

    // --- Soft Copy & Original Hard Copy Document Control Workflow ---

    fun uploadSoftCopyReport(
        record: FdtRecord,
        dataUri: String,
        fileName: String,
        mimeType: String,
        receivedDate: String? = null,
        labReportNumber: String? = record.labReportNumber,
        laboratoryName: String? = record.laboratoryName,
        remarks: String? = record.docControllerRemarks
    ) {
        val proj = activeProject.value ?: return
        if (!proj.roleFor(currentUserId).canUploadSoftCopy) {
            _statusBanner.value = "Your role (${proj.roleFor(currentUserId).displayName}) cannot upload soft copies."
            return
        }
        val cleanName = fileName.trim().ifBlank { "soft_copy_${record.senderRefNumber}.pdf" }
        val resolvedDate = receivedDate?.trim()?.takeIf { it.isNotBlank() }
            ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val attachment = SitePhotoAttachment(
            photoId = "soft_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            dataUri = dataUri,
            caption = "Soft Copy: $cleanName",
            attachmentType = AttachmentKind.LAB_REPORT.name,
            capturedByUid = currentUserId,
            capturedByName = userDisplayName,
            capturedAtDisplay = timestamp,
            fileName = cleanName,
            mimeType = mimeType.ifBlank { if (cleanName.endsWith(".pdf", true)) "application/pdf" else "image/jpeg" }
        )
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.uploadSoftCopyReport(
                project = proj,
                record = record,
                attachment = attachment,
                receivedDate = resolvedDate,
                labReportNumber = labReportNumber,
                laboratoryName = laboratoryName,
                remarks = remarks,
                actorName = userDisplayName
            )
            _isBusy.value = false
            res.onSuccess {
                _statusBanner.value = "Soft copy uploaded for ${record.senderRefNumber} — Status: SOFT COPY RECEIVED – ORIGINAL PENDING."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to upload soft copy."
            }
        }
    }

    fun receiveOriginalReport(
        record: FdtRecord,
        scanDataUri: String,
        scanFileName: String,
        scanMimeType: String,
        receivedByName: String,
        labReportNumber: String? = record.labReportNumber,
        laboratoryName: String? = record.laboratoryName,
        remarks: String? = record.docControllerRemarks
    ) {
        val proj = activeProject.value ?: return
        if (!proj.roleFor(currentUserId).canReceiveOriginalReport) {
            _statusBanner.value = "Your role (${proj.roleFor(currentUserId).displayName}) cannot confirm physical original receipt."
            return
        }
        if (scanDataUri.isBlank()) {
            _statusBanner.value = "Please upload a scan or photograph of the signed physical original report first."
            return
        }
        val cleanFile = scanFileName.trim().ifBlank { "original_scan_${record.senderRefNumber}.jpg" }
        val actorDisplay = receivedByName.trim().ifBlank { userDisplayName }
        val nowDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val nowTimestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val scanAttachment = SitePhotoAttachment(
            photoId = "orig_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            dataUri = scanDataUri,
            caption = "Original Signed Lab Scan: $cleanFile",
            attachmentType = AttachmentKind.ORIGINAL_LAB_SCAN.name,
            capturedByUid = currentUserId,
            capturedByName = actorDisplay,
            capturedAtDisplay = nowTimestamp.take(16),
            fileName = cleanFile,
            mimeType = scanMimeType.ifBlank { if (cleanFile.endsWith(".pdf", true)) "application/pdf" else "image/jpeg" }
        )
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.receiveOriginalReport(
                project = proj,
                record = record,
                scanAttachment = scanAttachment,
                receivedDate = nowDate,
                receivedTimestamp = nowTimestamp,
                receivedByName = actorDisplay,
                labReportNumber = labReportNumber,
                laboratoryName = laboratoryName,
                remarks = remarks
            )
            _isBusy.value = false
            res.onSuccess {
                _statusBanner.value = "Physical original recorded for ${record.senderRefNumber} — Status: ORIGINAL RECEIVED – SCANNED & RECORDED."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to record original report."
            }
        }
    }

    fun verifyOriginalReport(
        record: FdtRecord,
        verificationStatus: OriginalVerificationStatus,
        remarks: String? = record.docControllerRemarks
    ) {
        val proj = activeProject.value ?: return
        if (!proj.roleFor(currentUserId).canVerifyOriginalReport) {
            _statusBanner.value = "Your role (${proj.roleFor(currentUserId).displayName}) cannot verify original lab reports."
            return
        }
        val nowDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.verifyOriginalReport(
                project = proj,
                record = record,
                verificationStatus = verificationStatus,
                verifiedDate = nowDate,
                remarks = remarks,
                actorName = userDisplayName
            )
            _isBusy.value = false
            res.onSuccess {
                _statusBanner.value = "${record.senderRefNumber} original marked ${verificationStatus.label}."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Verification update failed."
            }
        }
    }

    fun updateConsultantApproval(
        record: FdtRecord,
        status: ConsultantApprovalStatus,
        remarks: String? = record.consultantApprovalRemarks
    ) {
        val proj = activeProject.value ?: return
        if (!proj.roleFor(currentUserId).canApproveConsultant) {
            _statusBanner.value = "Your role (${proj.roleFor(currentUserId).displayName}) cannot update consultant approval."
            return
        }
        val nowDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateConsultantApproval(
                project = proj,
                record = record,
                approvalStatus = status,
                approvedDate = nowDate,
                remarks = remarks,
                actorName = userDisplayName
            )
            _isBusy.value = false
            res.onSuccess {
                _statusBanner.value = "${record.senderRefNumber} Consultant Approval: ${status.label}."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Consultant approval update failed."
            }
        }
    }

    // --- Reports & Export ---

    fun generateReport(
        context: Context,
        reportType: ReportType,
        format: String,
        dateFilter: String,
        packageFilter: String?,
        layerFilter: String?
    ) {
        val proj = activeProject.value ?: return
        val allRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()

        val filtered = when (reportType) {
            ReportType.COMPLETE_REGISTER, ReportType.PROJECT_WISE, ReportType.PASS_FAIL_SUMMARY -> allRecords
            ReportType.DAILY -> allRecords.filter { dateFilter.isBlank() || it.testingDate == dateFilter }
            ReportType.WEEKLY -> allRecords.take(35)
            ReportType.MONTHLY -> allRecords.filter { dateFilter.isBlank() || it.testingDate.startsWith(dateFilter.take(7)) }
            ReportType.PACKAGE_WISE -> allRecords.filter { packageFilter.isNullOrBlank() || it.packageName.equals(packageFilter, true) }
            ReportType.ROAD_WISE -> allRecords.sortedBy { it.roadStructure.orEmpty() }
            ReportType.LAYER_WISE -> allRecords.filter { layerFilter.isNullOrBlank() || it.layerReference.equals(layerFilter, true) }
            ReportType.FAILED_TESTS -> allRecords.filter { it.overallResultEnum == FdtResult.FAIL }
            ReportType.RETEST_REGISTER -> allRecords.filter { it.testCategoryEnum == FdtTestCategory.RETEST }
            ReportType.DEEP_TEST_REGISTER -> allRecords.filter { it.testCategoryEnum == FdtTestCategory.DEEP_TEST }
        }

        val scopeNote = listOfNotNull(
            packageFilter?.let { "Pkg: $it" },
            layerFilter?.let { "Layer: $it" },
            dateFilter.takeIf { it.isNotBlank() }?.let { "Date: $it" }
        ).joinToString(" | ")

        viewModelScope.launch {
            _isBusy.value = true
            val res = when (format.uppercase(Locale.US)) {
                "PDF" -> ImportExportManager.exportToPdf(context, proj, filtered, reportType, scopeNote)
                    .map { it to "application/pdf" }
                "XLSX" -> ImportExportManager.exportToXlsx(context, proj, filtered, reportType)
                    .map { it to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" }
                "DOCX" -> ImportExportManager.exportToDocx(context, proj, filtered, reportType, scopeNote)
                    .map { it to "application/vnd.openxmlformats-officedocument.wordprocessingml.document" }
                else -> ImportExportManager.exportToCsv(context, proj, filtered, reportType)
                    .map { it to "text/csv" }
            }
            _isBusy.value = false
            res.onSuccess { pair ->
                _lastExportedFile.value = pair
                ImportExportManager.shareExportedFile(context, pair.first, pair.second)
                _statusBanner.value = "Generated ${reportType.title} ($format) with ${filtered.size} FDT references."
            }.onFailure { err ->
                _statusBanner.value = "Export failed: ${err.localizedMessage}"
            }
        }
    }

    fun exportFilteredDashboardRecords(context: Context, format: String) {
        val proj = activeProject.value ?: return
        val filtered = filteredRecords.value
        val scopeNote = buildDashboardFilterScopeNote(_filters.value)

        viewModelScope.launch {
            _isBusy.value = true
            val res = when (format.uppercase(Locale.US)) {
                "PDF" -> ImportExportManager.exportToPdf(context, proj, filtered, ReportType.COMPLETE_REGISTER, scopeNote)
                    .map { it to "application/pdf" }
                "XLSX" -> ImportExportManager.exportToXlsx(context, proj, filtered, ReportType.COMPLETE_REGISTER)
                    .map { it to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" }
                "DOCX" -> ImportExportManager.exportToDocx(context, proj, filtered, ReportType.COMPLETE_REGISTER, scopeNote)
                    .map { it to "application/vnd.openxmlformats-officedocument.wordprocessingml.document" }
                else -> ImportExportManager.exportToCsv(context, proj, filtered, ReportType.COMPLETE_REGISTER)
                    .map { it to "text/csv" }
            }
            _isBusy.value = false
            res.onSuccess { pair ->
                _lastExportedFile.value = pair
                ImportExportManager.shareExportedFile(context, pair.first, pair.second)
                _statusBanner.value = "Exported ${filtered.size} filtered FDT record(s) to ${format.uppercase(Locale.US)}."
            }.onFailure { err ->
                _statusBanner.value = "Filtered export failed: ${err.localizedMessage}"
            }
        }
    }

    fun generateSingleFdtPdf(
        context: Context,
        record: FdtRecord,
        shareAfterSave: Boolean = true,
        printAfterSave: Boolean = false
    ) {
        val proj = activeProject.value ?: FdtProject(
            projectName = "FDT Field Project",
            contractNumber = "N/A"
        )
        viewModelScope.launch {
            _isBusy.value = true
            val res = ImportExportManager.generateFormattedTestReportPdf(
                context = context,
                project = proj,
                record = record,
                saveToDeviceDownloads = true
            )
            _isBusy.value = false
            res.onSuccess { saved ->
                _lastExportedFile.value = saved.cacheFile to "application/pdf"
                if (printAfterSave) {
                    ImportExportManager.printPdfFile(
                        context = context,
                        pdfFile = saved.cacheFile,
                        jobName = "FDT_Report_${record.senderRefNumber}"
                    ).onFailure { err ->
                        _statusBanner.value = "Print failed: ${err.localizedMessage}"
                    }
                } else if (shareAfterSave) {
                    ImportExportManager.shareExportedFile(context, saved.cacheFile, "application/pdf")
                }
                _statusBanner.value = if (printAfterSave) {
                    "Opened print dialog for ${record.senderRefNumber} (saved: ${saved.savedPathLabel})."
                } else {
                    "PDF saved: ${saved.savedPathLabel}"
                }
            }.onFailure { err ->
                _statusBanner.value = "PDF generation failed: ${err.localizedMessage}"
            }
        }
    }

    fun exportOrPrintCurrentFormPdf(
        context: Context,
        shareAfterSave: Boolean = true,
        printAfterSave: Boolean = false
    ) {
        val form = _entryForm.value
        val proj = activeProject.value ?: FdtProject(
            projectName = form.projectName.ifBlank { "FDT Field Project" },
            contractNumber = "N/A"
        )
        val threshold = form.acceptanceThreshold.trim().toDoubleOrNull()
        val reqCount = form.requiredTests.toIntOrNull()?.coerceIn(1, 100) ?: 1
        val evaluatedSpots = form.spots.mapIndexed { idx, s ->
            val effMdd = FdtCalculations.validPositiveDoubleOrNull(s.mddOverride)
                ?: FdtCalculations.validPositiveDoubleOrNull(form.mdd.toDoubleOrNull())
            val cleanFdd = FdtCalculations.validPositiveDoubleOrNull(s.fieldDryDensity)
            val comp = FdtCalculations.validPositiveDoubleOrNull(s.compactionPct)
                ?: FdtCalculations.calculateCompactionPct(cleanFdd, effMdd)
            val manualHint = if (s.manualAssessed) s.resultEnum else FdtResult.PENDING
            val (res, manual) = FdtCalculations.evaluateSpotResult(comp, threshold, manualHint)
            s.copy(
                fieldDryDensity = cleanFdd,
                compactionPct = comp,
                result = res.name,
                manualAssessed = manual,
                testNo = s.testNo ?: (idx + 1)
            )
        }
        val overall = FdtCalculations.evaluateOverallResult(
            spots = evaluatedSpots,
            requiredTests = reqCount,
            status = FdtStatus.SAVED,
            hasConfiguredCriteria = threshold != null
        )
        val snapshot = FdtRecord(
            id = form.editingRecordId.orEmpty(),
            projectId = proj.id,
            testingDate = form.testingDate.ifBlank { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) },
            wirNumber = form.wirNumber.ifBlank { null },
            senderRefNumber = form.senderRefNumber.ifBlank { "FDT-DRAFT" },
            packageName = form.packageName.ifBlank { null },
            roadStructure = form.roadStructure.ifBlank { null },
            chainageFrom = form.chainageFrom.ifBlank { null },
            chainageTo = form.chainageTo.ifBlank { null },
            locationDisplay = form.testLocation.trim().ifBlank { null },
            side = form.side.ifBlank { null },
            requiredTests = reqCount.toLong(),
            totalTestsDone = evaluatedSpots.size.toLong(),
            layerRefNo = form.layerRefNo.ifBlank { null },
            layerReference = form.layerReference.ifBlank { null },
            soilType = form.soilType.trim().ifBlank { null },
            layerThicknessMm = form.layerThicknessMm.toDoubleOrNull(),
            mdd = form.mdd.toDoubleOrNull(),
            omc = form.omc.toDoubleOrNull(),
            acceptanceThreshold = threshold,
            hasConfiguredCriteria = threshold != null,
            overallResult = overall.name,
            testCategory = form.testCategory.name,
            status = FdtStatus.SAVED.name,
            parentFdtId = form.parentFdtId,
            parentFdtRef = form.parentFdtRef,
            correctiveAction = form.correctiveAction.ifBlank { null },
            remarks = form.remarks.ifBlank { null },
            spots = evaluatedSpots,
            sitePhotos = form.sitePhotos,
            labReportNumber = form.labReportNumber,
            labReportStatus = form.labReportStatus,
            labReportDate = form.labReportDate,
            labFieldDensity = form.labFieldDensity,
            labCompactionPct = form.labCompactionPct,
            labReportNotes = form.labReportNotes,
            fdtReportNumber = form.fdtReportNumber.trim().ifBlank { null },
            laboratoryName = form.laboratoryName.trim().ifBlank { null },
            testMethod = form.testingStandard.code,
            materialSerialNumber = form.materialSerialNumber,
            materialSerialLabel = form.materialSerialLabel.trim().ifBlank { null },
            qualityTestReportRef = form.qualityTestReportRef.trim().ifBlank { null }
        )
        generateSingleFdtPdf(
            context = context,
            record = snapshot,
            shareAfterSave = shareAfterSave,
            printAfterSave = printAfterSave
        )
    }

    fun downloadAttachmentCopy(
        context: Context,
        record: FdtRecord,
        attachment: SitePhotoAttachment,
        shareAfterSave: Boolean = true
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = ImportExportManager.saveAttachmentCopyToDevice(
                context = context,
                attachment = attachment,
                recordRef = record.senderRefNumber
            )
            _isBusy.value = false
            res.onSuccess { saved ->
                val mime = if (attachment.isPdf) "application/pdf" else "image/jpeg"
                _lastExportedFile.value = saved.cacheFile to mime
                if (shareAfterSave) {
                    ImportExportManager.shareExportedFile(
                        context = context,
                        file = saved.cacheFile,
                        mimeType = mime,
                        chooserTitle = "Download / Share ${attachment.attachmentKindEnum.label}",
                        subject = "${record.senderRefNumber} — ${attachment.caption.ifBlank { attachment.attachmentKindEnum.label }}"
                    )
                }
                _statusBanner.value = "Saved copy: ${saved.savedPathLabel}"
            }.onFailure { err ->
                _statusBanner.value = "Download failed: ${err.localizedMessage}"
            }
        }
    }

    fun exportIndividualFdtHistoryPdf(
        context: Context,
        record: FdtRecord,
        shareAfterSave: Boolean = true,
        printAfterSave: Boolean = false
    ) {
        val proj = activeProject.value ?: FdtProject(
            projectName = "FDT Field Project",
            contractNumber = "N/A"
        )
        val recordLogs = auditLogs.value.filter { it.entityId == record.id }
        viewModelScope.launch {
            _isBusy.value = true
            val res = ImportExportManager.generateIndividualFdtHistoryPdf(
                context = context,
                project = proj,
                record = record,
                recordAuditLogs = recordLogs,
                saveToDeviceDownloads = true
            )
            _isBusy.value = false
            res.onSuccess { saved ->
                _lastExportedFile.value = saved.cacheFile to "application/pdf"
                if (printAfterSave) {
                    ImportExportManager.printPdfFile(
                        context = context,
                        pdfFile = saved.cacheFile,
                        jobName = "FDT_History_${record.senderRefNumber}"
                    )
                } else if (shareAfterSave) {
                    ImportExportManager.shareExportedFile(
                        context = context,
                        file = saved.cacheFile,
                        mimeType = "application/pdf",
                        chooserTitle = "Share FDT History Report",
                        subject = "FDT History & Document Control — ${record.senderRefNumber}"
                    )
                }
                _statusBanner.value = "Individual FDT History PDF saved: ${saved.savedPathLabel}"
            }.onFailure { err ->
                _statusBanner.value = "History PDF export failed: ${err.localizedMessage}"
            }
        }
    }

    fun exportDocControl22Register(
        context: Context,
        format: String,
        records: List<FdtRecord> = filteredRecords.value
    ) {
        val proj = activeProject.value ?: FdtProject(
            projectName = "FDT Field Project",
            contractNumber = "N/A"
        )
        val scopeNote = buildDashboardFilterScopeNote(_filters.value)
        viewModelScope.launch {
            _isBusy.value = true
            val res = when (format.uppercase(Locale.US)) {
                "PDF" -> ImportExportManager.exportDocControlRegisterToPdf(context, proj, records, scopeNote)
                    .map { it to "application/pdf" }
                "XLSX" -> ImportExportManager.exportDocControlRegisterToXlsx(context, proj, records)
                    .map { it to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" }
                else -> ImportExportManager.exportDocControlRegisterToCsv(context, proj, records)
                    .map { it to "text/csv" }
            }
            _isBusy.value = false
            res.onSuccess { pair ->
                _lastExportedFile.value = pair
                ImportExportManager.shareExportedFile(
                    context = context,
                    file = pair.first,
                    mimeType = pair.second,
                    chooserTitle = "Export 22-Column FDT Register",
                    subject = "${proj.projectName} — 22-Column FDT Test Register (${records.size} records)"
                )
                _statusBanner.value = "Exported 22-column FDT Register (${format.uppercase(Locale.US)}) with ${records.size} FDT record(s)."
            }.onFailure { err ->
                _statusBanner.value = "22-Column Register export failed: ${err.localizedMessage}"
            }
        }
    }

    fun printLastExportedPdf(context: Context) {
        val pair = _lastExportedFile.value ?: return
        if (pair.second != "application/pdf") {
            _statusBanner.value = "Only PDF exports can be printed directly. Export as PDF first."
            return
        }
        ImportExportManager.printPdfFile(context, pair.first, pair.first.nameWithoutExtension)
            .onFailure { err ->
                _statusBanner.value = "Print failed: ${err.localizedMessage}"
            }
    }

    fun shareLastExportedFile(context: Context) {
        val pair = _lastExportedFile.value ?: return
        ImportExportManager.shareExportedFile(context, pair.first, pair.second)
    }

    fun generateAndShareRecentFdtPdf(context: Context, shareAfterSave: Boolean = true) {
        val proj = activeProject.value ?: FdtProject(
            projectName = "FDT Field Project",
            contractNumber = "N/A"
        )
        val filtered = filteredRecords.value
        val sortedTests = filtered.sortedWith(
            compareByDescending<FdtRecord> { it.testingDate }.thenByDescending { it.serialNumber }
        ).map { it.toFieldDensityTest(proj.projectName) }
        val summary = FieldDensityTestRepository.summarizeCompliance(sortedTests, recentLimit = 25)
        if (summary.recentTests.isEmpty()) {
            _statusBanner.value = "No recent Field Density Test records available to export."
            return
        }
        val scopeNote = buildDashboardFilterScopeNote(_filters.value)
        viewModelScope.launch {
            _isBusy.value = true
            val res = ImportExportManager.generateRecentFieldDensityReportPdf(
                context = context,
                project = proj,
                summary = summary,
                filterScopeNote = scopeNote,
                saveToDeviceDownloads = true
            )
            _isBusy.value = false
            res.onSuccess { saved ->
                _lastExportedFile.value = saved.cacheFile to "application/pdf"
                if (shareAfterSave) {
                    ImportExportManager.shareExportedFile(
                        context = context,
                        file = saved.cacheFile,
                        mimeType = "application/pdf",
                        chooserTitle = "Share Recent FDT Results PDF",
                        subject = "Recent FDT Results Report — ${proj.projectName} (${summary.compliancePercentage}% Compliance)"
                    )
                }
                _statusBanner.value = "Recent FDT PDF saved (${saved.savedPathLabel}) and ready to share."
            }.onFailure { err ->
                _statusBanner.value = "Recent FDT PDF export failed: ${err.localizedMessage}"
            }
        }
    }

    // --- FDT AI Assistant ---

    fun askAiAssistant(question: String) {
        val clean = question.trim()
        if (clean.isBlank()) return
        val proj = activeProject.value
        val records = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()

        _aiMessages.update { it + AiChatMessage(isUser = true, text = clean) }
        _aiStreamingText.value = ""

        viewModelScope.launch {
            try {
                var finalAnswer = ""
                aiRepository.streamAssistantAnswer(clean, proj, records, wirEntries.value)
                    .collect { partial ->
                        finalAnswer = partial
                        _aiStreamingText.value = partial
                    }
                _aiStreamingText.value = null
                _aiMessages.update { it + AiChatMessage(isUser = false, text = finalAnswer) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiStreamingText.value = null
                _aiMessages.update {
                    it + AiChatMessage(
                        isUser = false,
                        text = e.localizedMessage ?: "Unable to reach FDT AI Assistant right now.",
                        isError = true
                    )
                }
            }
        }
    }

    // --- Material Testing Requests & FDT-Only Material Quality Register ---

    fun saveMaterialTestingRequest(
        requestNumber: String,
        requestDate: String,
        materialName: String,
        materialSource: String,
        layerOrStructure: String,
        requestScope: MaterialGroupScope,
        relatedToFdt: Boolean,
        standard: FdtTestingStandard,
        requiredTests: List<String>,
        requirementNotes: String,
        laboratoryName: String,
        linkedFdtRef: String,
        remarks: String,
        onSaved: () -> Unit = {}
    ) {
        val cleanName = materialName.trim()
        if (cleanName.isBlank()) {
            _statusBanner.value = "Material name is required."
            return
        }
        val cleanReqNo = requestNumber.trim().ifBlank {
            val nextSeq = (materialTestingRequests.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
            "MTR-${nextSeq.toString().padStart(3, '0')}"
        }
        viewModelScope.launch {
            _isBusy.value = true
            var proj = activeProject.value
                ?: (projectsState.value as? DataUiState.Success)?.data?.firstOrNull()
            if (proj == null) {
                val newProj = FdtProject(
                    ownerUid = currentUserId,
                    memberUids = listOf(currentUserId),
                    memberRoles = mapOf(currentUserId to ProjectRole.Administrator.name),
                    projectName = "Civil QA/QC Project",
                    contractNumber = "CON-QA-01",
                    refPrefix = "FDT-",
                    nextRefSequence = 1L,
                    defaultAcceptanceCriteria = 95.0
                )
                val createRes = repository.createProject(newProj)
                val newId = createRes.getOrElse { err ->
                    _isBusy.value = false
                    _statusBanner.value = err.localizedMessage ?: "Failed to create project."
                    return@launch
                }
                selectProject(newId)
                proj = newProj.copy(id = newId)
            }
            val nextSerial = (materialTestingRequests.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
            val mtr = MaterialTestingRequest(
                projectId = proj.id,
                ownerUid = proj.ownerUid,
                memberUids = proj.memberUids.ifEmpty { listOf(currentUserId) },
                serialNumber = nextSerial,
                requestNumber = cleanReqNo,
                requestDate = requestDate.trim().ifBlank { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) },
                materialName = cleanName,
                materialSource = materialSource.trim().ifBlank { null },
                layerOrStructure = layerOrStructure.trim().ifBlank { null },
                requestScope = requestScope.name,
                relatedToFdt = relatedToFdt,
                testMethodStandard = standard.code,
                requiredTests = requiredTests.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                projectRequirementNotes = requirementNotes.trim().ifBlank { null },
                laboratoryName = laboratoryName.trim().ifBlank { null },
                status = MaterialTestingRequestStatus.REQUESTED.name,
                linkedFdtRef = linkedFdtRef.trim().ifBlank { null },
                remarks = remarks.trim().ifBlank { null },
                createdBy = currentUserId,
                createdByName = userDisplayName
            )
            val res = repository.saveMaterialTestingRequest(proj, mtr, userDisplayName)
            _isBusy.value = false
            res.onSuccess {
                _statusBanner.value = if (relatedToFdt) {
                    "Saved $cleanReqNo ($cleanName • ${standard.code}) to FDT Material Quality Register."
                } else {
                    "Saved $cleanReqNo ($cleanName • ${standard.code}) in All Material Requests (excluded from FDT-only register)."
                }
                onSaved()
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save material testing request."
            }
        }
    }

    fun updateMaterialTestingRequestResult(
        request: MaterialTestingRequest,
        status: MaterialTestingRequestStatus,
        labReportNumber: String?,
        laboratoryName: String?,
        mddValue: Double?,
        omcValue: Double?,
        cbrValue: Double?,
        softCopyReceived: Boolean,
        originalReceived: Boolean,
        linkedFdtRef: String?,
        remarks: String?
    ) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val updated = request.copy(
                status = status.name,
                labReportNumber = labReportNumber?.trim()?.ifBlank { null },
                laboratoryName = laboratoryName?.trim()?.ifBlank { null },
                mddValue = mddValue,
                omcValue = omcValue,
                cbrValue = cbrValue,
                softCopyReceived = softCopyReceived,
                originalReceived = originalReceived,
                linkedFdtRef = linkedFdtRef?.trim()?.ifBlank { null },
                remarks = remarks?.trim()?.ifBlank { null }
            )
            val res = repository.updateMaterialTestingRequest(proj, updated, userDisplayName)
            _isBusy.value = false
            res.onSuccess {
                _statusBanner.value = "Updated ${request.requestNumber} (${status.label})."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to update material request."
            }
        }
    }

    fun archiveMaterialTestingRequest(request: MaterialTestingRequest) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.archiveMaterialTestingRequest(proj, request, userDisplayName)
            _isBusy.value = false
            res.onSuccess {
                _statusBanner.value = "Archived ${request.requestNumber}."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to archive material request."
            }
        }
    }

    fun exportMaterialQualityRegister(context: Context, format: String) {
        val proj = activeProject.value ?: FdtProject(
            projectName = "FDT Field Project",
            contractNumber = "N/A"
        )
        val fdtMaterials = fdtMaterialQualityRegister.value
        viewModelScope.launch {
            _isBusy.value = true
            val res = ImportExportManager.exportMaterialQualityRegister(context, proj, fdtMaterials, format)
            _isBusy.value = false
            res.onSuccess { file ->
                val fmt = format.uppercase(Locale.US)
                val mime = when (fmt) {
                    "PDF" -> "application/pdf"
                    "CSV" -> "text/csv"
                    else -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                }
                _lastExportedFile.value = file to mime
                ImportExportManager.shareExportedFile(
                    context = context,
                    file = file,
                    mimeType = mime,
                    chooserTitle = "Export FDT Material Quality Register ($fmt)",
                    subject = "${proj.projectName} — Material Quality Register (FDT Materials: ${fdtMaterials.size})"
                )
                _statusBanner.value = "Exported FDT Material Quality Register ($fmt, ${fdtMaterials.size} item(s))."
            }.onFailure { err ->
                _statusBanner.value = "Material register export failed: ${err.localizedMessage}"
            }
        }
    }

    fun prepareNewFdtFromMaterialRequest(request: MaterialTestingRequest) {
        prepareNewEntry(FdtTestCategory.REGULAR, promptRequestScan = false)
        val proj = activeProject.value
        val targetLayer = request.layerOrStructure?.takeIf { it.isNotBlank() } ?: request.materialName
        val threshold = FdtCalculations.resolveAcceptanceThreshold(proj, targetLayer)
            ?: FdtCalculations.resolveAcceptanceThreshold(proj, request.materialName)
        val std = request.standardEnum
        _entryForm.update { prev ->
            val next = prev.copy(
                layerReference = targetLayer,
                soilType = request.materialName,
                mdd = request.mddValue?.toString().orEmpty(),
                omc = request.omcValue?.toString().orEmpty(),
                acceptanceThreshold = threshold?.toString() ?: prev.acceptanceThreshold,
                laboratoryName = request.laboratoryName.orEmpty(),
                labReportNumber = request.labReportNumber ?: prev.labReportNumber,
                testingStandard = std,
                testMethod = std.code,
                remarks = listOfNotNull(
                    "Material Req: ${request.requestNumber}",
                    request.materialSource?.let { "Source: $it" }
                ).joinToString(" | ")
            )
            next.copy(validationErrors = computeValidation(next))
        }
        _statusBanner.value = "Pre-filled FDT Entry from ${request.requestNumber} (${request.materialName}, ${std.code})."
    }

    // --- Quality Report Prompt, Site Chat, Popup Notifications, Google Drive ZIP Backup & Web Portal ---

    fun dismissPopupNotification() {
        _activePopupNotification.value = null
    }

    fun triggerPopupNotification(
        context: Context? = null,
        title: String,
        body: String,
        category: String = "ACTIVITY",
        linkedFdtRef: String? = null,
        openDestinationRoute: String? = null
    ) {
        if (!popupNotificationsEnabled.value) return
        _activePopupNotification.value = AppPopupNotification(
            title = title,
            body = body,
            category = category,
            linkedFdtRef = linkedFdtRef,
            openDestinationRoute = openDestinationRoute
        )
        if (context != null) {
            FdtNotificationHelper.postPopupNotification(context, title, body)
        }
    }

    fun togglePopupNotifications(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            prefs.setPopupNotificationsEnabled(enabled)
            if (enabled) {
                FdtNotificationHelper.ensureChannel(context)
                _activePopupNotification.value = AppPopupNotification(
                    title = "Popup Notifications Enabled",
                    body = "You will receive live site chat, lab report, and FDT activity alerts.",
                    category = "SYSTEM"
                )
            } else {
                _activePopupNotification.value = null
            }
        }
    }

    fun sendChatMessage(
        context: Context,
        activityTag: String,
        linkedFdtRef: String?,
        messageText: String,
        photoDataUri: String? = null,
        photoCaption: String? = null
    ) {
        val proj = activeProject.value ?: run {
            _statusBanner.value = "Select or create a project before posting to Team & Lab Chat."
            return
        }
        val cleanMsg = messageText.trim()
        if (cleanMsg.isBlank() && photoDataUri.isNullOrBlank()) return
        val roleName = proj.roleFor(currentUserId).name
        val msg = ProjectChatMessage(
            projectId = proj.id,
            ownerUid = proj.ownerUid,
            memberUids = proj.memberUids.ifEmpty { listOf(currentUserId) },
            senderUid = currentUserId,
            senderName = userDisplayName.ifBlank { "Lab / Site Engineer" },
            senderRole = roleName,
            activityTag = activityTag.ifBlank { "Site Update" },
            linkedFdtRef = linkedFdtRef?.trim()?.ifBlank { null },
            messageText = cleanMsg.ifBlank { "Shared site inspection photo" },
            photoDataUri = photoDataUri?.takeIf { it.isNotBlank() },
            photoCaption = photoCaption?.trim()?.takeIf { it.isNotBlank() },
            clientTimestampMs = System.currentTimeMillis()
        )
        viewModelScope.launch {
            val res = repository.sendChatMessage(proj, msg)
            res.onSuccess {
                triggerPopupNotification(
                    context = context,
                    title = "${msg.senderName} • ${msg.activityTag}",
                    body = listOfNotNull(msg.linkedFdtRef?.let { "Ref $it" }, msg.messageText).joinToString(" — "),
                    category = "TEAM_CHAT",
                    linkedFdtRef = msg.linkedFdtRef,
                    openDestinationRoute = "TEAM_CHAT"
                )
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to send message."
            }
        }
    }

    fun raiseQualityReportRequestForMaterial(
        context: Context? = null,
        materialName: String,
        fdtRef: String,
        standard: FdtTestingStandard = FdtTestingStandard.ASTM
    ) {
        val cleanMaterial = materialName.trim().ifBlank { "Embankment Fill" }
        val nextSeq = (materialTestingRequests.value.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
        val reqNo = "QTR-${nextSeq.toString().padStart(3, '0')}"
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        saveMaterialTestingRequest(
            requestNumber = reqNo,
            requestDate = today,
            materialName = cleanMaterial,
            materialSource = "",
            layerOrStructure = cleanMaterial,
            requestScope = MaterialGroupScope.AS_PER_REQUIREMENTS,
            relatedToFdt = true,
            standard = standard,
            requiredTests = listOf("MDD & OMC (Proctor)", "CBR", "Sieve Analysis"),
            requirementNotes = "Auto-requested during FDT $fdtRef ($cleanMaterial)",
            laboratoryName = _entryForm.value.laboratoryName,
            linkedFdtRef = fdtRef,
            remarks = "Quality Test Report requested from FDT entry $fdtRef"
        ) {
            _entryForm.update { state ->
                if (state.qualityTestReportRef.isBlank()) state.copy(qualityTestReportRef = reqNo) else state
            }
            triggerPopupNotification(
                context = context,
                title = "Quality Test Report Request $reqNo",
                body = "$cleanMaterial (${standard.code}) linked to $fdtRef sent to Laboratory.",
                category = "QUALITY_REPORT",
                linkedFdtRef = fdtRef,
                openDestinationRoute = "MATERIAL_TESTING"
            )
        }
    }

    fun createGoogleDriveBackupZip(
        context: Context,
        targetUri: Uri? = null,
        shareToDrive: Boolean = (targetUri == null)
    ) {
        val proj = activeProject.value ?: run {
            _statusBanner.value = "Select or create a project before creating a Google Drive backup."
            return
        }
        val records = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            val bundleRes = GoogleDriveBackupManager.createBackupArchiveFile(
                context = context,
                project = proj,
                records = records,
                materialRequests = materialTestingRequests.value,
                wirEntries = wirEntries.value,
                auditLogs = auditLogs.value,
                chatMessages = chatMessages.value
            )
            bundleRes.onSuccess { bundle ->
                _lastExportedFile.value = bundle.file to "application/zip"
                if (targetUri != null) {
                    val writeRes = GoogleDriveBackupManager.writeZipToSafUri(context, bundle, targetUri)
                    _isBusy.value = false
                    writeRes.onSuccess {
                        prefs.saveLastBackupInfo(proj.id, bundle.createdAtDisplay, "Google Drive / SAF", bundle.checksumSha256)
                        _statusBanner.value = "Verified Backup saved (${bundle.recordCount} FDT, ${bundle.materialReportCount} quality reports • SHA-256 ${bundle.checksumSha256.take(8)})."
                    }.onFailure { err ->
                        _statusBanner.value = "Drive save failed: ${err.localizedMessage}"
                    }
                } else {
                    _isBusy.value = false
                    prefs.saveLastBackupInfo(proj.id, bundle.createdAtDisplay, "Drive Share", bundle.checksumSha256)
                    if (shareToDrive) {
                        GoogleDriveBackupManager.shareBackupToDrive(context, bundle, proj.projectName)
                    }
                    _statusBanner.value = "Verified Backup ZIP ready (${bundle.recordCount} FDT • SHA-256 ${bundle.checksumSha256.take(8)})."
                }
            }.onFailure { err ->
                _isBusy.value = false
                _statusBanner.value = "Backup creation failed: ${err.localizedMessage}"
            }
        }
    }

    fun backupToUserGoogleMail(context: Context) {
        val proj = activeProject.value ?: run {
            _statusBanner.value = "Select or create a project before backing up to Google Mail."
            return
        }
        val cleanEmail = userEmail.trim().lowercase()
        if (!cleanEmail.contains("@")) {
            _statusBanner.value = "Sign in with Google Mail to enable mail backups."
            return
        }
        val records = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            val bundleRes = GoogleDriveBackupManager.createBackupArchiveFile(
                context = context,
                project = proj,
                records = records,
                materialRequests = materialTestingRequests.value,
                wirEntries = wirEntries.value,
                auditLogs = auditLogs.value,
                chatMessages = chatMessages.value
            )
            bundleRes.onSuccess { bundle ->
                _lastExportedFile.value = bundle.file to "application/zip"
                _isBusy.value = false
                prefs.saveLastBackupInfo(
                    proj.id,
                    bundle.createdAtDisplay,
                    "Mail ($cleanEmail)",
                    bundle.checksumSha256
                )
                GoogleDriveBackupManager.shareBackupToGoogleMail(
                    context = context,
                    bundle = bundle,
                    projectName = proj.projectName,
                    recipientEmail = cleanEmail
                )
                _statusBanner.value = "Backup draft ready for $cleanEmail (${bundle.recordCount} FDT • SHA-256 ${bundle.checksumSha256.take(8)})."
            }.onFailure { err ->
                _isBusy.value = false
                _statusBanner.value = "Mail backup failed: ${err.localizedMessage}"
            }
        }
    }

    fun saveDriveBackupFolder(context: Context, treeUri: Uri) {
        viewModelScope.launch {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            }
            val displayName = GoogleDriveBackupManager.resolveFolderDisplayName(context, treeUri)
            prefs.saveDriveBackupFolder(treeUri.toString(), displayName)
            _statusBanner.value = "Backup folder saved: $displayName. You can now export verified ZIP backups in one tap."
        }
    }

    fun backupToSavedDriveFolder(context: Context) {
        val proj = activeProject.value ?: run {
            _statusBanner.value = "Select or create a project before backing up to Drive folder."
            return
        }
        val savedUriStr = driveBackupFolderUri.value
        if (savedUriStr.isNullOrBlank()) {
            _statusBanner.value = "Pick a Google Drive / SAF backup folder first."
            return
        }
        val treeUri = runCatching { Uri.parse(savedUriStr) }.getOrNull() ?: run {
            _statusBanner.value = "Saved backup folder link is invalid. Please select the folder again."
            return
        }
        val records = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val folderName = driveBackupFolderName.value ?: "Drive Folder"
        viewModelScope.launch {
            _isBusy.value = true
            val bundleRes = GoogleDriveBackupManager.createBackupArchiveFile(
                context = context,
                project = proj,
                records = records,
                materialRequests = materialTestingRequests.value,
                wirEntries = wirEntries.value,
                auditLogs = auditLogs.value,
                chatMessages = chatMessages.value
            )
            bundleRes.onSuccess { bundle ->
                val writeRes = GoogleDriveBackupManager.writeZipToFolderTreeUri(context, bundle, treeUri)
                _isBusy.value = false
                writeRes.onSuccess { writtenName ->
                    _lastExportedFile.value = bundle.file to "application/zip"
                    prefs.saveLastBackupInfo(
                        proj.id,
                        bundle.createdAtDisplay,
                        "Folder: $folderName",
                        bundle.checksumSha256
                    )
                    _statusBanner.value = "Verified Backup saved to $folderName ($writtenName • SHA-256 ${bundle.checksumSha256.take(8)})."
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to save backup ZIP into $folderName."
                }
            }.onFailure { err ->
                _isBusy.value = false
                _statusBanner.value = "Backup creation failed: ${err.localizedMessage}"
            }
        }
    }

    fun shareDailyTeamDigest(context: Context) {
        val proj = activeProject.value ?: run {
            _statusBanner.value = "Select or create a project before generating a daily team digest."
            return
        }
        val records = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val dateLabel = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val todayRecords = records.filter { it.testingDate.startsWith(dateLabel) }
        val passCount = records.count { it.overallResultEnum == FdtResult.PASS }
        val failCount = records.count { it.overallResultEnum == FdtResult.FAIL }
        val pendingCount = records.count { it.overallResultEnum == FdtResult.PENDING }
        val retestOpen = records.count { it.testCategoryEnum == FdtTestCategory.RETEST && it.overallResultEnum != FdtResult.PASS }
        val recentChat = chatMessages.value.takeLast(5)
        val digestBody = buildString {
            appendLine("FDT Pro — Daily QA/QC Team Activity Digest")
            appendLine("Project: ${proj.projectName} (${proj.contractNumber})")
            appendLine("Date: $dateLabel")
            appendLine("Prepared By: $userDisplayName ($userEmail)")
            appendLine()
            appendLine("SUMMARY METRICS")
            appendLine("• Total FDT References: ${records.size} (Today: ${todayRecords.size})")
            appendLine("• PASS: $passCount | FAIL: $failCount | PENDING: $pendingCount")
            appendLine("• Open Retests: $retestOpen")
            appendLine("• Active Team Members: ${proj.memberEmails.ifEmpty { listOf(userEmail) }.joinToString(", ")}")
            if (todayRecords.isNotEmpty()) {
                appendLine()
                appendLine("TESTS RECORDED TODAY")
                todayRecords.take(20).forEach { r ->
                    val layerLbl = r.layerRefNo?.takeIf { it.isNotBlank() } ?: r.layerReference?.takeIf { it.isNotBlank() } ?: "-"
                    val engLbl = r.createdByName?.takeIf { it.isNotBlank() } ?: "QA/QC"
                    appendLine("• ${r.senderRefNumber} — ${r.resolvedLocation()} ($layerLbl) [${r.overallResultEnum.label}] by $engLbl")
                }
            }
            if (recentChat.isNotEmpty()) {
                appendLine()
                appendLine("RECENT SITE & LAB UPDATES")
                recentChat.forEach { msg ->
                    appendLine("• ${msg.senderName}: ${msg.messageText.take(120)}")
                }
            }
        }
        val recipients = (proj.memberEmails + listOf(userEmail))
            .map { it.trim().lowercase() }
            .filter { it.contains("@") }
            .distinct()
        GoogleDriveBackupManager.shareDailyDigestToGoogleMail(
            context = context,
            projectName = proj.projectName,
            contractNumber = proj.contractNumber,
            dateLabel = dateLabel,
            recipientEmails = recipients,
            digestBody = digestBody
        )
        _statusBanner.value = "Daily QA/QC team digest draft ready in Gmail."
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
        }
    }

    fun enableAppLock(pin: String) {
        val clean = pin.trim()
        if (clean.length != 4 || !clean.all { it.isDigit() }) {
            _statusBanner.value = "PIN must be exactly 4 digits."
            return
        }
        viewModelScope.launch {
            prefs.enableAppLockWithPin(clean)
            _statusBanner.value = "App lock enabled. Use your 4-digit PIN or device lock to unlock."
        }
    }

    suspend fun verifyAppLockPin(pin: String): Boolean {
        return prefs.verifyAppLockPin(pin)
    }

    fun disableAppLock() {
        viewModelScope.launch {
            prefs.disableAppLock()
            _statusBanner.value = "App lock disabled."
        }
    }

    fun saveProctorPreset(preset: ProctorPreset) {
        viewModelScope.launch {
            val current = proctorPresets.value.filterNot { it.id == preset.id }
            val saved = if (preset.id.isBlank()) {
                preset.copy(id = UUID.randomUUID().toString())
            } else preset
            prefs.saveProctorPresets(listOf(saved) + current)
            _statusBanner.value = "Saved Proctor preset '${saved.name}'."
        }
    }

    fun deleteProctorPreset(presetId: String) {
        viewModelScope.launch {
            prefs.saveProctorPresets(proctorPresets.value.filterNot { it.id == presetId })
            _statusBanner.value = "Removed Proctor preset."
        }
    }

    fun applyProctorPresetToForm(preset: ProctorPreset) {
        _entryForm.update { form ->
            val targetLayer = preset.materialLayer.ifBlank { form.layerReference }
            val effectiveThreshold = preset.minCompactionPct
                ?: FdtCalculations.resolveAcceptanceThreshold(activeProject.value, targetLayer)
            val thresholdStr = effectiveThreshold?.let { String.format(Locale.US, "%.1f", it) }
                ?: form.acceptanceThreshold
            val updatedSpots = form.spots.map { spot ->
                val fdd = spot.fieldDryDensity ?: FdtCalculations.calculateDryDensity(
                    spot.wetDensity,
                    spot.moistureContentPct
                )
                val comp = FdtCalculations.calculateCompactionPct(fdd, preset.mdd)
                val (evalRes, manual) = FdtCalculations.evaluateSpotResult(comp, effectiveThreshold, FdtResult.PENDING)
                spot.copy(
                    fieldDryDensity = fdd,
                    compactionPct = comp,
                    result = evalRes.name,
                    manualAssessed = manual
                )
            }
            form.copy(
                mdd = String.format(Locale.US, "%.3f", preset.mdd),
                omc = String.format(Locale.US, "%.1f", preset.omc),
                layerReference = targetLayer,
                soilType = form.soilType.ifBlank { preset.name },
                acceptanceThreshold = thresholdStr,
                isAcceptanceThresholdCustom = preset.minCompactionPct != null || form.isAcceptanceThresholdCustom,
                spots = updatedSpots
            )
        }
        _statusBanner.value = "Applied '${preset.name}' (MDD ${String.format(Locale.US, "%.3f", preset.mdd)} / OMC ${String.format(Locale.US, "%.1f", preset.omc)}%)."
    }

    fun saveSandConeCalibration(item: SandConeCalibration) {
        viewModelScope.launch {
            val current = sandConeCalibrations.value.filterNot { it.id == item.id }
            val saved = if (item.id.isBlank()) {
                item.copy(id = UUID.randomUUID().toString())
            } else item
            prefs.saveSandConeCalibrations(listOf(saved) + current)
            _statusBanner.value = "Saved calibration for '${saved.apparatusId}'."
        }
    }

    fun deleteSandConeCalibration(id: String) {
        viewModelScope.launch {
            prefs.saveSandConeCalibrations(sandConeCalibrations.value.filterNot { it.id == id })
            _statusBanner.value = "Removed calibration entry."
        }
    }

    fun shareLastExportToConsultant(context: Context) {
        val proj = activeProject.value ?: run {
            _statusBanner.value = "Select a project before emailing a report."
            return
        }
        val exported = _lastExportedFile.value ?: run {
            _statusBanner.value = "Export a PDF, Excel, or Word report first, then tap Email Consultant."
            return
        }
        runCatching {
            GoogleDriveBackupManager.shareReportToConsultantMail(
                context = context,
                file = exported.first,
                mimeType = exported.second,
                projectName = proj.projectName,
                contractNumber = proj.contractNumber,
                consultantName = proj.consultant,
                senderName = userDisplayName,
                senderEmail = userEmail
            )
            _statusBanner.value = "Consultant email draft opened with ${exported.first.name}."
        }.onFailure { err ->
            _statusBanner.value = "Unable to open mail app: ${err.localizedMessage}"
        }
    }

    fun deleteAccountAndCloudData(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val projectsList = (projectsState.value as? DataUiState.Success)?.data.orEmpty()
                val myEmailLower = userEmail.trim().lowercase()
                if (repository.isCloudBacked && firestoreDb != null) {
                    projectsList.forEach { proj ->
                        if (proj.ownerUid == currentUserId) {
                            runCatching {
                                repository.deleteProject(proj.id, userDisplayName)
                            }
                        } else if (proj.memberUids.contains(currentUserId)) {
                            runCatching {
                                val nextUids = proj.memberUids.filterNot { it == currentUserId }
                                val nextEmails = proj.memberEmails.filterNot { it.equals(myEmailLower, ignoreCase = true) }
                                val nextRoles = proj.memberRoles.filterKeys { it != currentUserId }
                                repository.updateProject(
                                    proj.copy(
                                        memberUids = nextUids,
                                        memberEmails = nextEmails,
                                        memberRoles = nextRoles
                                    ),
                                    userDisplayName
                                )
                            }
                        }
                    }
                    runCatching {
                        firestoreDb.collection("users").document(currentUserId).delete().await()
                    }
                }
                prefs.clearAllPreferences()
                val user = firebaseAuth?.currentUser
                if (user != null) {
                    user.delete().await()
                }
                _isBusy.value = false
                onSignedOut()
            } catch (e: FirebaseAuthRecentLoginRequiredException) {
                _isBusy.value = false
                _statusBanner.value = "For security, please sign out, sign back in with Google Mail, and retry Delete Account."
            } catch (e: Exception) {
                _isBusy.value = false
                _statusBanner.value = "Account deletion could not complete: ${e.localizedMessage ?: "Please try again."}"
            }
        }
    }

    fun restoreGoogleDriveBackupZip(context: Context, sourceUri: Uri) {
        val currentProj = activeProject.value
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            val verifyRes = GoogleDriveBackupManager.readAndVerifyZipFromUri(context, sourceUri)
            verifyRes.onSuccess { restored ->
                val targetProject = currentProj ?: restored.project ?: run {
                    _isBusy.value = false
                    _statusBanner.value = "Backup verified, but no project metadata was found."
                    return@onSuccess
                }
                val resolvedProj = if (currentProj == null && restored.project != null) {
                    val createRes = repository.createProject(
                        restored.project.copy(
                            id = "",
                            ownerUid = currentUserId,
                            memberUids = listOf(currentUserId),
                            memberRoles = mapOf(currentUserId to ProjectRole.Administrator.name)
                        )
                    )
                    val newId = createRes.getOrElse { err ->
                        _isBusy.value = false
                        _statusBanner.value = "Verified backup, failed to create project: ${err.localizedMessage}"
                        return@onSuccess
                    }
                    selectProject(newId)
                    restored.project.copy(id = newId)
                } else targetProject

                val existingRefs = existingRecords.map { it.senderRefNumber.trim().lowercase() }.toSet()
                val recordsToRestore = restored.records.filter { !existingRefs.contains(it.senderRefNumber.trim().lowercase()) }
                val importedCount = if (recordsToRestore.isNotEmpty()) {
                    repository.commitHistoricalImport(
                        project = resolvedProj,
                        recordsToImport = recordsToRestore,
                        fileName = "Verified_Backup_${restored.createdAtDisplay}.zip",
                        fileType = "BACKUP_ZIP",
                        totalRowsParsed = restored.records.size,
                        skippedBlankCount = 0,
                        flaggedCount = 0,
                        duplicateCount = restored.records.size - recordsToRestore.size,
                        actorName = userDisplayName
                    ).getOrDefault(0)
                } else 0

                val existingMtrNos = materialTestingRequests.value.map { it.requestNumber.trim().lowercase() }.toSet()
                var mtrAdded = 0
                restored.materialTestingRequests.forEach { mtr ->
                    if (!existingMtrNos.contains(mtr.requestNumber.trim().lowercase())) {
                        val saveMtr = repository.saveMaterialTestingRequest(
                            project = resolvedProj,
                            request = mtr.copy(
                                id = "",
                                projectId = resolvedProj.id,
                                ownerUid = resolvedProj.ownerUid,
                                memberUids = resolvedProj.memberUids.ifEmpty { listOf(currentUserId) },
                                createdBy = currentUserId
                            ),
                            actorName = userDisplayName
                        )
                        if (saveMtr.isSuccess) mtrAdded++
                    }
                }
                _isBusy.value = false
                prefs.saveLastBackupInfo(
                    resolvedProj.id,
                    restored.createdAtDisplay.ifBlank { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()) },
                    "Verified Restore",
                    restored.computedChecksum
                )
                _statusBanner.value = "SHA-256 Verified Restore complete: merged $importedCount FDT record(s) & $mtrAdded quality report(s) without deleting existing data."
            }.onFailure { err ->
                _isBusy.value = false
                _statusBanner.value = err.localizedMessage ?: "Backup verification failed."
            }
        }
    }

    fun exportWebCompanionHtml(context: Context, shareAfterSave: Boolean = true) {
        val proj = activeProject.value ?: FdtProject(
            projectName = "FDT Pro Field Project",
            contractNumber = "N/A"
        )
        val records = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        val mtrs = fdtMaterialQualityRegister.value
        viewModelScope.launch {
            _isBusy.value = true
            val res = runCatching {
                val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val safeName = proj.contractNumber.ifBlank { proj.projectName }.replace("[^A-Za-z0-9_-]".toRegex(), "_").take(32)
                val outFile = File(outDir, "FDTPro_WebCompanion_${safeName}.html")
                WebCompanionHtmlExporter.writeToFile(outFile, proj, records, mtrs)
            }
            _isBusy.value = false
            res.onSuccess { file ->
                _lastExportedFile.value = file to "text/html"
                if (shareAfterSave) {
                    ImportExportManager.shareExportedFile(
                        context = context,
                        file = file,
                        mimeType = "text/html",
                        chooserTitle = "Open / Share Web & Desktop Companion",
                        subject = "FDT Pro Web Companion — ${proj.projectName}"
                    )
                }
                _statusBanner.value = "Web & Desktop Companion exported (${file.name}) with two-way JSON sync."
            }.onFailure { err ->
                _statusBanner.value = "Web Companion export failed: ${err.localizedMessage}"
            }
        }
    }

    fun importWebCompanionSyncJson(context: Context, sourceUri: Uri) {
        val proj = activeProject.value ?: run {
            _statusBanner.value = "Select or create a project before importing Desktop Sync JSON."
            return
        }
        val existingRecords = (recordsState.value as? DataUiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            val syncRes = GoogleDriveBackupManager.readSyncJsonFromUri(context, sourceUri)
            syncRes.onSuccess { payload ->
                val existingRefs = existingRecords.map { it.senderRefNumber.trim().lowercase() }.toSet()
                val newRecords = payload.records.filter {
                    it.senderRefNumber.isNotBlank() && !existingRefs.contains(it.senderRefNumber.trim().lowercase())
                }
                val importedCount = if (newRecords.isNotEmpty()) {
                    repository.commitHistoricalImport(
                        project = proj,
                        recordsToImport = newRecords,
                        fileName = "WebCompanion_Sync_${payload.createdAtDisplay}.json",
                        fileType = "WEB_SYNC_JSON",
                        totalRowsParsed = payload.records.size,
                        skippedBlankCount = 0,
                        flaggedCount = 0,
                        duplicateCount = payload.records.size - newRecords.size,
                        actorName = userDisplayName
                    ).getOrDefault(0)
                } else 0

                val existingMtrNos = materialTestingRequests.value.map { it.requestNumber.trim().lowercase() }.toSet()
                var mtrAdded = 0
                payload.materialTestingRequests.forEach { mtr ->
                    if (mtr.requestNumber.isNotBlank() && !existingMtrNos.contains(mtr.requestNumber.trim().lowercase())) {
                        val saved = repository.saveMaterialTestingRequest(
                            project = proj,
                            request = mtr.copy(
                                id = "",
                                projectId = proj.id,
                                ownerUid = proj.ownerUid,
                                memberUids = proj.memberUids.ifEmpty { listOf(currentUserId) },
                                createdBy = currentUserId
                            ),
                            actorName = userDisplayName
                        )
                        if (saved.isSuccess) mtrAdded++
                    }
                }
                _isBusy.value = false
                prefs.saveLastBackupInfo(
                    proj.id,
                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()),
                    "Web JSON Sync",
                    payload.computedChecksum
                )
                _statusBanner.value = "Desktop JSON sync complete: merged $importedCount new FDT record(s) & $mtrAdded quality report(s) without deleting existing data."
            }.onFailure { err ->
                _isBusy.value = false
                _statusBanner.value = "Desktop sync JSON import failed: ${err.localizedMessage}"
            }
        }
    }

    private companion object {
        const val TAG = "FdtViewModel"
    }
}

internal fun buildDashboardFilterScopeNote(f: FdtFilters): String {
    val parts = listOfNotNull(
        f.searchQuery.takeIf { it.isNotBlank() }?.let { "Search: $it" },
        f.locationFilter?.takeIf { it.isNotBlank() }?.let { "Location: $it" },
        f.packageFilter?.let { "Pkg: $it" },
        f.roadFilter?.let { "Road: $it" },
        f.layerFilter?.let { "Layer: $it" },
        f.laboratoryFilter?.let { "Lab: $it" },
        f.resultFilter?.let { "Result: ${it.label}" },
        f.docControlStatusFilter?.let { "Doc Control: ${it.label}" },
        f.docVisibilityFilter.takeIf { it != com.example.model.RegisterDocVisibilityFilter.ALL_REPORTS }?.let { "Doc Status: ${it.label}" },
        f.consultantApprovalFilter?.let { "Consultant: ${it.label}" },
        f.categoryFilter?.let { "Cat: ${it.label}" },
        f.dateFrom.takeIf { it.isNotBlank() }?.let { "From: $it" },
        f.dateTo.takeIf { it.isNotBlank() }?.let { "To: $it" }
    )
    return if (parts.isEmpty()) "Dashboard Filter: All Project Records" else parts.joinToString(" | ")
}

internal fun mergeSpecificationIntoProject(
    project: FdtProject,
    spec: ScannedProjectSpecification
): FdtProject {
    val mergedLayerCriteria = project.layerAcceptanceCriteria.toMutableMap().apply {
        spec.layerCriteria.forEach { (layer, pct) ->
            this[layer] = pct
        }
    }
    val mergedLayerOptions = (project.layerOptions + spec.layerCriteria.keys)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(50)

    return project.copy(
        defaultAcceptanceCriteria = spec.defaultCompactionPct ?: project.defaultAcceptanceCriteria,
        layerAcceptanceCriteria = mergedLayerCriteria,
        layerOptions = mergedLayerOptions
    )
}

internal fun formatSpecSummary(spec: ScannedProjectSpecification): String {
    val lines = mutableListOf<String>()
    lines.add("Source File: ${spec.sourceFileName}")
    spec.defaultCompactionPct?.let { lines.add("Default Min Compaction: >= $it%") }
    if (spec.layerCriteria.isNotEmpty()) {
        lines.add("Layer Criteria: " + spec.layerCriteria.entries.joinToString("; ") { "${it.key} >= ${it.value}%" })
    }
    spec.liftThicknessNote?.let { lines.add("Lift Thickness: $it") }
    spec.testingFrequencyNote?.let { lines.add("Testing Frequency: $it") }
    spec.moistureToleranceNote?.let { lines.add("Moisture Tolerance: $it") }
    if (spec.summaryNotes.isNotBlank()) {
        lines.add("Summary: ${spec.summaryNotes}")
    }
    return lines.joinToString("\n")
}

internal fun mergeScannedRequestIntoForm(
    prev: FdtEntryFormState,
    scanned: ScannedFdtRequestPage,
    project: FdtProject?
): FdtEntryFormState {
    val nextLayer = scanned.layerReference ?: prev.layerReference
    val nextMddStr = scanned.mdd?.toString() ?: prev.mdd
    val nextMdd = nextMddStr.toDoubleOrNull()
    val threshold = FdtCalculations.resolveAcceptanceThreshold(project, nextLayer) ?: scanned.specRequiredPct
    val nextZone = scanned.zone ?: prev.zone
    val nextSheetNo = scanned.sheetNo ?: prev.sheetNo
    val nextTrenchNo = scanned.trenchNo ?: prev.trenchNo

    val mergedSpots = if (scanned.spots.isNotEmpty()) {
        scanned.spots.mapIndexed { idx, s ->
            val effMdd = FdtCalculations.validPositiveDoubleOrNull(s.mddOverride)
                ?: FdtCalculations.validPositiveDoubleOrNull(nextMdd)
            val cleanWet = FdtCalculations.validPositiveDoubleOrNull(s.wetDensity)
            val cleanFdd = FdtCalculations.validPositiveDoubleOrNull(s.fieldDryDensity)
                ?: FdtCalculations.calculateDryDensity(cleanWet, s.moistureContentPct)
            val effComp = FdtCalculations.validPositiveDoubleOrNull(s.compactionPct)
                ?: FdtCalculations.calculateCompactionPct(cleanFdd, effMdd)
            val manualHint = if (s.manualAssessed) s.resultEnum else FdtResult.PENDING
            val (evalRes, manual) = FdtCalculations.evaluateSpotResult(effComp, threshold, manualHint)
            s.copy(
                wetDensity = cleanWet,
                fieldDryDensity = cleanFdd,
                compactionPct = effComp,
                result = evalRes.name,
                manualAssessed = manual,
                zone = s.zone.ifBlank { nextZone },
                sheetNo = s.sheetNo.ifBlank { nextSheetNo },
                trenchNo = s.trenchNo.ifBlank { nextTrenchNo },
                testNo = s.testNo ?: (idx + 1)
            )
        }
    } else {
        prev.spots
    }

    val nextReqCount = scanned.requiredTests?.toString()
        ?: if (scanned.spots.isNotEmpty()) scanned.spots.size.toString() else prev.requiredTests

    return prev.copy(
        projectName = scanned.projectName?.takeIf { it.isNotBlank() } ?: prev.projectName,
        testingDate = scanned.testingDate ?: prev.testingDate,
        wirNumber = scanned.wirNumber ?: prev.wirNumber,
        senderRefNumber = scanned.senderRefNumber ?: prev.senderRefNumber,
        contractorRefNote = scanned.contractorRefNumber ?: prev.contractorRefNote,
        isManualRefOverride = if (scanned.senderRefNumber != null) true else prev.isManualRefOverride,
        groupingType = if (scanned.packageName.isNullOrBlank() && !scanned.zone.isNullOrBlank()) "Zone"
            else if (scanned.packageName.isNullOrBlank() && !scanned.sheetNo.isNullOrBlank()) "Sheet"
            else prev.groupingType,
        packageName = scanned.packageName ?: scanned.zone ?: scanned.sheetNo ?: prev.packageName,
        roadStructure = scanned.roadStructure ?: prev.roadStructure,
        testLocation = scanned.testLocation ?: prev.testLocation,
        chainageFrom = scanned.chainageFrom ?: prev.chainageFrom,
        chainageTo = scanned.chainageTo ?: prev.chainageTo,
        side = scanned.side ?: prev.side,
        zone = nextZone,
        sheetNo = nextSheetNo,
        trenchNo = nextTrenchNo,
        layerReference = nextLayer,
        soilType = prev.soilType.ifBlank { nextLayer },
        layerRefNo = scanned.layerRefNo ?: prev.layerRefNo,
        layerThicknessMm = scanned.layerThicknessMm?.toInt()?.toString() ?: prev.layerThicknessMm,
        mdd = nextMddStr,
        omc = scanned.omc?.toString() ?: prev.omc,
        acceptanceThreshold = threshold?.toString() ?: prev.acceptanceThreshold,
        isAcceptanceThresholdCustom = scanned.specRequiredPct != null || prev.isAcceptanceThresholdCustom,
        requiredTests = nextReqCount,
        remarks = scanned.remarks ?: prev.remarks,
        spots = mergedSpots
    )
}
