package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AttachmentKind
import com.example.model.DashboardMetrics
import com.example.model.FdtAlertItem
import com.example.model.FdtFilters
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FieldDensityTestSummary
import com.example.model.RegisterDocVisibilityFilter
import com.example.data.SandConeCalibration
import com.example.ui.DataUiState
import com.example.ui.buildDashboardFilterScopeNote
import com.example.ui.components.CalibrationExpiryStatus
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.SitePhotoUtils
import com.example.ui.components.evaluateCalibrationExpiry
import com.example.ui.theme.FailRed
import com.example.ui.theme.Navy800
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    projectsState: DataUiState<List<FdtProject>>,
    activeProject: FdtProject?,
    recordsState: DataUiState<List<FdtRecord>>,
    metrics: DashboardMetrics,
    automaticAlerts: List<FdtAlertItem> = emptyList(),
    fieldDensitySummary: FieldDensityTestSummary = FieldDensityTestSummary(),
    filters: FdtFilters,
    filteredRecordsCount: Int = metrics.totalFdtReferences,
    totalRecordsCount: Int = filteredRecordsCount,
    availableLocations: List<String> = emptyList(),
    userId: String,
    userEmail: String = "",
    isBusy: Boolean,
    isOnline: Boolean = true,
    isGuestMode: Boolean = false,
    pendingSyncCount: Int = 0,
    isBackupStale: Boolean = false,
    lastBackupAtDisplay: String? = null,
    sandConeCalibrations: List<SandConeCalibration> = emptyList(),
    onBackupToMail: () -> Unit = {},
    onBackupToDrive: () -> Unit = {},
    onOpenCalibrationLog: () -> Unit = {},
    onSelectProject: (String) -> Unit,
    onCreateProject: () -> Unit,
    onNewFdt: () -> Unit,
    onOpenRecordDetail: (FdtRecord) -> Unit = {},
    onOpenRecordById: (String) -> Unit = {},
    onOpenQuickFieldForm: () -> Unit = {},
    onOpenDataEntry: () -> Unit = {},
    onEditFdt: (FdtRecord) -> Unit = {},
    onDeleteFdt: (FdtRecord, String) -> Unit = { _, _ -> },
    onExportSinglePdf: (FdtRecord) -> Unit = {},
    onShareRecentPdf: () -> Unit = {},
    onExportFiltered: (String) -> Unit = {},
    onOpenSpecScanner: () -> Unit = {},
    onOpenLaboratory: () -> Unit = {},
    onOpenAi: () -> Unit,
    onOpenRegister: () -> Unit,
    onOpenTestRegister22: () -> Unit = {},
    onOpenTrends: () -> Unit = {},
    onOpenWetDensityCalc: () -> Unit = {},
    onOpenMaterialTesting: () -> Unit = {},
    onManualSync: () -> Unit = {},
    onAttachNoteSketchToRecord: (FdtRecord, String, String, AttachmentKind) -> Unit = { _, _, _, _ -> },
    onCreateRetest: (FdtRecord) -> Unit,
    onUpdateFilters: ((FdtFilters) -> FdtFilters) -> Unit,
    onClearFilters: () -> Unit,
    onFilterAndOpenRegister: ((FdtFilters) -> FdtFilters) -> Unit = {}
) {
    val context = LocalContext.current
    var showFiltersPanel by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var attachTargetRecord by remember { mutableStateOf<FdtRecord?>(null) }
    var galleryTargetRecord by remember { mutableStateOf<FdtRecord?>(null) }
    var deleteConfirmRecord by remember { mutableStateOf<FdtRecord?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val rec = galleryTargetRecord
        galleryTargetRecord = null
        if (uri != null && rec != null) {
            val dataUri = SitePhotoUtils.compressUriToDataUri(
                context = context,
                uri = uri,
                kind = AttachmentKind.HANDWRITTEN_NOTE,
                enhanceContrast = true
            )
            if (dataUri != null) {
                onAttachNoteSketchToRecord(rec, dataUri, "Field Note / Sketch", AttachmentKind.HANDWRITTEN_NOTE)
            }
        }
    }

    val projects = (projectsState as? DataUiState.Success)?.data ?: emptyList()

    if (projectsState is DataUiState.Loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Loading workspace...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val role = activeProject?.roleFor(userId)
    val canEditFdt = role?.canEditFdt != false
    val sourceLabel = when {
        isGuestMode -> "Local Offline Workspace"
        isOnline -> "Firestore Live Sync"
        else -> "Offline Cache (Auto-Sync)"
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWideLayout = maxWidth >= 840.dp
        val horizPad = if (isWideLayout) 16.dp else 12.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1120.dp),
            contentPadding = PaddingValues(start = horizPad, top = 12.dp, end = horizPad, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Top Search & Filter Bar (Site Location, Date, or Reference)
            if (projects.isNotEmpty() || totalRecordsCount > 0) {
                item {
                    DashboardSearchAndFilterBar(
                        filters = filters,
                        availableLocations = availableLocations,
                        filteredCount = filteredRecordsCount,
                        totalCount = totalRecordsCount,
                        showAdvancedFilters = showFiltersPanel,
                        onToggleAdvancedFilters = { showFiltersPanel = !showFiltersPanel },
                        onUpdateFilters = onUpdateFilters,
                        onClearFilters = onClearFilters
                    )
                }

                item {
                    AnimatedVisibility(visible = showFiltersPanel) {
                        DashboardAdvancedFiltersCard(
                            activeProject = activeProject,
                            filters = filters,
                            onUpdateFilters = onUpdateFilters,
                            onClearFilters = onClearFilters
                        )
                    }
                }
            }

            // 2. Project Header / Empty Welcome Banner
            item {
                if (projects.isEmpty()) {
                    DashboardWelcomeEmptyHero(
                        isGuestMode = isGuestMode,
                        isBusy = isBusy,
                        onNewFdt = onNewFdt,
                        onCreateProject = onCreateProject
                    )
                } else {
                    DashboardActiveProjectHero(
                        projects = projects,
                        activeProject = activeProject,
                        role = role,
                        canEditFdt = canEditFdt,
                        filters = filters,
                        showFiltersPanel = showFiltersPanel,
                        isOnline = isOnline,
                        isGuestMode = isGuestMode,
                        pendingSyncCount = pendingSyncCount,
                        onSelectProject = onSelectProject,
                        onToggleFiltersPanel = { showFiltersPanel = !showFiltersPanel },
                        onNewFdt = onNewFdt,
                        onOpenAi = onOpenAi
                    )
                }
            }

            // 3. Quick Engineering Tools Bar
            item {
                DashboardQuickToolsStrip(
                    isBusy = isBusy,
                    hasRecentTests = fieldDensitySummary.recentTests.isNotEmpty(),
                    hasActiveProject = activeProject != null,
                    filteredRecordsCount = filteredRecordsCount,
                    onOpenQuickFieldForm = onOpenQuickFieldForm,
                    onOpenDataEntry = onOpenDataEntry,
                    onOpenWetDensityCalc = onOpenWetDensityCalc,
                    onShareRecentPdf = onShareRecentPdf,
                    onOpenExportSheet = { showExportSheet = true },
                    onOpenSpecScanner = onOpenSpecScanner,
                    onOpenTrends = onOpenTrends,
                    onOpenTestRegister22 = onOpenTestRegister22,
                    onOpenMaterialTesting = onOpenMaterialTesting
                )
            }

            // 4. Offline Persistence Banner
            if (!isOnline && !isGuestMode) {
                item {
                    DashboardOfflineSyncBanner(
                        pendingSyncCount = pendingSyncCount,
                        onManualSync = onManualSync
                    )
                }
            }

            // 4b. 24-Hour Backup Stale Reminder Banner
            if (isBackupStale && activeProject != null) {
                item(key = "backup_stale_banner") {
                    var dismissed by remember(activeProject.id, lastBackupAtDisplay) { mutableStateOf(false) }
                    if (!dismissed) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_backup_stale_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Default.Backup,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Column {
                                            Text(
                                                "Backup Overdue (>24h)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                            Text(
                                                lastBackupAtDisplay?.let { "Last backup: $it" }
                                                    ?: "No verified backup saved for this project yet.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                    TextButton(onClick = { dismissed = true }) {
                                        Text("Later")
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onBackupToMail,
                                        modifier = Modifier.weight(1f).testTag("stale_banner_mail_btn")
                                    ) {
                                        Icon(Icons.Default.Email, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Backup Mail", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = onBackupToDrive,
                                        modifier = Modifier.weight(1f).testTag("stale_banner_drive_btn")
                                    ) {
                                        Icon(Icons.Default.CloudDone, contentDescription = null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Backup Drive", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4c. Calibration Expiry Warning Banner
            val calibrationAlerts = sandConeCalibrations.filter {
                evaluateCalibrationExpiry(it.expiryDate) != CalibrationExpiryStatus.VALID
            }
            if (calibrationAlerts.isNotEmpty()) {
                item(key = "calibration_expiry_banner") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_calibration_alert_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Column {
                                    Text(
                                        "Sand Cone Calibration Alert",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        "${calibrationAlerts.size} cone(s) expired or expiring within 7 days: ${calibrationAlerts.joinToString { it.apparatusId }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                            TextButton(onClick = onOpenCalibrationLog) {
                                Text("Log")
                            }
                        }
                    }
                }
            }

            // 4d. My Assigned Chainages & WIRs Card
            val allAssignments = activeProject?.chainageAssignments.orEmpty()
            if (allAssignments.isNotEmpty()) {
                val myEmailLower = userEmail.trim().lowercase()
                val myAssignments = allAssignments.entries.filter { (_, assignedEmail) ->
                    myEmailLower.isNotBlank() && assignedEmail.trim().lowercase() == myEmailLower
                }
                val displayAssignments = if (myAssignments.isNotEmpty()) myAssignments else allAssignments.entries.take(5).toList()
                item(key = "my_assigned_chainages_card") {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_assigned_chainages_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.AssignmentInd,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        if (myAssignments.isNotEmpty()) "My Assigned Chainages & WIRs (${myAssignments.size})"
                                        else "Team Chainage & WIR Assignments (${allAssignments.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                TextButton(onClick = onNewFdt) {
                                    Text("Log Test")
                                }
                            }
                            displayAssignments.forEach { (section, assignee) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        section,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        if (assignee.equals(myEmailLower, ignoreCase = true)) "Assigned to you" else assignee,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Responsive Body: Two-Column on Tablet/Desktop, Prioritized Field Feed on Phone
            if (isWideLayout) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1.15f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            RecentFieldDensityTestsSummaryCard(
                                summary = fieldDensitySummary,
                                sourceLabel = sourceLabel,
                                isLoading = recordsState is DataUiState.Loading,
                                errorMessage = (recordsState as? DataUiState.Error)?.message,
                                canEditFdt = canEditFdt,
                                hasActiveFilters = filters.hasActiveFilters(),
                                isBusy = isBusy,
                                onNewFdt = onNewFdt,
                                onOpenRegister = onOpenRegister,
                                onClearFilters = onClearFilters,
                                onShareRecentPdf = onShareRecentPdf
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    metrics.recentEntries.forEach { rec ->
                                        RecentFdtRecordCard(
                                            rec = rec,
                                            canAttachNote = role?.canEditFdt == true && rec.sitePhotos.size < 20,
                                            canDelete = canEditFdt,
                                            onViewDetails = { onOpenRecordDetail(rec) },
                                            onEdit = { onEditFdt(rec) },
                                            onAttachNote = { attachTargetRecord = rec },
                                            onExportPdf = { onExportSinglePdf(rec) },
                                            onDelete = { deleteConfirmRecord = rec }
                                        )
                                    }
                                }
                            }
                            if (automaticAlerts.isNotEmpty()) {
                                DashboardAutomaticAlertsCard(
                                    alerts = automaticAlerts,
                                    onOpenRecordById = onOpenRecordById
                                )
                            }
                            if (metrics.failedAlerts.isNotEmpty()) {
                                DashboardFailedAlertsCard(
                                    failedAlerts = metrics.failedAlerts,
                                    canEditFdt = role?.canEditFdt == true,
                                    onCreateRetest = onCreateRetest
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(0.85f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            DashboardKpiOverviewGrid(
                                metrics = metrics,
                                onOpenLaboratory = onOpenLaboratory,
                                onFilterByResult = { res ->
                                    onFilterAndOpenRegister { it.copy(resultFilter = res, docVisibilityFilter = RegisterDocVisibilityFilter.ALL_REPORTS) }
                                },
                                onFilterByDocVisibility = { docVis ->
                                    onFilterAndOpenRegister { it.copy(docVisibilityFilter = docVis, resultFilter = null) }
                                }
                            )
                            DashboardResultsAndTrendsCard(metrics = metrics)
                            DashboardLocationBreakdownCard(metrics = metrics)
                            DashboardPackageBreakdownCard(metrics = metrics)
                        }
                    }
                }
            } else {
                item {
                    DashboardKpiOverviewGrid(
                        metrics = metrics,
                        onOpenLaboratory = onOpenLaboratory,
                        onFilterByResult = { res ->
                            onFilterAndOpenRegister { it.copy(resultFilter = res, docVisibilityFilter = RegisterDocVisibilityFilter.ALL_REPORTS) }
                        },
                        onFilterByDocVisibility = { docVis ->
                            onFilterAndOpenRegister { it.copy(docVisibilityFilter = docVis, resultFilter = null) }
                        }
                    )
                }

                item {
                    RecentFieldDensityTestsSummaryCard(
                        summary = fieldDensitySummary,
                        sourceLabel = sourceLabel,
                        isLoading = recordsState is DataUiState.Loading,
                        errorMessage = (recordsState as? DataUiState.Error)?.message,
                        canEditFdt = canEditFdt,
                        hasActiveFilters = filters.hasActiveFilters(),
                        isBusy = isBusy,
                        onNewFdt = onNewFdt,
                        onOpenRegister = onOpenRegister,
                        onClearFilters = onClearFilters,
                        onShareRecentPdf = onShareRecentPdf
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            metrics.recentEntries.forEach { rec ->
                                RecentFdtRecordCard(
                                    rec = rec,
                                    canAttachNote = role?.canEditFdt == true && rec.sitePhotos.size < 20,
                                    canDelete = canEditFdt,
                                    onViewDetails = { onOpenRecordDetail(rec) },
                                    onEdit = { onEditFdt(rec) },
                                    onAttachNote = { attachTargetRecord = rec },
                                    onExportPdf = { onExportSinglePdf(rec) },
                                    onDelete = { deleteConfirmRecord = rec }
                                )
                            }
                        }
                    }
                }

                if (automaticAlerts.isNotEmpty()) {
                    item {
                        DashboardAutomaticAlertsCard(
                            alerts = automaticAlerts,
                            onOpenRecordById = onOpenRecordById
                        )
                    }
                }

                if (metrics.failedAlerts.isNotEmpty()) {
                    item {
                        DashboardFailedAlertsCard(
                            failedAlerts = metrics.failedAlerts,
                            canEditFdt = role?.canEditFdt == true,
                            onCreateRetest = onCreateRetest
                        )
                    }
                }

                item { DashboardResultsAndTrendsCard(metrics = metrics) }
                item { DashboardLocationBreakdownCard(metrics = metrics) }
                item { DashboardPackageBreakdownCard(metrics = metrics) }
            }
        }
    }

    if (showExportSheet) {
        DashboardExportBottomSheet(
            activeProject = activeProject,
            filters = filters,
            filteredRecordsCount = filteredRecordsCount,
            hasRecentTests = fieldDensitySummary.recentTests.isNotEmpty(),
            isBusy = isBusy,
            onDismiss = { showExportSheet = false },
            onShareRecentPdf = onShareRecentPdf,
            onExportFiltered = onExportFiltered
        )
    }

    attachTargetRecord?.let { targetRec ->
        CameraCaptureDialog(
            initialKind = AttachmentKind.HANDWRITTEN_NOTE,
            allowKindSelection = true,
            targetRecordLabel = "Attach to ${targetRec.senderRefNumber}",
            onDismiss = { attachTargetRecord = null },
            onPhotoCaptured = { dataUri, caption, kind ->
                attachTargetRecord = null
                onAttachNoteSketchToRecord(targetRec, dataUri, caption, kind)
            },
            onPickFromGallery = {
                galleryTargetRecord = targetRec
                attachTargetRecord = null
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }

    deleteConfirmRecord?.let { recToDelete ->
        AlertDialog(
            onDismissRequest = { deleteConfirmRecord = null },
            title = { Text("Archive FDT Record?") },
            text = {
                Text(
                    "Archive ${recToDelete.senderRefNumber} (${recToDelete.resolvedLocation()}) from the active register and dashboard summary?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteConfirmRecord = null
                        onDeleteFdt(recToDelete, "Archived from Dashboard")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FailRed, contentColor = PureWhite)
                ) {
                    Text("Archive")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmRecord = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardExportBottomSheet(
    activeProject: FdtProject?,
    filters: FdtFilters,
    filteredRecordsCount: Int,
    hasRecentTests: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onShareRecentPdf: () -> Unit,
    onExportFiltered: (String) -> Unit
) {
    val scopeNote = buildDashboardFilterScopeNote(filters)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("dashboard_export_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Export Filtered FDT Records",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${activeProject?.projectName ?: "Active Project"} • $filteredRecordsCount FDT reference(s)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = scopeNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onShareRecentPdf()
                },
                enabled = !isBusy && hasRecentTests,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("export_recent_summary_pdf_btn")
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Share Recent FDT Summary (PDF)")
            }

            Button(
                onClick = {
                    onDismiss()
                    onExportFiltered("PDF")
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("export_filtered_pdf_btn")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Export Register as PDF")
            }

            Button(
                onClick = {
                    onDismiss()
                    onExportFiltered("XLSX")
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("export_filtered_xlsx_btn")
            ) {
                Icon(Icons.Default.TableChart, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Export Current View as Excel (.xlsx)")
            }

            Button(
                onClick = {
                    onDismiss()
                    onExportFiltered("DOCX")
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("export_filtered_docx_btn")
            ) {
                Icon(Icons.Default.Description, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Export Current View as Word (.docx)")
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onExportFiltered("CSV")
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("export_filtered_csv_btn")
            ) {
                Icon(Icons.Default.TableChart, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Export Current View as CSV")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
