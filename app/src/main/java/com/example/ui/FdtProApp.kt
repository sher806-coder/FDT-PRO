package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import com.example.ui.components.SandConeCalibrationDialog
import com.example.ui.screens.AppLockGateScreen
import com.example.ui.screens.DeleteAccountConfirmDialog
import com.example.ui.screens.PrivacyPolicyDialog
import com.example.ui.theme.AppThemeMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiAssistantRepository
import com.example.data.FirestoreFdtRepository
import com.example.data.LocalGuestFdtRepository
import com.example.data.NetworkMonitor
import com.example.data.UserPreferences
import com.example.firebase.FirestoreProvider
import com.example.model.FdtTestCategory
import com.example.model.ProjectRole
import com.example.ui.components.AdMobBanner
import com.example.ui.components.SyncStatusChip
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DataEntryScreen
import com.example.ui.screens.FailedRetestScreen
import com.example.ui.screens.FdtDetailScreen
import com.example.ui.screens.FdtEntryScreen
import com.example.ui.screens.FieldDensityFormScreen
import com.example.ui.screens.ImportModuleScreen
import com.example.ui.screens.LabAndMaterialsScreen
import com.example.ui.screens.LabHubTab
import com.example.ui.screens.LaboratoryScreen
import com.example.ui.screens.MasterRegisterScreen
import com.example.ui.screens.MaterialTestingScreen
import com.example.ui.screens.ProjectsAndAdminScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SummaryTrendsScreen
import com.example.ui.screens.TeamChatScreen
import com.example.ui.screens.TestRegisterScreen
import com.example.ui.screens.UnifiedEntryMode
import com.example.ui.screens.UnifiedFdtEntryScreen
import com.example.ui.screens.UnifiedRegisterScreen
import com.example.ui.screens.UnifiedRegisterTab
import com.example.ui.screens.WetDensityCalculatorScreen
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PendingOrange
import com.example.ui.theme.PendingOrangeContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class FdtDestination(
    val route: String,
    val label: String,
    val pageTitle: String,
    val icon: ImageVector,
    val testTag: String
) {
    DASHBOARD("dashboard", "Dashboard", "FDT Pro", Icons.Default.Dashboard, "nav_dashboard"),
    REGISTER("register", "Register", "FDT Register", Icons.AutoMirrored.Filled.Assignment, "nav_register"),
    TEST_REGISTER("test_register", "Full Reg", "Complete FDT Register", Icons.Default.TableChart, "nav_test_register"),
    ENTRY("entry", "New FDT", "New FDT Entry", Icons.Default.AddCircle, "nav_entry"),
    WET_CALC("wet_calc", "Inside Wet", "Inside Wet Density Calculator", Icons.Default.Calculate, "nav_wet_calc"),
    MATERIAL_TESTING("material_testing", "Materials", "Material Testing & Quality Register", Icons.Default.Science, "nav_material_testing"),
    LABORATORY("laboratory", "Lab", "Laboratory Reports", Icons.Default.Science, "nav_laboratory"),
    RETESTS("retests", "Failed", "Failed & Retests", Icons.Default.Replay, "nav_retests"),
    SUMMARY("summary", "Trends", "Density & Moisture Trends", Icons.Default.Insights, "nav_summary"),
    IMPORT("import", "Import", "Import & WIR Scanner", Icons.Default.UploadFile, "nav_import"),
    REPORTS("reports", "Reports", "Reports & Exports", Icons.Default.Assessment, "nav_reports"),
    AI("ai", "AI", "FDT AI Assistant", Icons.Default.AutoAwesome, "nav_ai"),
    ADMIN("admin", "Projects", "Projects & Settings", Icons.Default.Settings, "nav_admin"),
    DATA_ENTRY("data_entry", "Data Entry", "Sand Cone & Nuclear Data Entry", Icons.Default.Sensors, "nav_data_entry"),
    FIELD_FORM("field_form", "Field Test", "Quick Field Density Test", Icons.Default.PostAdd, "nav_field_form"),
    TEAM_CHAT("team_chat", "Lab Chat", "Site & Lab Activity Chat", Icons.Default.Forum, "nav_team_chat"),
    DETAIL("detail", "FDT Detail", "FDT Test Details", Icons.Default.Visibility, "nav_detail")
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { UserPreferences(context) }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user != null) {
        key(user.uid) {
            FdtAuthenticatedShell(
                uid = user.uid,
                displayName = user.displayName ?: user.email?.substringBefore("@") ?: "QA/QC Engineer",
                email = user.email ?: "",
                photoUrl = user.photoUrl?.toString(),
                isGuestMode = false,
                onSignOut = {
                    withContext(NonCancellable) {
                        prefs.setGuestSession(false)
                        auth.signOut()
                    }
                }
            )
        }
    } else {
        LaunchedEffect(Unit) {
            prefs.setGuestSession(false)
        }
        AuthScreen()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FdtAuthenticatedShell(
    uid: String,
    displayName: String,
    email: String,
    photoUrl: String?,
    isGuestMode: Boolean,
    onSignOut: suspend () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val viewModel: FdtViewModel = viewModel(
        key = if (isGuestMode) "guest_$uid" else uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val netMonitor = NetworkMonitor(app)
                val firestoreDb = if (isGuestMode) null else FirestoreProvider.getInstance(app)
                val repo = if (isGuestMode) {
                    LocalGuestFdtRepository(app)
                } else {
                    FirestoreFdtRepository(firestoreDb!!, Firebase.auth, netMonitor)
                }
                FdtViewModel(
                    repository = repo,
                    aiRepository = AiAssistantRepository(),
                    prefs = UserPreferences(app),
                    networkMonitor = netMonitor,
                    currentUserId = uid,
                    userDisplayName = displayName,
                    userEmail = email,
                    userPhotoUrl = photoUrl,
                    isGuestMode = isGuestMode,
                    firestoreDb = firestoreDb,
                    firebaseAuth = if (isGuestMode) null else Firebase.auth,
                    appContext = app.applicationContext
                )
            }
        }
    )

    var currentDest by remember { mutableStateOf(FdtDestination.DASHBOARD) }
    var activeEntryMode by remember { mutableStateOf(UnifiedEntryMode.FULL_FORM) }
    var activeRegisterTab by remember { mutableStateOf(UnifiedRegisterTab.STANDARD) }
    var activeLabTab by remember { mutableStateOf(LabHubTab.FDT_LAB_REPORTS) }
    var selectedDetailRecordId by remember { mutableStateOf<String?>(null) }
    var adminInitialTab by remember { mutableIntStateOf(0) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSyncBackupDialog by remember { mutableStateOf(false) }
    var showAlertsDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showCalibrationDialog by remember { mutableStateOf(false) }
    var isSessionUnlocked by remember(uid) { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val driveBackupSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.createGoogleDriveBackupZip(context, uri, shareToDrive = false)
        }
    }

    val driveFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.saveDriveBackupFolder(context, uri)
        }
    }

    val driveBackupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreGoogleDriveBackupZip(context, uri)
        }
    }

    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val dataSyncStatus by viewModel.dataSyncStatus.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val recordsState by viewModel.recordsState.collectAsStateWithLifecycle()
    val allRecords = (recordsState as? DataUiState.Success)?.data ?: emptyList()
    val filteredRecords by viewModel.filteredRecords.collectAsStateWithLifecycle()
    val availableLocations by viewModel.availableLocations.collectAsStateWithLifecycle()
    val availableEngineers by viewModel.availableEngineers.collectAsStateWithLifecycle()
    val driveBackupFolderName by viewModel.driveBackupFolderName.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val automaticAlerts by viewModel.automaticAlerts.collectAsStateWithLifecycle()
    val fieldDensitySummary by viewModel.fieldDensitySummary.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val entryForm by viewModel.entryForm.collectAsStateWithLifecycle()
    val pendingNewEntryScanPrompt by viewModel.pendingNewEntryScanPrompt.collectAsStateWithLifecycle()
    val requestScanState by viewModel.requestScanState.collectAsStateWithLifecycle()
    val labScanState by viewModel.labScanState.collectAsStateWithLifecycle()
    val correctiveActionAiState by viewModel.correctiveActionAiState.collectAsStateWithLifecycle()
    val pendingLabUploadRecord by viewModel.pendingLabReportUploadPrompt.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val importBatches by viewModel.importBatches.collectAsStateWithLifecycle()
    val wirEntries by viewModel.wirEntries.collectAsStateWithLifecycle()
    val materialTestingRequests by viewModel.materialTestingRequests.collectAsStateWithLifecycle()
    val fdtMaterialQualityRegister by viewModel.fdtMaterialQualityRegister.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val popupNotificationsEnabled by viewModel.popupNotificationsEnabled.collectAsStateWithLifecycle()
    val activePopupNotification by viewModel.activePopupNotification.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val specScanState by viewModel.specScanState.collectAsStateWithLifecycle()
    val savedSpecSummary by viewModel.activeProjectSpecSummary.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiStreamingText by viewModel.aiStreamingText.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val lastExportedFile by viewModel.lastExportedFile.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val appLockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    val proctorPresets by viewModel.proctorPresets.collectAsStateWithLifecycle()
    val sandConeCalibrations by viewModel.sandConeCalibrations.collectAsStateWithLifecycle()
    val isBackupStale by viewModel.isBackupStale.collectAsStateWithLifecycle()

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    if (appLockEnabled && !isSessionUnlocked) {
        AppLockGateScreen(
            userEmail = email,
            onVerifyPin = { pin -> viewModel.verifyAppLockPin(pin) },
            onUnlocked = { isSessionUnlocked = true },
            onSignOut = { scope.launch { onSignOut() } }
        )
        return
    }

    if (currentDest != FdtDestination.DASHBOARD) {
        BackHandler {
            currentDest = FdtDestination.DASHBOARD
        }
    }

    val primaryDestinations = listOf(
        FdtDestination.DASHBOARD,
        FdtDestination.REGISTER,
        FdtDestination.LABORATORY,
        FdtDestination.REPORTS,
        FdtDestination.ADMIN
    )

    val isSecondaryScreen = currentDest !in primaryDestinations

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        if (isSecondaryScreen) {
                            IconButton(
                                onClick = { currentDest = FdtDestination.DASHBOARD },
                                modifier = Modifier.testTag("topbar_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Dashboard"
                                )
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = currentDest.pageTitle,
                                style = if (useRail) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeProject?.let { "${it.projectName} • ${it.contractNumber}" }
                                    ?: "Field Density QA/QC Workspace",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Navy900,
                        navigationIconContentColor = PureWhite,
                        titleContentColor = PureWhite,
                        actionIconContentColor = PureWhite
                    ),
                    actions = {
                        SyncStatusChip(
                            isOnline = isOnline,
                            pendingCount = pendingSyncCount,
                            pendingMaterialCount = dataSyncStatus.pendingMaterialReports,
                            isGuestMode = isGuestMode,
                            lastBackupLabel = dataSyncStatus.lastBackupAtDisplay,
                            compact = !useRail,
                            onClick = { showSyncBackupDialog = true }
                        )
                        if (useRail) {
                            Spacer(Modifier.width(4.dp))
                        }
                        IconButton(
                            onClick = { showAlertsDialog = true },
                            modifier = Modifier.testTag("topbar_alerts_btn")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (automaticAlerts.isNotEmpty()) {
                                        Badge {
                                            Text(
                                                text = if (automaticAlerts.size > 99) "99+" else automaticAlerts.size.toString()
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Field Alerts (${automaticAlerts.size})")
                            }
                        }
                        if (useRail) {
                            IconButton(
                                onClick = { currentDest = FdtDestination.TEAM_CHAT },
                                modifier = Modifier.testTag("topbar_chat_btn")
                            ) {
                                Icon(Icons.Default.Forum, contentDescription = "Site & Lab Activity Chat")
                            }
                            IconButton(
                                onClick = { currentDest = FdtDestination.AI },
                                modifier = Modifier.testTag("topbar_ai_btn")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "FDT AI Assistant")
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.testTag("topbar_more_btn")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More tools")
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                if (!useRail) {
                                    DropdownMenuItem(
                                        text = { Text("Site & Lab Chat") },
                                        leadingIcon = { Icon(Icons.Default.Forum, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            currentDest = FdtDestination.TEAM_CHAT
                                        },
                                        modifier = Modifier.testTag("topbar_chat_btn")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("FDT AI Assistant") },
                                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            currentDest = FdtDestination.AI
                                        },
                                        modifier = Modifier.testTag("topbar_ai_btn")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Sync & Backup Status") },
                                        leadingIcon = { Icon(Icons.Default.Backup, contentDescription = null) },
                                        onClick = {
                                            showMoreMenu = false
                                            showSyncBackupDialog = true
                                        },
                                        modifier = Modifier.testTag("topbar_sync_backup_btn")
                                    )
                                    HorizontalDivider()
                                }
                                DropdownMenuItem(
                                    text = { Text("Density & Moisture Trends") },
                                    leadingIcon = { Icon(Icons.Default.Insights, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        currentDest = FdtDestination.SUMMARY
                                    },
                                    modifier = Modifier.testTag("topbar_summary_btn")
                                )
                                DropdownMenuItem(
                                    text = { Text("Import & WIR Scanner") },
                                    leadingIcon = { Icon(Icons.Default.UploadFile, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        currentDest = FdtDestination.IMPORT
                                    },
                                    modifier = Modifier.testTag("topbar_import_btn")
                                )
                                DropdownMenuItem(
                                    text = { Text("Email Daily Team Digest") },
                                    leadingIcon = { Icon(Icons.Default.Backup, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.shareDailyTeamDigest(context)
                                    },
                                    modifier = Modifier.testTag("topbar_daily_digest_btn")
                                )
                                DropdownMenuItem(
                                    text = { Text("Play Store & AdMob Readiness") },
                                    leadingIcon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        adminInitialTab = 0
                                        currentDest = FdtDestination.ADMIN
                                    },
                                    modifier = Modifier.testTag("topbar_admin_btn")
                                )
                                DropdownMenuItem(
                                    text = { Text("Theme: ${themeMode.label}") },
                                    leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null) },
                                    onClick = {
                                        val all = AppThemeMode.entries
                                        val next = all[(all.indexOf(themeMode) + 1) % all.size]
                                        viewModel.setThemeMode(next)
                                        showMoreMenu = false
                                    },
                                    modifier = Modifier.testTag("topbar_theme_cycle_btn")
                                )
                                DropdownMenuItem(
                                    text = { Text("Privacy Policy & Ad Disclosure") },
                                    leadingIcon = { Icon(Icons.Default.PrivacyTip, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showPrivacyPolicyDialog = true
                                    },
                                    modifier = Modifier.testTag("topbar_privacy_policy_btn")
                                )
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                val role = activeProject?.roleFor(uid)
                val canAdd = role == null || role.canEditFdt || role.canRaiseFdtRequest
                if (canAdd && (currentDest == FdtDestination.DASHBOARD || currentDest == FdtDestination.REGISTER)) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            viewModel.prepareNewEntry(promptRequestScan = false)
                            currentDest = FdtDestination.ENTRY
                        },
                        icon = { Icon(Icons.Default.Add, contentDescription = "New Test") },
                        text = { Text(if (role?.canEditFdt == false && role.canRaiseFdtRequest) "Raise FDT" else "New Test", fontWeight = FontWeight.Bold) },
                        containerColor = PrimaryBlue,
                        contentColor = PureWhite,
                        modifier = Modifier.testTag("fab_add_fdt")
                    )
                }
            },
            bottomBar = {
                val showBannerAd = currentDest in setOf(
                    FdtDestination.DASHBOARD,
                    FdtDestination.REGISTER,
                    FdtDestination.TEST_REGISTER,
                    FdtDestination.LABORATORY,
                    FdtDestination.MATERIAL_TESTING,
                    FdtDestination.SUMMARY,
                    FdtDestination.REPORTS
                )
                if (!useRail) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (showBannerAd) {
                            AdMobBanner()
                        }
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            primaryDestinations.forEach { dest ->
                                NavigationBarItem(
                                    selected = currentDest == dest,
                                    onClick = {
                                        if (dest == FdtDestination.ENTRY && currentDest != FdtDestination.ENTRY) {
                                            viewModel.prepareNewEntry(promptRequestScan = false)
                                        }
                                        currentDest = dest
                                    },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    val railDestinations = listOf(
                        FdtDestination.DASHBOARD,
                        FdtDestination.REGISTER,
                        FdtDestination.ENTRY,
                        FdtDestination.LABORATORY,
                        FdtDestination.SUMMARY,
                        FdtDestination.IMPORT,
                        FdtDestination.REPORTS,
                        FdtDestination.TEAM_CHAT,
                        FdtDestination.ADMIN
                    )
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        railDestinations.forEach { dest ->
                            val isSelected = when (dest) {
                                FdtDestination.REGISTER -> currentDest == FdtDestination.REGISTER ||
                                    currentDest == FdtDestination.TEST_REGISTER ||
                                    currentDest == FdtDestination.RETESTS
                                FdtDestination.ENTRY -> currentDest == FdtDestination.ENTRY ||
                                    currentDest == FdtDestination.FIELD_FORM ||
                                    currentDest == FdtDestination.DATA_ENTRY ||
                                    currentDest == FdtDestination.WET_CALC
                                FdtDestination.LABORATORY -> currentDest == FdtDestination.LABORATORY ||
                                    currentDest == FdtDestination.MATERIAL_TESTING
                                else -> currentDest == dest
                            }
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = {
                                    if (dest == FdtDestination.ENTRY && currentDest != FdtDestination.ENTRY) {
                                        activeEntryMode = UnifiedEntryMode.FULL_FORM
                                        viewModel.prepareNewEntry(promptRequestScan = false)
                                    }
                                    currentDest = dest
                                },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                val showRailBannerAd = useRail && currentDest in setOf(
                    FdtDestination.DASHBOARD,
                    FdtDestination.REGISTER,
                    FdtDestination.TEST_REGISTER,
                    FdtDestination.LABORATORY,
                    FdtDestination.MATERIAL_TESTING,
                    FdtDestination.SUMMARY,
                    FdtDestination.REPORTS
                )
                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (currentDest) {
                        FdtDestination.DASHBOARD -> DashboardScreen(
                            projectsState = projectsState,
                            activeProject = activeProject,
                            recordsState = recordsState,
                            metrics = metrics,
                            automaticAlerts = automaticAlerts,
                            fieldDensitySummary = fieldDensitySummary,
                            filters = filters,
                            filteredRecordsCount = filteredRecords.size,
                            totalRecordsCount = allRecords.count { !it.archived },
                            availableLocations = availableLocations,
                            userId = uid,
                            userEmail = email,
                            isBusy = isBusy,
                            isOnline = isOnline,
                            isGuestMode = isGuestMode,
                            pendingSyncCount = pendingSyncCount,
                            isBackupStale = isBackupStale,
                            lastBackupAtDisplay = dataSyncStatus.lastBackupAtDisplay,
                            sandConeCalibrations = sandConeCalibrations,
                            onBackupToMail = { viewModel.backupToUserGoogleMail(context) },
                            onBackupToDrive = {
                                if (!driveBackupFolderName.isNullOrBlank()) {
                                    viewModel.backupToSavedDriveFolder(context)
                                } else {
                                    driveFolderPickerLauncher.launch(null)
                                }
                            },
                            onOpenCalibrationLog = { showCalibrationDialog = true },
                            onSelectProject = viewModel::selectProject,
                            onCreateProject = {
                                adminInitialTab = 0
                                currentDest = FdtDestination.ADMIN
                            },
                            onNewFdt = {
                                viewModel.prepareNewEntry(promptRequestScan = false)
                                currentDest = FdtDestination.ENTRY
                            },
                            onOpenRecordDetail = { rec ->
                                selectedDetailRecordId = rec.id
                                currentDest = FdtDestination.DETAIL
                            },
                            onOpenRecordById = { recId ->
                                selectedDetailRecordId = recId
                                currentDest = FdtDestination.DETAIL
                            },
                            onOpenQuickFieldForm = {
                                activeEntryMode = UnifiedEntryMode.QUICK_FIELD
                                currentDest = FdtDestination.ENTRY
                            },
                            onOpenDataEntry = {
                                activeEntryMode = UnifiedEntryMode.SAND_CONE_NUCLEAR
                                currentDest = FdtDestination.ENTRY
                            },
                            onEditFdt = { rec ->
                                activeEntryMode = UnifiedEntryMode.FULL_FORM
                                viewModel.prepareEditEntry(rec)
                                currentDest = FdtDestination.ENTRY
                            },
                            onDeleteFdt = viewModel::softDeleteRecord,
                            onExportSinglePdf = { rec ->
                                viewModel.generateSingleFdtPdf(context, rec)
                            },
                            onShareRecentPdf = {
                                viewModel.generateAndShareRecentFdtPdf(context)
                            },
                            onExportFiltered = { format ->
                                viewModel.exportFilteredDashboardRecords(context, format)
                            },
                            onOpenSpecScanner = {
                                adminInitialTab = 1
                                currentDest = FdtDestination.ADMIN
                            },
                            onOpenLaboratory = {
                                activeLabTab = LabHubTab.FDT_LAB_REPORTS
                                currentDest = FdtDestination.LABORATORY
                            },
                            onOpenAi = { currentDest = FdtDestination.AI },
                            onOpenRegister = {
                                activeRegisterTab = UnifiedRegisterTab.STANDARD
                                currentDest = FdtDestination.REGISTER
                            },
                            onOpenTestRegister22 = {
                                activeRegisterTab = UnifiedRegisterTab.FULL_MATRIX
                                currentDest = FdtDestination.REGISTER
                            },
                            onOpenTrends = { currentDest = FdtDestination.SUMMARY },
                            onOpenWetDensityCalc = {
                                activeEntryMode = UnifiedEntryMode.WET_CALC
                                currentDest = FdtDestination.ENTRY
                            },
                            onOpenMaterialTesting = {
                                activeLabTab = LabHubTab.MATERIAL_TESTING
                                currentDest = FdtDestination.LABORATORY
                            },
                            onManualSync = viewModel::manualSyncPendingWrites,
                            onAttachNoteSketchToRecord = viewModel::attachNoteOrSketchToRecord,
                            onCreateRetest = { failed ->
                                activeEntryMode = UnifiedEntryMode.FULL_FORM
                                viewModel.prepareRetestFromFailed(failed)
                                currentDest = FdtDestination.ENTRY
                            },
                            onUpdateFilters = viewModel::updateFilters,
                            onClearFilters = viewModel::clearFilters,
                            onFilterAndOpenRegister = { transform ->
                                viewModel.updateFilters(transform)
                                activeRegisterTab = UnifiedRegisterTab.STANDARD
                                currentDest = FdtDestination.REGISTER
                            }
                        )

                        FdtDestination.REGISTER, FdtDestination.TEST_REGISTER, FdtDestination.RETESTS -> UnifiedRegisterScreen(
                            activeTab = when (currentDest) {
                                FdtDestination.TEST_REGISTER -> UnifiedRegisterTab.FULL_MATRIX
                                FdtDestination.RETESTS -> UnifiedRegisterTab.RETESTS
                                else -> activeRegisterTab
                            },
                            onSelectTab = { tab ->
                                activeRegisterTab = tab
                                currentDest = FdtDestination.REGISTER
                            },
                            project = activeProject,
                            records = filteredRecords,
                            filters = filters,
                            userId = uid,
                            currentUserName = displayName,
                            availableEngineers = availableEngineers,
                            labScanState = labScanState,
                            isBusy = isBusy,
                            onUpdateFilters = viewModel::updateFilters,
                            onClearFilters = viewModel::clearFilters,
                            onNewFdt = {
                                activeEntryMode = UnifiedEntryMode.FULL_FORM
                                viewModel.prepareNewEntry(promptRequestScan = false)
                                currentDest = FdtDestination.ENTRY
                            },
                            onNewDeepTest = {
                                activeEntryMode = UnifiedEntryMode.FULL_FORM
                                viewModel.prepareNewEntry(FdtTestCategory.DEEP_TEST, promptRequestScan = false)
                                currentDest = FdtDestination.ENTRY
                            },
                            onOpenRecordDetail = { rec ->
                                selectedDetailRecordId = rec.id
                                currentDest = FdtDestination.DETAIL
                            },
                            onEditFdt = { rec ->
                                activeEntryMode = UnifiedEntryMode.FULL_FORM
                                viewModel.prepareEditEntry(rec)
                                currentDest = FdtDestination.ENTRY
                            },
                            onRetestFdt = { rec ->
                                activeEntryMode = UnifiedEntryMode.FULL_FORM
                                viewModel.prepareRetestFromFailed(rec)
                                currentDest = FdtDestination.ENTRY
                            },
                            onSaveCorrectiveAction = viewModel::updateCorrectiveAction,
                            correctiveActionAiState = correctiveActionAiState,
                            onRequestCorrectiveActionAdvice = viewModel::requestCorrectiveActionAdvice,
                            onClearCorrectiveActionAdvice = viewModel::clearCorrectiveActionAdvice,
                            onSoftDeleteFdt = viewModel::softDeleteRecord,
                            onExportSinglePdf = { rec ->
                                viewModel.generateSingleFdtPdf(context, rec)
                            },
                            onPrintSinglePdf = { rec ->
                                viewModel.generateSingleFdtPdf(
                                    context = context,
                                    record = rec,
                                    shareAfterSave = false,
                                    printAfterSave = true
                                )
                            },
                            onScanWirEntry = {
                                activeEntryMode = UnifiedEntryMode.FULL_FORM
                                viewModel.prepareNewEntry(promptRequestScan = true)
                                currentDest = FdtDestination.ENTRY
                            },
                            onScanLabReport = {
                                activeLabTab = LabHubTab.FDT_LAB_REPORTS
                                currentDest = FdtDestination.LABORATORY
                            },
                            onScanLabFile = { uri, mime, targetId ->
                                viewModel.scanLabReport(
                                    context = context,
                                    uri = uri,
                                    mimeType = mime,
                                    targetRecordId = targetId
                                )
                            },
                            onClearLabScan = viewModel::clearLabScanState,
                            onSaveScannedLabReport = { target, rptNo, st, dt, fd, comp, notes, attUri, mdd, omc, wet, moist, applyReg ->
                                viewModel.saveScannedLabReportToRecord(
                                    targetRecord = target,
                                    reportNumber = rptNo,
                                    status = st,
                                    reportDate = dt,
                                    fieldDensity = fd,
                                    compactionPct = comp,
                                    notes = notes,
                                    attachedDataUri = attUri,
                                    mdd = mdd,
                                    omc = omc,
                                    wetDensity = wet,
                                    moistureContentPct = moist,
                                    applyToRegister = applyReg
                                )
                            },
                            onUploadSoftCopy = viewModel::uploadSoftCopyReport,
                            onReceiveOriginalReport = viewModel::receiveOriginalReport,
                            onVerifyOriginalReport = viewModel::verifyOriginalReport,
                            onExportFiltered = { format ->
                                viewModel.exportFilteredDashboardRecords(context, format)
                            },
                            onExport22ColRegister = { format, recs ->
                                viewModel.exportDocControl22Register(context, format, recs)
                            },
                            onAttachNoteSketch = viewModel::attachNoteOrSketchToRecord,
                            onRemoveAttachment = viewModel::removeAttachmentFromRecord
                        )

                        FdtDestination.LABORATORY, FdtDestination.MATERIAL_TESTING -> LabAndMaterialsScreen(
                            activeTab = if (currentDest == FdtDestination.MATERIAL_TESTING) LabHubTab.MATERIAL_TESTING else activeLabTab,
                            onSelectTab = { tab ->
                                activeLabTab = tab
                                currentDest = FdtDestination.LABORATORY
                            },
                            project = activeProject,
                            records = allRecords,
                            metrics = metrics,
                            allMaterialRequests = materialTestingRequests,
                            fdtQualityRegister = fdtMaterialQualityRegister,
                            userId = uid,
                            currentUserName = displayName,
                            labScanState = labScanState,
                            isBusy = isBusy,
                            onScanLabFile = { uri, mime, targetId ->
                                viewModel.scanLabReport(
                                    context = context,
                                    uri = uri,
                                    mimeType = mime,
                                    targetRecordId = targetId
                                )
                            },
                            onScanLabCapturedPhoto = { dataUri, targetId ->
                                viewModel.scanLabReport(
                                    context = context,
                                    capturedPhotoDataUri = dataUri,
                                    targetRecordId = targetId
                                )
                            },
                            onClearLabScan = viewModel::clearLabScanState,
                            onSaveScannedLabReport = { target, rptNo, st, dt, fd, comp, notes, attUri, mdd, omc, wet, moist, applyReg ->
                                viewModel.saveScannedLabReportToRecord(
                                    targetRecord = target,
                                    reportNumber = rptNo,
                                    status = st,
                                    reportDate = dt,
                                    fieldDensity = fd,
                                    compactionPct = comp,
                                    notes = notes,
                                    attachedDataUri = attUri,
                                    mdd = mdd,
                                    omc = omc,
                                    wetDensity = wet,
                                    moistureContentPct = moist,
                                    applyToRegister = applyReg
                                )
                            },
                            onUpdateLabQuickStatus = viewModel::updateLabReportQuickStatus,
                            onUploadSoftCopy = viewModel::uploadSoftCopyReport,
                            onReceiveOriginalReport = viewModel::receiveOriginalReport,
                            onDownloadAttachment = { rec, att ->
                                viewModel.downloadAttachmentCopy(context, rec, att)
                            },
                            onOpenRecord = { rec ->
                                selectedDetailRecordId = rec.id
                                currentDest = FdtDestination.DETAIL
                            },
                            onSubmitMaterialRequest = { reqNo, reqDate, matName, matSource, layerStruct, scope, relFdt, std, tests, reqNotes, labName, linkedRef, rem ->
                                viewModel.saveMaterialTestingRequest(
                                    requestNumber = reqNo,
                                    requestDate = reqDate,
                                    materialName = matName,
                                    materialSource = matSource,
                                    layerOrStructure = layerStruct,
                                    requestScope = scope,
                                    relatedToFdt = relFdt,
                                    standard = std,
                                    requiredTests = tests,
                                    requirementNotes = reqNotes,
                                    laboratoryName = labName,
                                    linkedFdtRef = linkedRef,
                                    remarks = rem
                                )
                            },
                            onUpdateMaterialLabResult = viewModel::updateMaterialTestingRequestResult,
                            onArchiveMaterialRequest = viewModel::archiveMaterialTestingRequest,
                            onUseMaterialInNewFdt = { req ->
                                activeEntryMode = UnifiedEntryMode.FULL_FORM
                                viewModel.prepareNewFdtFromMaterialRequest(req)
                                currentDest = FdtDestination.ENTRY
                            },
                            onExportFdtMaterialRegister = { format ->
                                viewModel.exportMaterialQualityRegister(context, format)
                            }
                        )

                        FdtDestination.ENTRY, FdtDestination.FIELD_FORM, FdtDestination.DATA_ENTRY, FdtDestination.WET_CALC -> UnifiedFdtEntryScreen(
                            activeMode = when (currentDest) {
                                FdtDestination.FIELD_FORM -> UnifiedEntryMode.QUICK_FIELD
                                FdtDestination.DATA_ENTRY -> UnifiedEntryMode.SAND_CONE_NUCLEAR
                                FdtDestination.WET_CALC -> UnifiedEntryMode.WET_CALC
                                else -> activeEntryMode
                            },
                            onSelectMode = { mode ->
                                activeEntryMode = mode
                                currentDest = FdtDestination.ENTRY
                            },
                            onLogNewFdtFromCalc = { wet, moist, dry, mdd, comp, layer, res, thresh, method ->
                                activeEntryMode = UnifiedEntryMode.FULL_FORM
                                viewModel.prepareNewEntryFromSiteCalc(wet, moist, dry, mdd, comp, layer, res, thresh, method)
                                currentDest = FdtDestination.ENTRY
                            },
                            project = activeProject,
                            projects = (projectsState as? DataUiState.Success)?.data ?: emptyList(),
                            projectRecords = allRecords,
                            materialRequests = materialTestingRequests,
                            recentTests = fieldDensitySummary.recentTests,
                            syncStatus = dataSyncStatus,
                            currentUserId = uid,
                            currentUserName = displayName,
                            form = entryForm,
                            showRequestScanPrompt = pendingNewEntryScanPrompt,
                            requestScanState = requestScanState,
                            labScanState = labScanState,
                            pendingLabUploadRecord = pendingLabUploadRecord,
                            isBusy = isBusy,
                            onSwitchProject = viewModel::switchEntryFormProject,
                            onOpenProjectsScreen = {
                                adminInitialTab = 0
                                currentDest = FdtDestination.ADMIN
                            },
                            onOpenWetDensityCalc = {
                                activeEntryMode = UnifiedEntryMode.WET_CALC
                                currentDest = FdtDestination.ENTRY
                            },
                            onOpenPreviousRecord = { prev ->
                                viewModel.prepareEditEntry(prev)
                            },
                            onApplyPreviousReference = viewModel::applyPreviousRecordReference,
                            onRaiseQualityReportRequest = { matName, fdtRef, std ->
                                viewModel.raiseQualityReportRequestForMaterial(
                                    context = context,
                                    materialName = matName,
                                    fdtRef = fdtRef,
                                    standard = std
                                )
                            },
                            onExportCurrentPdf = { share, print ->
                                viewModel.exportOrPrintCurrentFormPdf(
                                    context = context,
                                    shareAfterSave = share,
                                    printAfterSave = print
                                )
                            },
                            onDismissRequestScanPrompt = viewModel::dismissNewEntryScanPrompt,
                            onClearRequestScanError = viewModel::clearRequestScanError,
                            onScanRequestFile = { uri, mime ->
                                viewModel.scanFdtRequestPage(context, uri = uri, mimeType = mime)
                            },
                            onScanRequestCapturedPhoto = { dataUri ->
                                viewModel.scanFdtRequestPage(context, capturedPhotoDataUri = dataUri)
                            },
                            onScanLabFile = { uri, mime, targetId ->
                                viewModel.scanLabReport(
                                    context = context,
                                    uri = uri,
                                    mimeType = mime,
                                    targetRecordId = targetId
                                )
                            },
                            onScanLabCapturedPhoto = { dataUri, targetId ->
                                viewModel.scanLabReport(
                                    context = context,
                                    capturedPhotoDataUri = dataUri,
                                    targetRecordId = targetId
                                )
                            },
                            onSaveScannedLabReportToRecord = viewModel::saveScannedLabReportToRecord,
                            onApplyLabReportToForm = viewModel::applyScannedLabReportToCurrentForm,
                            onClearLabScan = viewModel::clearLabScanState,
                            onDismissLabUploadPrompt = { navBack ->
                                viewModel.dismissLabReportUploadPrompt()
                                if (navBack) {
                                    currentDest = FdtDestination.DASHBOARD
                                }
                            },
                            onUpdateForm = viewModel::updateEntryForm,
                            onSelectRetestParent = viewModel::linkRetestToParentRecord,
                            onAddSpot = viewModel::addTestSpot,
                            onApplyBulkSpots = viewModel::applyBulkSpots,
                            onRemoveSpot = viewModel::removeTestSpot,
                            onUpdateSpot = viewModel::updateSpot,
                            onAddSitePhoto = viewModel::addSitePhoto,
                            onRemoveSitePhoto = viewModel::removeSitePhoto,
                            onUpdateSitePhotoCaption = viewModel::updateSitePhotoCaption,
                            onSaveEntry = { status, addAnother ->
                                viewModel.saveEntry(status, addAnother) {
                                    currentDest = FdtDestination.DASHBOARD
                                }
                            },
                            onSaveFieldDensityTest = { test ->
                                viewModel.saveQuickFieldDensityTest(test) {
                                    currentDest = FdtDestination.DASHBOARD
                                }
                            },
                            onSaveDataEntryTest = { test ->
                                viewModel.saveDataEntryTest(test) {}
                            },
                            onSyncToCloud = viewModel::syncProjectDataToCloud,
                            onExportCloudBackup = {
                                viewModel.exportCloudBackup(context)
                            },
                            onRestoreCloudBackup = { uri ->
                                viewModel.restoreCloudBackupFromUri(context, uri)
                            },
                            onOpenTestDetail = { testId ->
                                selectedDetailRecordId = testId
                                currentDest = FdtDestination.DETAIL
                            },
                            onCancelToDashboard = {
                                currentDest = FdtDestination.DASHBOARD
                            },
                            proctorPresets = proctorPresets,
                            onSaveProctorPreset = viewModel::saveProctorPreset,
                            onDeleteProctorPreset = viewModel::deleteProctorPreset,
                            onApplyProctorPreset = viewModel::applyProctorPresetToForm
                        )

                        // RETESTS is routed through UnifiedRegisterScreen above.

                        FdtDestination.SUMMARY -> SummaryTrendsScreen(
                            project = activeProject,
                            records = allRecords,
                            onNewFdt = {
                                viewModel.prepareNewEntry(promptRequestScan = false)
                                currentDest = FdtDestination.ENTRY
                            }
                        )

                        FdtDestination.IMPORT -> ImportModuleScreen(
                            project = activeProject,
                            importState = importState,
                            importBatches = importBatches,
                            wirEntries = wirEntries,
                            userId = uid,
                            onStartTabularImport = { uri -> viewModel.startTabularImport(context, uri) },
                            onStartPdfOrImageImport = { uri, mime -> viewModel.startPdfOrImageImport(context, uri, mime) },
                            onUpdateMapping = viewModel::updateImportMapping,
                            onTogglePreviewItem = viewModel::toggleImportItem,
                            onEditPreviewRefAndDate = viewModel::updatePreviewItemRefAndDate,
                            onConfirmImport = viewModel::confirmImport,
                            onScanWir = { uri, mime -> viewModel.scanWirRegister(context, uri, mime) },
                            onCreateFdtFromWir = { wir ->
                                viewModel.prepareNewFdtFromWir(wir)
                                currentDest = FdtDestination.ENTRY
                            }
                        )

                        FdtDestination.REPORTS -> ReportsScreen(
                            project = activeProject,
                            lastExportedFile = lastExportedFile,
                            isBusy = isBusy,
                            onExportReport = { type, fmt, date, pkg, layer ->
                                viewModel.generateReport(context, type, fmt, date, pkg, layer)
                            },
                            onShareLastExport = { viewModel.shareLastExportedFile(context) },
                            onPrintLastExport = { viewModel.printLastExportedPdf(context) },
                            onEmailConsultant = { viewModel.shareLastExportToConsultant(context) },
                            onCreateDriveBackupZip = { targetUri ->
                                viewModel.createGoogleDriveBackupZip(
                                    context = context,
                                    targetUri = targetUri,
                                    shareToDrive = (targetUri == null)
                                )
                            },
                            onRestoreDriveBackupZip = { sourceUri ->
                                viewModel.restoreGoogleDriveBackupZip(context, sourceUri)
                            },
                            onExportWebCompanion = {
                                viewModel.exportWebCompanionHtml(context, shareAfterSave = true)
                            },
                            onImportWebSyncJson = { sourceUri ->
                                viewModel.importWebCompanionSyncJson(context, sourceUri)
                            }
                        )

                        FdtDestination.AI -> AiAssistantScreen(
                            project = activeProject,
                            messages = aiMessages,
                            streamingText = aiStreamingText,
                            onAskQuestion = viewModel::askAiAssistant
                        )

                        FdtDestination.ADMIN -> ProjectsAndAdminScreen(
                            projectsState = projectsState,
                            activeProject = activeProject,
                            auditLogs = auditLogs,
                            userId = uid,
                            userEmail = email,
                            userDisplayName = displayName,
                            initialTabIndex = adminInitialTab,
                            specScanState = specScanState,
                            savedSpecSummary = savedSpecSummary,
                            onSelectProject = viewModel::selectProject,
                            onCreateProject = { name, contractNo, employer, consultant, contractor, subContractor, location, startDate, completionDate, description, prefix, startSeq, defaultThreshold, employerLogoDataUri, consultantLogoDataUri, contractorLogoDataUri, subContractorLogoDataUri, tmplFileName, tmplMimeType, tmplDataUri, tmplNotes ->
                                viewModel.createProject(
                                    name = name,
                                    contractNo = contractNo,
                                    employer = employer,
                                    consultant = consultant,
                                    contractor = contractor,
                                    subContractor = subContractor,
                                    location = location,
                                    startDate = startDate,
                                    completionDate = completionDate,
                                    description = description,
                                    prefix = prefix,
                                    startSeq = startSeq,
                                    defaultThreshold = defaultThreshold,
                                    employerLogoDataUri = employerLogoDataUri,
                                    consultantLogoDataUri = consultantLogoDataUri,
                                    contractorLogoDataUri = contractorLogoDataUri,
                                    subContractorLogoDataUri = subContractorLogoDataUri,
                                    consultantRequestTemplateFileName = tmplFileName,
                                    consultantRequestTemplateMimeType = tmplMimeType,
                                    consultantRequestTemplateDataUri = tmplDataUri,
                                    consultantRequestTemplateNotes = tmplNotes
                                )
                            },
                            onUpdateProject = viewModel::updateProjectSettings,
                            onDeleteProject = viewModel::deleteProject,
                            onSetProjectActive = viewModel::setProjectActive,
                            onAddProjectDocument = viewModel::addProjectDocument,
                            onRemoveProjectDocument = viewModel::removeProjectDocument,
                            onResetApplicationData = {
                                viewModel.resetApplicationData {
                                    currentDest = FdtDestination.DASHBOARD
                                }
                            },
                            onAddMember = viewModel::addProjectMember,
                            onRemoveMember = viewModel::removeProjectMember,
                            onSyncTeamAccess = viewModel::syncTeamAccess,
                            onAssignSection = viewModel::assignSectionToEngineer,
                            onRemoveSectionAssignment = viewModel::removeSectionAssignment,
                            onSendDailyDigest = { viewModel.shareDailyTeamDigest(context) },
                            lastBackupAtDisplay = dataSyncStatus.lastBackupAtDisplay,
                            lastBackupTarget = dataSyncStatus.lastBackupTarget,
                            driveBackupFolderName = driveBackupFolderName,
                            onSaveDriveBackupFolder = { treeUri -> viewModel.saveDriveBackupFolder(context, treeUri) },
                            onBackupToSavedDriveFolder = { viewModel.backupToSavedDriveFolder(context) },
                            onBackupToGoogleMail = {
                                viewModel.backupToUserGoogleMail(context)
                            },
                            onScanSpecification = { uri, mime ->
                                viewModel.scanProjectSpecification(context, uri, mime)
                            },
                            onApplySpecification = viewModel::applyScannedSpecification,
                            onDismissSpecPreview = viewModel::clearSpecScanState,
                            onCreateDriveBackupZip = { targetUri ->
                                viewModel.createGoogleDriveBackupZip(
                                    context = context,
                                    targetUri = targetUri,
                                    shareToDrive = (targetUri == null)
                                )
                            },
                            onRestoreDriveBackupZip = { sourceUri ->
                                viewModel.restoreGoogleDriveBackupZip(context, sourceUri)
                            },
                            onExportWebCompanion = {
                                viewModel.exportWebCompanionHtml(context, shareAfterSave = true)
                            },
                            onSignOut = {
                                scope.launch { onSignOut() }
                            },
                            isGuestMode = isGuestMode,
                            themeMode = themeMode,
                            onSetThemeMode = viewModel::setThemeMode,
                            appLockEnabled = appLockEnabled,
                            onEnableAppLock = { pin ->
                                viewModel.enableAppLock(pin)
                                isSessionUnlocked = true
                            },
                            onDisableAppLock = viewModel::disableAppLock,
                            onOpenPrivacyPolicy = { showPrivacyPolicyDialog = true },
                            onRequestDeleteAccount = { showDeleteAccountDialog = true },
                            proctorPresets = proctorPresets,
                            onSaveProctorPreset = viewModel::saveProctorPreset,
                            onDeleteProctorPreset = viewModel::deleteProctorPreset,
                            sandConeCalibrations = sandConeCalibrations,
                            onSaveSandConeCalibration = viewModel::saveSandConeCalibration,
                            onDeleteSandConeCalibration = viewModel::deleteSandConeCalibration
                        )

                        // DATA_ENTRY and FIELD_FORM are routed through UnifiedFdtEntryScreen above.

                        FdtDestination.TEAM_CHAT -> TeamChatScreen(
                            project = activeProject,
                            records = allRecords,
                            messages = chatMessages,
                            currentUserId = uid,
                            popupNotificationsEnabled = popupNotificationsEnabled,
                            onTogglePopupNotifications = { enabled ->
                                viewModel.togglePopupNotifications(context, enabled)
                            },
                            onSendMessage = { tag, linkedRef, body, photoUri, caption ->
                                viewModel.sendChatMessage(
                                    context = context,
                                    activityTag = tag,
                                    linkedFdtRef = linkedRef,
                                    messageText = body,
                                    photoDataUri = photoUri,
                                    photoCaption = caption
                                )
                            },
                            onOpenRecordByRef = { ref ->
                                allRecords.firstOrNull { it.senderRefNumber.equals(ref, ignoreCase = true) }?.let { rec ->
                                    selectedDetailRecordId = rec.id
                                    currentDest = FdtDestination.DETAIL
                                }
                            }
                        )

                        FdtDestination.DETAIL -> FdtDetailScreen(
                            record = allRecords.firstOrNull { it.id == selectedDetailRecordId },
                            project = activeProject,
                            allRecords = allRecords,
                            canEdit = activeProject?.roleFor(uid)?.canEditFdt != false,
                            isBusy = isBusy,
                            role = activeProject?.roleFor(uid) ?: ProjectRole.Viewer,
                            currentUserName = displayName,
                            auditLogs = auditLogs,
                            onEdit = { rec ->
                                viewModel.prepareEditEntry(rec)
                                currentDest = FdtDestination.ENTRY
                            },
                            onDuplicate = { rec ->
                                activeEntryMode = UnifiedEntryMode.FULL_FORM
                                viewModel.prepareDuplicateEntry(rec)
                                currentDest = FdtDestination.ENTRY
                            },
                            onCreateRetest = { failed ->
                                viewModel.prepareRetestFromFailed(failed)
                                currentDest = FdtDestination.ENTRY
                            },
                            onOpenLinkedRecord = { related ->
                                selectedDetailRecordId = related.id
                            },
                            onExportPdf = { rec ->
                                viewModel.generateSingleFdtPdf(context, rec, shareAfterSave = true, printAfterSave = false)
                            },
                            onPrintPdf = { rec ->
                                viewModel.generateSingleFdtPdf(context, rec, shareAfterSave = false, printAfterSave = true)
                            },
                            onExportHistoryPdf = { rec ->
                                viewModel.exportIndividualFdtHistoryPdf(context, rec)
                            },
                            onUploadSoftCopy = viewModel::uploadSoftCopyReport,
                            onReceiveOriginalReport = viewModel::receiveOriginalReport,
                            onVerifyOriginalReport = viewModel::verifyOriginalReport,
                            onUpdateConsultantApproval = viewModel::updateConsultantApproval,
                            onDownloadAttachment = { rec, att ->
                                viewModel.downloadAttachmentCopy(context, rec, att)
                            }
                        )
                    }

                    // Floating Non-Intrusive Popup Notification Banner
                    androidx.compose.animation.AnimatedVisibility(
                        visible = activePopupNotification != null,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        activePopupNotification?.let { popup ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Navy900,
                                border = BorderStroke(1.dp, PrimaryBlue),
                                shadowElevation = 8.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("popup_notification_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = "Popup Alert",
                                        tint = PendingOrangeContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = popup.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = popup.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PureWhite.copy(alpha = 0.88f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (popup.openDestinationRoute == FdtDestination.TEAM_CHAT.route || popup.openDestinationRoute == "TEAM_CHAT") {
                                        TextButton(
                                            onClick = {
                                                viewModel.dismissPopupNotification()
                                                currentDest = FdtDestination.TEAM_CHAT
                                            },
                                            modifier = Modifier.testTag("popup_open_chat_btn")
                                        ) {
                                            Text("Chat", color = PendingOrangeContainer, fontWeight = FontWeight.Bold)
                                        }
                                    } else if (popup.openDestinationRoute == "RETESTS") {
                                        TextButton(
                                            onClick = {
                                                viewModel.dismissPopupNotification()
                                                activeRegisterTab = UnifiedRegisterTab.RETESTS
                                                currentDest = FdtDestination.REGISTER
                                            },
                                            modifier = Modifier.testTag("popup_open_retests_btn")
                                        ) {
                                            Text("Retests", color = PendingOrangeContainer, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    IconButton(
                                        onClick = viewModel::dismissPopupNotification,
                                        modifier = Modifier.testTag("popup_dismiss_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dismiss notification",
                                            tint = PureWhite
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                    if (showRailBannerAd) {
                        AdMobBanner()
                    }
                }
            }
        }
    }

    if (showSyncBackupDialog) {
        AlertDialog(
            onDismissRequest = { showSyncBackupDialog = false },
            icon = {
                Icon(
                    imageVector = if (pendingSyncCount == 0 && isOnline) Icons.Default.CloudDone else Icons.Default.CloudSync,
                    contentDescription = null,
                    tint = if (pendingSyncCount == 0 && isOnline) PassGreen else PendingOrange
                )
            },
            title = { Text("Cloud Sync & Google Drive Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = if (isOnline) PassGreenContainer.copy(alpha = 0.5f) else PendingOrangeContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = when {
                                    isGuestMode -> "Local Offline Cache Mode"
                                    isOnline -> "Firestore Cloud Connected (Offline Cache Ready)"
                                    else -> "Offline Mode — Caching Writes Locally"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isOnline) PassGreen else PendingOrange
                            )
                            Text(
                                text = "Pending FDT Uploads: ${dataSyncStatus.pendingUploads}  •  Pending QA/QC Lab Reports: ${dataSyncStatus.pendingMaterialReports}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Last Sync: ${dataSyncStatus.lastSyncedAtDisplay ?: "Ready"}  •  Last Backup: ${dataSyncStatus.lastBackupAtDisplay ?: "Not yet"}${dataSyncStatus.lastBackupTarget?.let { " ($it)" } ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider()
                    Button(
                        onClick = {
                            viewModel.backupToUserGoogleMail(context)
                            showSyncBackupDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_dialog_mail_backup_btn")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (email.isNotBlank()) "Backup to Mail ($email)" else "Backup to Google Mail",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            if (driveBackupFolderName.isNullOrBlank()) {
                                driveFolderPickerLauncher.launch(null)
                            } else {
                                viewModel.backupToSavedDriveFolder(context)
                            }
                            showSyncBackupDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_dialog_drive_folder_btn")
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (driveBackupFolderName.isNullOrBlank()) {
                                "Pick Drive Folder (One-Tap Backup)"
                            } else {
                                "One-Tap Backup → $driveBackupFolderName"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            if (driveBackupFolderName.isNullOrBlank()) {
                                driveFolderPickerLauncher.launch(null)
                            } else {
                                viewModel.backupToSavedDriveFolder(context)
                            }
                            showSyncBackupDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_dialog_drive_folder_btn")
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (driveBackupFolderName.isNullOrBlank()) {
                                "Pick Drive Folder (One-Tap Backup)"
                            } else {
                                "One-Tap Backup → $driveBackupFolderName"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.manualSyncPendingWrites()
                            showSyncBackupDialog = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_dialog_sync_now_btn")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync Offline Cache & Queue Now")
                    }
                    OutlinedButton(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            driveBackupSaveLauncher.launch("FDT_Pro_Drive_Backup_$stamp.zip")
                            showSyncBackupDialog = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_dialog_drive_backup_btn")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Backup to Google Drive (.zip)")
                    }
                    OutlinedButton(
                        onClick = {
                            driveBackupRestoreLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                            showSyncBackupDialog = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_dialog_drive_restore_btn")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Verify & Restore Backup (.zip)")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.exportWebCompanionHtml(context, shareAfterSave = true)
                            showSyncBackupDialog = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_dialog_web_portal_btn")
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export Web & Desktop Companion (.html)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSyncBackupDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAlertsDialog) {
        AlertDialog(
            onDismissRequest = { showAlertsDialog = false },
            icon = { Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = PendingOrange) },
            title = { Text("QA/QC Alerts Center (${automaticAlerts.size})") },
            text = {
                if (automaticAlerts.isEmpty() && chatMessages.isEmpty()) {
                    Text(
                        "No pending alerts right now. Failed tests, retests, missing reports, and new team comments appear here.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(automaticAlerts.take(25), key = { it.id }) { alert ->
                            Surface(
                                onClick = {
                                    showAlertsDialog = false
                                    selectedDetailRecordId = alert.recordId
                                    currentDest = FdtDestination.DETAIL
                                },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(alert.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${alert.senderRefNumber} • ${alert.message}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (chatMessages.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text("Latest Team Comments", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            items(chatMessages.take(3), key = { "alert_chat_${it.id}" }) { msg ->
                                Surface(
                                    onClick = {
                                        showAlertsDialog = false
                                        currentDest = FdtDestination.TEAM_CHAT
                                    },
                                    color = PrimaryBlueContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("${msg.senderName} • ${msg.activityTag}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        Text(msg.messageText, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAlertsDialog = false
                        activeRegisterTab = UnifiedRegisterTab.RETESTS
                        currentDest = FdtDestination.REGISTER
                    }
                ) { Text("Failed/Retests") }
            },
            confirmButton = {
                TextButton(onClick = { showAlertsDialog = false }) { Text("Close") }
            }
        )
    }

    if (showPrivacyPolicyDialog) {
        PrivacyPolicyDialog(
            userEmail = email,
            onDismiss = { showPrivacyPolicyDialog = false },
            onRequestDeleteAccount = { showDeleteAccountDialog = true }
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountConfirmDialog(
            userEmail = email,
            isBusy = isBusy,
            onDismiss = { showDeleteAccountDialog = false },
            onConfirmDelete = {
                viewModel.deleteAccountAndCloudData {
                    showDeleteAccountDialog = false
                    scope.launch { onSignOut() }
                }
            }
        )
    }

    if (showCalibrationDialog) {
        SandConeCalibrationDialog(
            calibrations = sandConeCalibrations,
            onDismiss = { showCalibrationDialog = false },
            onSave = viewModel::saveSandConeCalibration,
            onDelete = viewModel::deleteSandConeCalibration
        )
    }
}
