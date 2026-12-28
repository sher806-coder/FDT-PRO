package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.BuildConfig
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ads.AdMobManager
import com.example.data.GoogleDriveBackupManager
import com.example.data.ProctorPreset
import com.example.data.SandConeCalibration
import com.example.data.ScannedProjectSpecification
import com.example.ui.components.CalibrationExpiryStatus
import com.example.ui.components.ProctorPresetsDialog
import com.example.ui.components.SandConeCalibrationDialog
import com.example.ui.components.evaluateCalibrationExpiry
import com.example.ui.theme.AppThemeMode
import com.example.model.AttachmentKind
import com.example.model.AuditLogEntry
import com.example.model.FdtProject
import com.example.model.ProjectDocumentAttachment
import com.example.model.ProjectRole
import com.example.ui.DataUiState
import com.example.ui.SpecScanUiState
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.FdtNotificationHelper
import com.example.ui.components.ImageCropEnhanceDialog
import com.example.ui.components.SectionCard
import com.example.ui.components.SignaturePadDialog
import com.example.ui.components.SitePhotoUtils
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.Navy800
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private enum class LogoSlot(val label: String) {
    EMPLOYER("Client / Employer Logo"),
    CONSULTANT("Consultant Logo"),
    CONTRACTOR("Main Contractor Logo"),
    SUB_CONTRACTOR("Sub-Contractor Logo")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsAndAdminScreen(
    projectsState: DataUiState<List<FdtProject>>,
    activeProject: FdtProject?,
    auditLogs: List<AuditLogEntry>,
    userId: String,
    userEmail: String,
    userDisplayName: String,
    initialTabIndex: Int = 0,
    specScanState: SpecScanUiState = SpecScanUiState.Idle,
    savedSpecSummary: String? = null,
    onSelectProject: (String) -> Unit,
    onCreateProject: (
        name: String,
        contractNo: String,
        employer: String,
        consultant: String,
        contractor: String,
        subContractor: String,
        location: String,
        startDate: String,
        completionDate: String,
        description: String,
        prefix: String,
        startSeq: Long,
        defaultThreshold: Double?,
        employerLogoDataUri: String?,
        consultantLogoDataUri: String?,
        contractorLogoDataUri: String?,
        subContractorLogoDataUri: String?,
        consultantRequestTemplateFileName: String?,
        consultantRequestTemplateMimeType: String?,
        consultantRequestTemplateDataUri: String?,
        consultantRequestTemplateNotes: String?
    ) -> Unit,
    onUpdateProject: (FdtProject) -> Unit,
    onDeleteProject: (String) -> Unit = {},
    onSetProjectActive: (String, Boolean) -> Unit = { _, _ -> },
    onAddProjectDocument: (ProjectDocumentAttachment) -> Unit = {},
    onRemoveProjectDocument: (String) -> Unit = {},
    onResetApplicationData: () -> Unit = {},
    onAddMember: (String, ProjectRole) -> Unit,
    onRemoveMember: (String) -> Unit = {},
    onSyncTeamAccess: () -> Unit = {},
    onAssignSection: (String, String) -> Unit = { _, _ -> },
    onRemoveSectionAssignment: (String) -> Unit = {},
    onSendDailyDigest: () -> Unit = {},
    lastBackupAtDisplay: String? = null,
    lastBackupTarget: String? = null,
    driveBackupFolderName: String? = null,
    onSaveDriveBackupFolder: (Uri) -> Unit = {},
    onBackupToSavedDriveFolder: () -> Unit = {},
    onBackupToGoogleMail: () -> Unit = {},
    onScanSpecification: (Uri, String) -> Unit = { _, _ -> },
    onApplySpecification: (ScannedProjectSpecification) -> Unit = {},
    onDismissSpecPreview: () -> Unit = {},
    onCreateDriveBackupZip: (Uri?) -> Unit = {},
    onRestoreDriveBackupZip: (Uri) -> Unit = {},
    onExportWebCompanion: () -> Unit = {},
    onSignOut: () -> Unit,
    isGuestMode: Boolean = false,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onSetThemeMode: (AppThemeMode) -> Unit = {},
    appLockEnabled: Boolean = false,
    onEnableAppLock: (String) -> Unit = {},
    onDisableAppLock: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    onRequestDeleteAccount: () -> Unit = {},
    proctorPresets: List<ProctorPreset> = emptyList(),
    onSaveProctorPreset: (ProctorPreset) -> Unit = {},
    onDeleteProctorPreset: (String) -> Unit = {},
    sandConeCalibrations: List<SandConeCalibration> = emptyList(),
    onSaveSandConeCalibration: (SandConeCalibration) -> Unit = {},
    onDeleteSandConeCalibration: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val projects = (projectsState as? DataUiState.Success)?.data ?: emptyList()
    var tabIndex by remember(initialTabIndex) { mutableIntStateOf(initialTabIndex.coerceIn(0, 3)) }
    LaunchedEffect(initialTabIndex) {
        tabIndex = initialTabIndex.coerceIn(0, 3)
    }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<FdtProject?>(null) }
    var showSignaturePad by remember { mutableStateOf(false) }
    var showSetupPinDialog by remember { mutableStateOf(false) }
    var showProctorDialog by remember { mutableStateOf(false) }
    var showCalibrationDialog by remember { mutableStateOf(false) }
    var privacyMessage by remember { mutableStateOf<String?>(null) }
    val consentStatusLabel by AdMobManager.consentStatusLabel.collectAsStateWithLifecycle()
    val privacyOptionsRequired by AdMobManager.privacyOptionsRequired.collectAsStateWithLifecycle()

    var pendingLogoSlot by remember { mutableStateOf<LogoSlot?>(null) }
    var logoCameraSlot by remember { mutableStateOf<LogoSlot?>(null) }
    var cropLogoJob by remember { mutableStateOf<Pair<LogoSlot, Bitmap>?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = pendingLogoSlot
        pendingLogoSlot = null
        if (uri != null && slot != null) {
            val bmp = SitePhotoUtils.decodeUriToBitmap(context, uri)
            if (bmp != null) {
                cropLogoJob = slot to bmp
            }
        }
    }

    val projectDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && activeProject != null) {
            val fileName = resolveDocumentDisplayName(context, uri)
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val doc = ProjectDocumentAttachment(
                docId = "doc_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                title = fileName,
                fileName = fileName,
                mimeType = mime,
                summaryNotes = "Document attached (${uri.lastPathSegment ?: fileName})",
                uploadedByName = userDisplayName,
                uploadedAtDisplay = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            )
            onAddProjectDocument(doc)
        }
    }

    val specFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            onScanSpecification(uri, mime)
        }
    }

    val consultantTemplatePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && activeProject != null) {
            val fileName = resolveDocumentDisplayName(context, uri)
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            val dataUri = readSmallFileAsDataUri(context, uri, mime)
            val updatedDocList = (
                activeProject.projectDocuments.filterNot { it.docId == "consultant_sample_request_template" } +
                    ProjectDocumentAttachment(
                        docId = "consultant_sample_request_template",
                        title = "Consultant Sample Request Page",
                        fileName = fileName,
                        mimeType = mime,
                        summaryNotes = activeProject.consultantRequestTemplateNotes
                            ?: "Follow consultant sample layout & headers",
                        uploadedByName = userDisplayName,
                        uploadedAtDisplay = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                    )
                )
            onUpdateProject(
                activeProject.copy(
                    consultantRequestTemplateFileName = fileName,
                    consultantRequestTemplateMimeType = mime,
                    consultantRequestTemplateDataUri = dataUri,
                    consultantRequestTemplateNotes = activeProject.consultantRequestTemplateNotes
                        ?: "Follow uploaded consultant sample request sheet structure ($fileName).",
                    projectDocuments = updatedDocList
                )
            )
        }
    }

    val driveBackupSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onCreateDriveBackupZip(uri)
        }
    }

    val driveBackupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onRestoreDriveBackupZip(uri)
        }
    }

    val driveFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onSaveDriveBackupFolder(uri)
        }
    }

    var notificationsGranted by remember { mutableStateOf(FdtNotificationHelper.hasNotificationPermission(context)) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    val isAdminUser = activeProject?.roleFor(userId) == ProjectRole.Administrator ||
        isGuestMode ||
        projects.isEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Projects") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Criteria & Lists") })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Team") })
            Tab(selected = tabIndex == 3, onClick = { tabIndex = 3 }, text = { Text("Audit Log") })
        }

        when (tabIndex) {
            0 -> {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionCard(
                            title = userDisplayName,
                            subtitle = if (isGuestMode) "Offline Guest Workspace (On-Device JSON)" else userEmail,
                            action = {
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.testTag("sign_out_btn")
                                ) {
                                    Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isGuestMode) "Exit Guest" else "Sign Out")
                                }
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = PrimaryBlueContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = activeProject?.roleDisplayLabelFor(userId) ?: "QA/QC Engineer",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Navy800,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "UID: ${userId.take(12)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { clipboard.setText(AnnotatedString(userId)) }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Engineer UID")
                                }
                            }
                            if (activeProject != null && userEmail.contains("@")) {
                                Spacer(Modifier.height(6.dp))
                                Button(
                                    onClick = onBackupToGoogleMail,
                                    colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_backup_to_mail_btn")
                                ) {
                                    Icon(Icons.Default.MailOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Backup to $userEmail", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { showCreateDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_create_project_dialog_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add New Project")
                            }
                        }
                    }

                    // Active Project Overview, 4 Company Logos & Consultant Request Template
                    activeProject?.let { proj ->
                        val role = proj.roleFor(userId)
                        val canAdmin = role.canAdminProject
                        item(key = "active_proj_logos_${proj.id}") {
                            SectionCard(
                                title = "Active Project Details & 4 Company Logos",
                                subtitle = "Client, Consultant, Main Contractor & Sub-Contractor logos appear on reports and registers.",
                                action = {
                                    if (canAdmin) {
                                        IconButton(
                                            onClick = { editingProject = proj },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("edit_active_project_btn")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit Project")
                                        }
                                    }
                                }
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LogoSlotCard(
                                            label = "Client / Employer",
                                            partyName = proj.employer,
                                            logoDataUri = proj.resolvedEmployerLogo(),
                                            canEdit = canAdmin,
                                            modifier = Modifier.weight(1f),
                                            onPickGallery = {
                                                pendingLogoSlot = LogoSlot.EMPLOYER
                                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            onCaptureCamera = { logoCameraSlot = LogoSlot.EMPLOYER },
                                            onRemove = {
                                                onUpdateProject(proj.copy(employerLogoDataUri = null, logoDataUri = null))
                                            }
                                        )
                                        LogoSlotCard(
                                            label = "Consultant",
                                            partyName = proj.consultant,
                                            logoDataUri = proj.resolvedConsultantLogo(),
                                            canEdit = canAdmin,
                                            modifier = Modifier.weight(1f),
                                            onPickGallery = {
                                                pendingLogoSlot = LogoSlot.CONSULTANT
                                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            onCaptureCamera = { logoCameraSlot = LogoSlot.CONSULTANT },
                                            onRemove = {
                                                onUpdateProject(proj.copy(consultantLogoDataUri = null))
                                            }
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        LogoSlotCard(
                                            label = "Main Contractor",
                                            partyName = proj.contractor,
                                            logoDataUri = proj.resolvedContractorLogo(),
                                            canEdit = canAdmin,
                                            modifier = Modifier.weight(1f),
                                            onPickGallery = {
                                                pendingLogoSlot = LogoSlot.CONTRACTOR
                                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            onCaptureCamera = { logoCameraSlot = LogoSlot.CONTRACTOR },
                                            onRemove = {
                                                onUpdateProject(proj.copy(contractorLogoDataUri = null))
                                            }
                                        )
                                        LogoSlotCard(
                                            label = "Sub-Contractor",
                                            partyName = proj.subContractor,
                                            logoDataUri = proj.resolvedSubContractorLogo(),
                                            canEdit = canAdmin,
                                            modifier = Modifier.weight(1f),
                                            onPickGallery = {
                                                pendingLogoSlot = LogoSlot.SUB_CONTRACTOR
                                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            },
                                            onCaptureCamera = { logoCameraSlot = LogoSlot.SUB_CONTRACTOR },
                                            onRemove = {
                                                onUpdateProject(proj.copy(subContractorLogoDataUri = null))
                                            }
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    color = PrimaryBlueContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("consultant_request_template_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Consultant Sample Request Page",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Navy800
                                                )
                                                Text(
                                                    text = proj.consultantRequestTemplateFileName?.let {
                                                        "Uploaded: $it"
                                                    } ?: "No sample request file uploaded yet. Upload consultant's format to maintain request quality.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (canAdmin) {
                                                OutlinedButton(
                                                    onClick = {
                                                        consultantTemplatePicker.launch(arrayOf("application/pdf", "image/*", "*/*"))
                                                    },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("upload_consultant_template_btn")
                                                ) {
                                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(if (proj.consultantRequestTemplateFileName == null) "Upload" else "Replace")
                                                }
                                            }
                                        }
                                        if (!proj.consultantRequestTemplateNotes.isNullOrBlank()) {
                                            Text(
                                                text = "Format Notes: ${proj.consultantRequestTemplateNotes}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Navy800
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text("Project: ${proj.projectName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                        Text("Contract No.: ${proj.contractNumber}", style = MaterialTheme.typography.bodySmall)
                                        Text("Location: ${proj.location ?: "-"}", style = MaterialTheme.typography.bodySmall)
                                        Text("Sub-Contractor: ${proj.subContractor ?: "-"}", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = "Dates: ${proj.startDate ?: "-"} to ${proj.completionDate ?: "-"}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (!proj.description.isNullOrBlank()) {
                                            Text(
                                                text = proj.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Project Documents (${proj.projectDocuments.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (canAdmin) {
                                        OutlinedButton(
                                            onClick = {
                                                projectDocPicker.launch(arrayOf("application/pdf", "image/*", "*/*"))
                                            },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Upload Doc")
                                        }
                                    }
                                }
                                if (proj.projectDocuments.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        proj.projectDocuments.forEach { doc ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(doc.fileName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("Added ${doc.uploadedAtDisplay}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    if (canAdmin) {
                                                        IconButton(
                                                            onClick = { onRemoveProjectDocument(doc.docId) }
                                                        ) {
                                                            Icon(Icons.Default.Delete, contentDescription = "Remove document", modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "active_proj_signatures_${proj.id}") {
                            var prepName by remember(proj.id, proj.preparedByName) { mutableStateOf(proj.preparedByName.orEmpty()) }
                            var checkName by remember(proj.id, proj.checkedByName) { mutableStateOf(proj.checkedByName.orEmpty()) }
                            var approveName by remember(proj.id, proj.approvedByName) { mutableStateOf(proj.approvedByName.orEmpty()) }

                            SectionCard(
                                title = "PDF Cover Sign-Off & Digital Signature",
                                subtitle = "Embedded on the PDF cover page and approval block for consultant submissions.",
                                leadingIcon = Icons.Default.Draw
                            ) {
                                OutlinedTextField(
                                    value = prepName,
                                    onValueChange = { prepName = it },
                                    label = { Text("Prepared By (QA/QC / Lab Technician)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = checkName,
                                    onValueChange = { checkName = it },
                                    label = { Text("Checked / Witnessed By (Site Engineer)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = approveName,
                                    onValueChange = { approveName = it },
                                    label = { Text("Approved By (Consultant RE)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                if (!proj.preparedBySignatureDataUri.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        color = PureWhite,
                                        modifier = Modifier.fillMaxWidth().height(64.dp)
                                    ) {
                                        AsyncImage(
                                            model = proj.preparedBySignatureDataUri,
                                            contentDescription = "Saved digital signature",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize().padding(6.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { showSignaturePad = true },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_signature_pad_btn")
                                    ) {
                                        Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (proj.preparedBySignatureDataUri.isNullOrBlank()) "Draw Signature" else "Re-Sign")
                                    }
                                    Button(
                                        onClick = {
                                            onUpdateProject(
                                                proj.copy(
                                                    preparedByName = prepName.trim().ifBlank { null },
                                                    checkedByName = checkName.trim().ifBlank { null },
                                                    approvedByName = approveName.trim().ifBlank { null }
                                                )
                                            )
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("save_signoff_names_btn")
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Save Sign-Off")
                                    }
                                }
                            }
                            if (showSignaturePad) {
                                SignaturePadDialog(
                                    title = "Prepared By Digital Signature",
                                    onDismiss = { showSignaturePad = false },
                                    onSaveSignature = { dataUri ->
                                        showSignaturePad = false
                                        onUpdateProject(
                                            proj.copy(
                                                preparedByName = prepName.trim().ifBlank { userDisplayName },
                                                preparedBySignatureDataUri = dataUri
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }

                    item(key = "admob_privacy_card") {
                        val usingTestIds = AdMobManager.isUsingTestAppId() || AdMobManager.isUsingTestBannerId()
                        val hasVerifiedEmail = userEmail.contains("@")
                        SectionCard(
                            title = "Play Store Release & AdMob Readiness",
                            subtitle = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • ${BuildConfig.APPLICATION_ID}",
                            leadingIcon = Icons.Default.Shield
                        ) {
                            ReadinessCheckRow(
                                label = "AdMob Banner & App ID",
                                detail = if (usingTestIds) "Test IDs active — set live IDs in Secrets before Play upload" else "Live production AdMob IDs configured",
                                ready = !usingTestIds
                            )
                            ReadinessCheckRow(
                                label = "UMP Privacy Consent",
                                detail = consentStatusLabel,
                                ready = !privacyOptionsRequired
                            )
                            ReadinessCheckRow(
                                label = "Google Mail Auth (No Guest Mode)",
                                detail = if (hasVerifiedEmail) "Signed in via $userEmail" else "Sign in with Google Mail required",
                                ready = hasVerifiedEmail && !isGuestMode
                            )
                            ReadinessCheckRow(
                                label = "Play Store Storage Policy",
                                detail = "Uses Android Photo Picker & SAF (zero broad storage permissions)",
                                ready = true
                            )
                            ReadinessCheckRow(
                                label = "Instant Field Alerts Permission",
                                detail = if (notificationsGranted) "POST_NOTIFICATIONS granted for fail/retest & chat alerts" else "Tap below to enable system alert notifications",
                                ready = notificationsGranted
                            )
                            privacyMessage?.let { msg ->
                                Spacer(Modifier.height(4.dp))
                                Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(8.dp))
                            if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Button(
                                    onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("enable_notifications_btn")
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Enable Instant Alerts")
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    val act = context as? Activity
                                    if (act != null) {
                                        AdMobManager.showPrivacyOptionsForm(act) { err ->
                                            privacyMessage = err ?: "Privacy preferences updated."
                                        }
                                    } else {
                                        privacyMessage = "Privacy form unavailable in this view."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("privacy_options_btn")
                            ) {
                                Text(if (privacyOptionsRequired) "Manage Privacy Consent (Required)" else "Privacy & Ad Preferences")
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = onOpenPrivacyPolicy,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_privacy_policy_btn")
                            ) {
                                Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Privacy Policy & Ad Disclosure")
                            }
                        }
                    }

                    item(key = "appearance_and_security_card") {
                        SectionCard(
                            title = "Appearance, Sunlight Mode & App Lock",
                            subtitle = "High-Contrast Sunlight theme boosts outdoor readability. App Lock protects records on shared site devices.",
                            leadingIcon = Icons.Default.Palette
                        ) {
                            Text(
                                "Display Theme",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AppThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = themeMode == mode,
                                        onClick = { onSetThemeMode(mode) },
                                        label = { Text(mode.label) },
                                        modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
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
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(
                                            "App Lock (PIN / Fingerprint)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            if (appLockEnabled) "Enabled (salted SHA-256 PIN + device lock)" else "Off — tap to protect shared devices",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = appLockEnabled,
                                    onCheckedChange = { enable ->
                                        if (enable) showSetupPinDialog = true else onDisableAppLock()
                                    },
                                    modifier = Modifier.testTag("app_lock_switch")
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onRequestDeleteAccount,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_delete_account_btn")
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Delete My Account & Cloud Data")
                            }
                        }
                    }

                    if (projects.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.Business, contentDescription = null, modifier = Modifier.size(36.dp), tint = Navy800)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "No projects created yet. Tap 'Add New Project' above to initialize your first FDT register.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    items(projects, key = { it.id }) { proj ->
                        val isSelected = proj.id == activeProject?.id
                        val role = proj.roleFor(userId)
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                if (isSelected) 2.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val thumb = proj.resolvedEmployerLogo()
                                        if (!thumb.isNullOrBlank()) {
                                            AsyncImage(
                                                model = thumb,
                                                contentDescription = "Employer Logo",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                            Spacer(Modifier.width(10.dp))
                                        }
                                        Column {
                                            Text(
                                                text = proj.projectName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Contract: ${proj.contractNumber} • ${proj.roleDisplayLabelFor(userId)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (!isSelected) {
                                        OutlinedButton(onClick = { onSelectProject(proj.id) }) {
                                            Text("Select")
                                        }
                                    } else {
                                        Surface(color = PassGreenContainer, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                text = "Selected",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PassGreen,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Client: ${proj.employer ?: "-"} | Consultant: ${proj.consultant ?: "-"} | Contr.: ${proj.contractor ?: "-"} | Sub: ${proj.subContractor ?: "-"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (role.canAdminProject) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Switch(
                                                checked = proj.active,
                                                onCheckedChange = { checked -> onSetProjectActive(proj.id, checked) }
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (proj.active) "Project Active" else "Archived (Preserved)",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                        TextButton(onClick = { editingProject = proj }) {
                                            Text("Edit")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = PassGreenContainer.copy(alpha = 0.28f)),
                            border = BorderStroke(1.dp, PassGreen.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("non_destructive_protection_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = PassGreen)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Non-Destructive Data Protection & Cloud Backup",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PassGreen
                                    )
                                }
                                Text(
                                    text = "Zero-deletion protection is active: projects, FDT registers, material quality reports, team chat, and company logos are never deleted during edits or mid-project register imports.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!lastBackupAtDisplay.isNullOrBlank()) {
                                    Text(
                                        text = "Last Backup: $lastBackupAtDisplay${lastBackupTarget?.let { " • $it" } ?: ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PassGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Button(
                                    onClick = onBackupToGoogleMail,
                                    enabled = activeProject != null && userEmail.contains("@"),
                                    colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_mail_backup_btn")
                                ) {
                                    Icon(Icons.Default.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (userEmail.contains("@")) "Backup to Google Mail ($userEmail)" else "Backup to Google Mail",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (driveBackupFolderName.isNullOrBlank()) {
                                            driveFolderPickerLauncher.launch(null)
                                        } else {
                                            onBackupToSavedDriveFolder()
                                        }
                                    },
                                    enabled = activeProject != null,
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_one_tap_drive_folder_btn")
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (driveBackupFolderName.isNullOrBlank()) {
                                            "Pick Google Drive Folder (One-Tap Backup)"
                                        } else {
                                            "One-Tap Backup → $driveBackupFolderName"
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!driveBackupFolderName.isNullOrBlank()) {
                                    TextButton(
                                        onClick = { driveFolderPickerLauncher.launch(null) },
                                        modifier = Modifier.align(Alignment.End).testTag("admin_change_drive_folder_btn")
                                    ) {
                                        Text("Change Backup Folder")
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                            driveBackupSaveLauncher.launch("FDT_Pro_Drive_Backup_$stamp.zip")
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_drive_backup_btn")
                                    ) {
                                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Drive Backup (.zip)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            driveBackupRestoreLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_drive_restore_btn")
                                    ) {
                                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Verify & Restore", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onExportWebCompanion,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_export_web_portal_btn")
                                ) {
                                    Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export Web & Desktop Companion (.html)")
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (activeProject == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Select a project first.")
                    }
                } else {
                    val canAdmin = activeProject.roleFor(userId).canAdminProject
                    var prefix by remember(activeProject.id) { mutableStateOf(activeProject.refPrefix) }
                    var seq by remember(activeProject.id) { mutableStateOf(activeProject.nextRefSequence.toString()) }
                    var defaultThresh by remember(activeProject.id) {
                        mutableStateOf(activeProject.defaultAcceptanceCriteria?.toString().orEmpty())
                    }
                    var layerKey by remember { mutableStateOf("Embankment") }
                    var layerVal by remember { mutableStateOf("") }
                    var newPackage by remember { mutableStateOf("") }
                    var newRoad by remember { mutableStateOf("") }
                    var newLayer by remember { mutableStateOf("") }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "presets_and_calibration_shortcuts") {
                            val calAlerts = sandConeCalibrations.count {
                                evaluateCalibrationExpiry(it.expiryDate) != CalibrationExpiryStatus.VALID
                            }
                            SectionCard(
                                title = "Proctor Presets & Sand Cone Calibration",
                                subtitle = "Reuse lab MDD/OMC curves across tests and monitor cone calibration expiry dates.",
                                leadingIcon = Icons.Default.Science
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showProctorDialog = true },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_proctor_presets_btn")
                                    ) {
                                        Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Proctor (${proctorPresets.size})", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { showCalibrationDialog = true },
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_calibration_log_btn")
                                    ) {
                                        Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (calAlerts > 0) "Cones ($calAlerts alert)" else "Cones (${sandConeCalibrations.size})",
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            SectionCard(
                                title = "Project Specification Scanner",
                                subtitle = "Upload project specification (PDF, image, or TXT) to auto-extract required FDT compaction criteria."
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        specFilePicker.launch(
                                            arrayOf("application/pdf", "image/*", "text/plain", "text/csv")
                                        )
                                    },
                                    enabled = canAdmin && specScanState !is SpecScanUiState.Loading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("upload_spec_btn")
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (canAdmin) "Upload & Scan Specification File"
                                        else "Administrator Role Required to Scan"
                                    )
                                }

                                when (specScanState) {
                                    is SpecScanUiState.Idle -> Unit
                                    is SpecScanUiState.Loading -> {
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = "Scanning '${specScanState.fileName}' for compaction & FDT clauses...",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                    is SpecScanUiState.Error -> {
                                        Spacer(Modifier.height(10.dp))
                                        Surface(
                                            color = FailRed.copy(alpha = 0.1f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = specScanState.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = FailRed,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(onClick = onDismissSpecPreview) {
                                                    Text("Dismiss")
                                                }
                                            }
                                        }
                                    }
                                    is SpecScanUiState.Preview -> {
                                        val spec = specScanState.spec
                                        Spacer(Modifier.height(10.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("spec_preview_card")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Default.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = Navy800,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        text = "Extracted from ${spec.sourceFileName}",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                spec.defaultCompactionPct?.let {
                                                    Text(
                                                        text = "Default Min Compaction: >= $it%",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                if (spec.layerCriteria.isNotEmpty()) {
                                                    Text("Layer Criteria:", style = MaterialTheme.typography.labelMedium)
                                                    spec.layerCriteria.forEach { (layer, pct) ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text("• $layer", style = MaterialTheme.typography.bodySmall)
                                                            Text(">= $pct%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                                spec.liftThicknessNote?.let {
                                                    Text("Lift Thickness: $it", style = MaterialTheme.typography.bodySmall)
                                                }
                                                spec.testingFrequencyNote?.let {
                                                    Text("Testing Frequency: $it", style = MaterialTheme.typography.bodySmall)
                                                }
                                                spec.moistureToleranceNote?.let {
                                                    Text("Moisture Tolerance: $it", style = MaterialTheme.typography.bodySmall)
                                                }
                                                if (spec.summaryNotes.isNotBlank()) {
                                                    Text(
                                                        text = spec.summaryNotes,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = onDismissSpecPreview,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                    ) { Text("Discard") }
                                                    Button(
                                                        onClick = { onApplySpecification(spec) },
                                                        modifier = Modifier
                                                            .weight(1.4f)
                                                            .height(48.dp)
                                                            .testTag("apply_spec_btn")
                                                    ) {
                                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Apply to Project")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (!savedSpecSummary.isNullOrBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Surface(
                                        color = PassGreen.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("saved_spec_summary_box")
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.Description,
                                                    contentDescription = null,
                                                    tint = PassGreen,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "Active Specification Notes",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = PassGreen,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = savedSpecSummary,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            SectionCard(
                                title = "Reference Numbering & Default Criteria",
                                subtitle = if (canAdmin) "Configure automatic FDT reference numbering and minimum compaction threshold." else "Lead QA/QC Engineer access required to modify."
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = prefix,
                                        onValueChange = { prefix = it },
                                        label = { Text("Ref Prefix (e.g. GTL-EW-FDT-)") },
                                        enabled = canAdmin,
                                        singleLine = true,
                                        modifier = Modifier.weight(1.2f)
                                    )
                                    OutlinedTextField(
                                        value = seq,
                                        onValueChange = { seq = it },
                                        label = { Text("Next Sequence") },
                                        enabled = canAdmin,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = defaultThresh,
                                    onValueChange = { defaultThresh = it },
                                    label = { Text("Default Min Compaction (%) — blank = Manual") },
                                    enabled = canAdmin,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (canAdmin) {
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            onUpdateProject(
                                                activeProject.copy(
                                                    refPrefix = prefix.ifBlank { "FDT-" },
                                                    nextRefSequence = seq.toLongOrNull() ?: activeProject.nextRefSequence,
                                                    defaultAcceptanceCriteria = defaultThresh.toDoubleOrNull()
                                                )
                                            )
                                        },
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Save Numbering & Default")
                                    }
                                }
                            }
                        }

                        item {
                            SectionCard(title = "Layer-Specific Acceptance Criteria") {
                                activeProject.layerAcceptanceCriteria.forEach { (layer, pct) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(layer, style = MaterialTheme.typography.bodyMedium)
                                        Text(">= $pct%", fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (canAdmin) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OptionPickerField(
                                            label = "Layer Type",
                                            selected = layerKey,
                                            options = activeProject.layerOptions,
                                            onSelect = { layerKey = it },
                                            modifier = Modifier.weight(1.2f)
                                        )
                                        OutlinedTextField(
                                            value = layerVal,
                                            onValueChange = { layerVal = it },
                                            label = { Text("Min %") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(0.8f)
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = {
                                            val pct = layerVal.toDoubleOrNull()
                                            if (layerKey.isNotBlank() && pct != null) {
                                                val map = activeProject.layerAcceptanceCriteria.toMutableMap()
                                                map[layerKey.trim()] = pct
                                                onUpdateProject(activeProject.copy(layerAcceptanceCriteria = map))
                                                layerVal = ""
                                            }
                                        },
                                        modifier = Modifier.align(Alignment.End)
                                    ) { Text("Set Layer Criterion") }
                                }
                            }
                        }

                        item {
                            SectionCard(title = "Customizable Dropdown Options") {
                                Text("Packages", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    activeProject.packageOptions.forEach { opt ->
                                        InputChip(
                                            selected = false,
                                            onClick = {
                                                if (canAdmin) {
                                                    onUpdateProject(activeProject.copy(packageOptions = activeProject.packageOptions - opt))
                                                }
                                            },
                                            label = { Text(opt) }
                                        )
                                    }
                                }
                                if (canAdmin) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = newPackage,
                                            onValueChange = { newPackage = it },
                                            label = { Text("Add Package") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                if (newPackage.isNotBlank()) {
                                                    onUpdateProject(activeProject.copy(packageOptions = (activeProject.packageOptions + newPackage.trim()).distinct()))
                                                    newPackage = ""
                                                }
                                            },
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        ) { Text("Add") }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Text("Roads / Structures", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    activeProject.roadOptions.forEach { opt ->
                                        InputChip(
                                            selected = false,
                                            onClick = {
                                                if (canAdmin) {
                                                    onUpdateProject(activeProject.copy(roadOptions = activeProject.roadOptions - opt))
                                                }
                                            },
                                            label = { Text(opt) }
                                        )
                                    }
                                }
                                if (canAdmin) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = newRoad,
                                            onValueChange = { newRoad = it },
                                            label = { Text("Add Road/Structure") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                if (newRoad.isNotBlank()) {
                                                    onUpdateProject(activeProject.copy(roadOptions = (activeProject.roadOptions + newRoad.trim()).distinct()))
                                                    newRoad = ""
                                                }
                                            },
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        ) { Text("Add") }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Text("Layer References", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    activeProject.layerOptions.forEach { opt ->
                                        InputChip(
                                            selected = false,
                                            onClick = {
                                                if (canAdmin) {
                                                    onUpdateProject(activeProject.copy(layerOptions = activeProject.layerOptions - opt))
                                                }
                                            },
                                            label = { Text(opt) }
                                        )
                                    }
                                }
                                if (canAdmin) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = newLayer,
                                            onValueChange = { newLayer = it },
                                            label = { Text("Add Layer Type") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                if (newLayer.isNotBlank()) {
                                                    onUpdateProject(activeProject.copy(layerOptions = (activeProject.layerOptions + newLayer.trim()).distinct()))
                                                    newLayer = ""
                                                }
                                            },
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        ) { Text("Add") }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (activeProject == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Select a project first.")
                    }
                } else {
                    val isOwner = activeProject.isOwner(userId)
                    var inviteIdentifier by remember { mutableStateOf("") }

                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            SectionCard(
                                title = "QA/QC Engineer Team",
                                subtitle = "One key role: every member collaborates as a QA/QC Engineer on FDTs, lab reports, WIRs, site photos, and team chat."
                            ) {
                                if (isOwner) {
                                    OutlinedTextField(
                                        value = inviteIdentifier,
                                        onValueChange = { inviteIdentifier = it },
                                        label = { Text("Team Member Google Mail or UID") },
                                        placeholder = { Text("colleague@gmail.com") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("invite_uid_input")
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "When added by Google Mail, your teammate joins automatically the moment they sign into FDT Pro with that Google Mail.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            val value = inviteIdentifier.trim()
                                            if (value.isNotBlank()) {
                                                onAddMember(value, ProjectRole.QA_QC_Engineer)
                                                inviteIdentifier = ""
                                            }
                                        },
                                        enabled = inviteIdentifier.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("grant_project_access_btn")
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add QA/QC Engineer")
                                    }
                                    if (activeProject.memberUids.size > 1) {
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = onSyncTeamAccess,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("sync_team_access_btn")
                                        ) {
                                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Sync Team Access to All Records")
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "You are collaborating on this project as a QA/QC Engineer. Only the Lead QA/QC Engineer (${activeProject.ownerEmail ?: "Owner"}) can add or remove members.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = onSendDailyDigest,
                                    colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("send_daily_digest_btn")
                                ) {
                                    Icon(Icons.Default.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Email Daily Team Activity Digest (Gmail)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        item {
                            var sectionInput by remember { mutableStateOf("") }
                            var assigneeEmail by remember(activeProject.id) {
                                mutableStateOf(activeProject.memberEmails.firstOrNull { !it.equals(userEmail, true) } ?: userEmail)
                            }
                            SectionCard(
                                title = "Chainage & WIR Assignments",
                                subtitle = "Assign road sections, chainages, or WIR numbers to specific QA/QC Engineers."
                            ) {
                                if (isOwner) {
                                    OutlinedTextField(
                                        value = sectionInput,
                                        onValueChange = { sectionInput = it },
                                        label = { Text("Road Section / Chainage / WIR") },
                                        placeholder = { Text("e.g. Ch 1+200–1+800 or WIR-042") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("assign_section_input")
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    val candidateEmails = (activeProject.memberEmails + listOfNotNull(userEmail.takeIf { it.contains("@") }))
                                        .map { it.trim().lowercase() }
                                        .distinct()
                                    if (candidateEmails.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            candidateEmails.forEach { cand ->
                                                FilterChip(
                                                    selected = assigneeEmail.equals(cand, ignoreCase = true),
                                                    onClick = { assigneeEmail = cand },
                                                    label = { Text(cand.substringBefore("@"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                    }
                                    OutlinedTextField(
                                        value = assigneeEmail,
                                        onValueChange = { assigneeEmail = it },
                                        label = { Text("Assigned Engineer Google Mail") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("assign_engineer_email_input")
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            onAssignSection(sectionInput, assigneeEmail)
                                            sectionInput = ""
                                        },
                                        enabled = sectionInput.isNotBlank() && assigneeEmail.contains("@"),
                                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("save_section_assignment_btn")
                                    ) {
                                        Text("Assign Section / WIR")
                                    }
                                }
                                if (activeProject.chainageAssignments.isEmpty()) {
                                    Text(
                                        text = "No chainage or WIR assignments yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Spacer(Modifier.height(6.dp))
                                    activeProject.chainageAssignments.entries.forEach { (section, engEmail) ->
                                        Surface(
                                            color = PrimaryBlueContainer.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(section, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                                    Text(engEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                if (isOwner) {
                                                    IconButton(onClick = { onRemoveSectionAssignment(section) }) {
                                                        Icon(Icons.Default.Delete, contentDescription = "Remove assignment $section", tint = FailRed)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (activeProject.memberEmails.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Google Mail Access (${activeProject.memberEmails.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            items(activeProject.memberEmails, key = { "email_$it" }) { memberEmail ->
                                val isLeadEmail = activeProject.ownerEmail?.equals(memberEmail, ignoreCase = true) == true
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (memberEmail.equals(userEmail, ignoreCase = true)) "$memberEmail (You)" else memberEmail,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = if (isLeadEmail) "QA/QC Engineer (Lead • Owner)" else "QA/QC Engineer (Invited Collaborator)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isLeadEmail) PassGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isOwner && !isLeadEmail) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        GoogleDriveBackupManager.shareTeamInviteToGoogleMail(
                                                            context = context,
                                                            projectName = activeProject.projectName,
                                                            contractNumber = activeProject.contractNumber,
                                                            recipientEmail = memberEmail,
                                                            inviterName = userDisplayName,
                                                            inviterEmail = userEmail
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("send_invite_email_btn")
                                                ) {
                                                    Icon(Icons.Default.MailOutline, contentDescription = "Send invite email to $memberEmail")
                                                }
                                                IconButton(
                                                    onClick = { onRemoveMember(memberEmail) },
                                                    modifier = Modifier.testTag("remove_member_email_btn")
                                                ) {
                                                    Icon(Icons.Default.PersonRemove, contentDescription = "Remove $memberEmail", tint = FailRed)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Joined Members (${activeProject.memberUids.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        items(activeProject.memberUids, key = { "uid_$it" }) { memberUid ->
                            val isLeadMember = activeProject.isOwner(memberUid)
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (memberUid == userId) "$memberUid (You)" else memberUid,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = activeProject.roleDisplayLabelFor(memberUid),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isLeadMember) PassGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (isLeadMember) {
                                                "Full project access, team invites, settings & Google Mail backups"
                                            } else {
                                                "Create/edit FDTs, lab reports, WIRs, site photos, original verification & chat"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isOwner && !isLeadMember) {
                                        IconButton(
                                            onClick = { onRemoveMember(memberUid) },
                                            modifier = Modifier.testTag("remove_member_uid_btn")
                                        ) {
                                            Icon(Icons.Default.PersonRemove, contentDescription = "Remove member $memberUid", tint = FailRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (auditLogs.isEmpty()) {
                        item {
                            Text(
                                "No audit log entries recorded yet.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(auditLogs, key = { it.id }) { log ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${log.action} • ${log.entityRef ?: log.entityId}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = log.actorRole ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = "Actor: ${log.actorName ?: log.actorUid}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!log.previousSummary.isNullOrBlank()) {
                                        Text("Prev: ${log.previousSummary}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (!log.newSummary.isNullOrBlank()) {
                                        Text("New: ${log.newSummary}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (!log.notes.isNullOrBlank()) {
                                        Text(
                                            "Notes: ${log.notes}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSetupPinDialog) {
        SetupPinDialog(
            onDismiss = { showSetupPinDialog = false },
            onConfirmPin = { pin ->
                showSetupPinDialog = false
                onEnableAppLock(pin)
            }
        )
    }

    if (showProctorDialog) {
        ProctorPresetsDialog(
            presets = proctorPresets,
            layerSuggestions = activeProject?.layerOptions.orEmpty(),
            onDismiss = { showProctorDialog = false },
            onSavePreset = onSaveProctorPreset,
            onDeletePreset = onDeleteProctorPreset
        )
    }

    if (showCalibrationDialog) {
        SandConeCalibrationDialog(
            calibrations = sandConeCalibrations,
            onDismiss = { showCalibrationDialog = false },
            onSave = onSaveSandConeCalibration,
            onDelete = onDeleteSandConeCalibration
        )
    }

    if (showSetupPinDialog) {
        SetupPinDialog(
            onDismiss = { showSetupPinDialog = false },
            onConfirmPin = { pin ->
                showSetupPinDialog = false
                onEnableAppLock(pin)
            }
        )
    }

    if (showProctorDialog) {
        ProctorPresetsDialog(
            presets = proctorPresets,
            layerSuggestions = activeProject?.layerOptions.orEmpty(),
            onDismiss = { showProctorDialog = false },
            onSavePreset = onSaveProctorPreset,
            onDeletePreset = onDeleteProctorPreset
        )
    }

    if (showCalibrationDialog) {
        SandConeCalibrationDialog(
            calibrations = sandConeCalibrations,
            onDismiss = { showCalibrationDialog = false },
            onSave = onSaveSandConeCalibration,
            onDelete = onDeleteSandConeCalibration
        )
    }

    if (showCreateDialog) {
        ProjectEditorDialog(
            initialProject = null,
            onDismiss = { showCreateDialog = false },
            onSaveNew = { name, contract, emp, cons, contr, subContr, loc, start, comp, desc, prefix, seq, thresh, empLogo, consLogo, contrLogo, subLogo, tmplName, tmplMime, tmplUri, tmplNotes ->
                onCreateProject(
                    name, contract, emp, cons, contr, subContr, loc, start, comp, desc, prefix, seq, thresh,
                    empLogo, consLogo, contrLogo, subLogo, tmplName, tmplMime, tmplUri, tmplNotes
                )
                showCreateDialog = false
            },
            onSaveEdit = {}
        )
    }

    editingProject?.let { target ->
        ProjectEditorDialog(
            initialProject = target,
            onDismiss = { editingProject = null },
            onSaveNew = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
            onSaveEdit = { updated ->
                onUpdateProject(updated)
                editingProject = null
            }
        )
    }

    logoCameraSlot?.let { slot ->
        CameraCaptureDialog(
            initialKind = AttachmentKind.SITE_PHOTO,
            allowKindSelection = false,
            targetRecordLabel = slot.label,
            onDismiss = { logoCameraSlot = null },
            onPhotoCaptured = { dataUri, _, _ ->
                logoCameraSlot = null
                activeProject?.let { proj ->
                    val updated = applyLogoToProject(proj, slot, dataUri)
                    onUpdateProject(updated)
                }
            },
            onPickFromGallery = {
                val chosenSlot = slot
                logoCameraSlot = null
                pendingLogoSlot = chosenSlot
                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }

    cropLogoJob?.let { (slot, bmp) ->
        ImageCropEnhanceDialog(
            sourceBitmap = bmp,
            title = "Preview & Crop ${slot.label}",
            isLogo = true,
            defaultEnhanceContrast = false,
            onDismiss = { cropLogoJob = null },
            onConfirmDataUri = { dataUri ->
                cropLogoJob = null
                activeProject?.let { proj ->
                    onUpdateProject(applyLogoToProject(proj, slot, dataUri))
                }
            }
        )
    }
}

private fun applyLogoToProject(project: FdtProject, slot: LogoSlot, dataUri: String?): FdtProject =
    when (slot) {
        LogoSlot.EMPLOYER -> project.copy(employerLogoDataUri = dataUri, logoDataUri = dataUri)
        LogoSlot.CONSULTANT -> project.copy(consultantLogoDataUri = dataUri)
        LogoSlot.CONTRACTOR -> project.copy(contractorLogoDataUri = dataUri)
        LogoSlot.SUB_CONTRACTOR -> project.copy(subContractorLogoDataUri = dataUri)
    }

@Composable
private fun LogoSlotCard(
    label: String,
    partyName: String?,
    logoDataUri: String?,
    canEdit: Boolean,
    modifier: Modifier = Modifier,
    onPickGallery: () -> Unit,
    onCaptureCamera: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!partyName.isNullOrBlank()) {
                Text(
                    text = partyName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                if (!logoDataUri.isNullOrBlank()) {
                    AsyncImage(
                        model = logoDataUri,
                        contentDescription = "$label Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                } else {
                    Text(
                        text = "No Logo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (canEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = onPickGallery) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Pick $label", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onCaptureCamera) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = "Capture $label", modifier = Modifier.size(18.dp))
                    }
                    if (!logoDataUri.isNullOrBlank()) {
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove $label", tint = FailRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectEditorDialog(
    initialProject: FdtProject?,
    onDismiss: () -> Unit,
    onSaveNew: (
        name: String,
        contract: String,
        employer: String,
        consultant: String,
        contractor: String,
        subContractor: String,
        location: String,
        startDate: String,
        completionDate: String,
        description: String,
        prefix: String,
        seq: Long,
        threshold: Double?,
        employerLogoDataUri: String?,
        consultantLogoDataUri: String?,
        contractorLogoDataUri: String?,
        subContractorLogoDataUri: String?,
        consultantRequestTemplateFileName: String?,
        consultantRequestTemplateMimeType: String?,
        consultantRequestTemplateDataUri: String?,
        consultantRequestTemplateNotes: String?
    ) -> Unit,
    onSaveEdit: (FdtProject) -> Unit
) {
    val context = LocalContext.current
    var name by remember(initialProject) { mutableStateOf(initialProject?.projectName.orEmpty()) }
    var contract by remember(initialProject) { mutableStateOf(initialProject?.contractNumber.orEmpty()) }
    var location by remember(initialProject) { mutableStateOf(initialProject?.location.orEmpty()) }
    var employer by remember(initialProject) { mutableStateOf(initialProject?.employer.orEmpty()) }
    var consultant by remember(initialProject) { mutableStateOf(initialProject?.consultant.orEmpty()) }
    var contractor by remember(initialProject) { mutableStateOf(initialProject?.contractor.orEmpty()) }
    var subContractor by remember(initialProject) { mutableStateOf(initialProject?.subContractor.orEmpty()) }
    var startDate by remember(initialProject) { mutableStateOf(initialProject?.startDate.orEmpty()) }
    var completionDate by remember(initialProject) { mutableStateOf(initialProject?.completionDate.orEmpty()) }
    var description by remember(initialProject) { mutableStateOf(initialProject?.description.orEmpty()) }
    var prefix by remember(initialProject) { mutableStateOf(initialProject?.refPrefix ?: "FDT-") }
    var seq by remember(initialProject) { mutableStateOf((initialProject?.nextRefSequence ?: 1L).toString()) }
    var threshold by remember(initialProject) {
        mutableStateOf((initialProject?.defaultAcceptanceCriteria ?: 95.0).toString())
    }

    var employerLogo by remember(initialProject) { mutableStateOf(initialProject?.resolvedEmployerLogo()) }
    var consultantLogo by remember(initialProject) { mutableStateOf(initialProject?.resolvedConsultantLogo()) }
    var contractorLogo by remember(initialProject) { mutableStateOf(initialProject?.resolvedContractorLogo()) }
    var subContractorLogo by remember(initialProject) { mutableStateOf(initialProject?.resolvedSubContractorLogo()) }
    var activeLogoPickSlot by remember { mutableStateOf<LogoSlot?>(null) }

    var templateFileName by remember(initialProject) { mutableStateOf(initialProject?.consultantRequestTemplateFileName) }
    var templateMimeType by remember(initialProject) { mutableStateOf(initialProject?.consultantRequestTemplateMimeType) }
    var templateDataUri by remember(initialProject) { mutableStateOf(initialProject?.consultantRequestTemplateDataUri) }
    var templateNotes by remember(initialProject) { mutableStateOf(initialProject?.consultantRequestTemplateNotes.orEmpty()) }

    val dialogLogoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = activeLogoPickSlot
        activeLogoPickSlot = null
        if (uri != null && slot != null) {
            val bmp = SitePhotoUtils.decodeUriToBitmap(context, uri)
            if (bmp != null) {
                val encoded = SitePhotoUtils.encodeLogoBitmapToDataUri(bmp)
                when (slot) {
                    LogoSlot.EMPLOYER -> employerLogo = encoded
                    LogoSlot.CONSULTANT -> consultantLogo = encoded
                    LogoSlot.CONTRACTOR -> contractorLogo = encoded
                    LogoSlot.SUB_CONTRACTOR -> subContractorLogo = encoded
                }
            }
        }
    }

    val dialogTemplatePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            templateFileName = resolveDocumentDisplayName(context, uri)
            templateMimeType = context.contentResolver.getType(uri) ?: "application/pdf"
            templateDataUri = readSmallFileAsDataUri(context, uri, templateMimeType ?: "application/pdf")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialProject == null) "Create Civil Engineering Project" else "Edit Project Details") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("1. Project Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = contract, onValueChange = { contract = it }, label = { Text("2. Contract Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("3. Project Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = employer, onValueChange = { employer = it }, label = { Text("4. Client / Employer Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = consultant, onValueChange = { consultant = it }, label = { Text("5. Consultant Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = contractor, onValueChange = { contractor = it }, label = { Text("6. Main Contractor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = subContractor, onValueChange = { subContractor = it }, label = { Text("7. Sub-Contractor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Text(
                        text = "Company Logos (Client, Consultant, Main & Sub-Contractor)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                activeLogoPickSlot = LogoSlot.EMPLOYER
                                dialogLogoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(if (employerLogo != null) "Client ✓" else "Client Logo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                activeLogoPickSlot = LogoSlot.CONSULTANT
                                dialogLogoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(if (consultantLogo != null) "Consultant ✓" else "Consultant", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                activeLogoPickSlot = LogoSlot.CONTRACTOR
                                dialogLogoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(if (contractorLogo != null) "Main Contr. ✓" else "Main Contr.", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                activeLogoPickSlot = LogoSlot.SUB_CONTRACTOR
                                dialogLogoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(if (subContractorLogo != null) "Sub-Contr. ✓" else "Sub-Contr.", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                item {
                    Surface(
                        color = PrimaryBlueContainer.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Consultant Sample Request Page",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = { dialogTemplatePicker.launch(arrayOf("application/pdf", "image/*", "*/*")) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dialog_upload_consultant_template_btn")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(templateFileName ?: "Upload Consultant Sample Request Page")
                            }
                            OutlinedTextField(
                                value = templateNotes,
                                onValueChange = { templateNotes = it },
                                label = { Text("Request Page Structure Notes") },
                                placeholder = { Text("e.g. Follow Consultant Form QA-FDT-04 header & boxes") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("8. Start Date") }, placeholder = { Text("YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = completionDate, onValueChange = { completionDate = it }, label = { Text("9. Completion") }, placeholder = { Text("YYYY-MM-DD") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("10. Project Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                if (initialProject == null) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("FDT Prefix") }, singleLine = true, modifier = Modifier.weight(1.2f))
                            OutlinedTextField(value = seq, onValueChange = { seq = it }, label = { Text("Start #") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.8f))
                        }
                    }
                    item {
                        OutlinedTextField(value = threshold, onValueChange = { threshold = it }, label = { Text("Default Compaction (%)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && contract.isNotBlank()) {
                        if (initialProject == null) {
                            onSaveNew(
                                name, contract, employer, consultant, contractor, subContractor, location,
                                startDate, completionDate, description, prefix,
                                seq.toLongOrNull() ?: 1L, threshold.toDoubleOrNull(),
                                employerLogo, consultantLogo, contractorLogo, subContractorLogo,
                                templateFileName, templateMimeType, templateDataUri, templateNotes.trim().ifBlank { null }
                            )
                        } else {
                            onSaveEdit(
                                initialProject.copy(
                                    projectName = name.trim(),
                                    contractNumber = contract.trim(),
                                    location = location.trim().ifBlank { null },
                                    employer = employer.trim().ifBlank { null },
                                    consultant = consultant.trim().ifBlank { null },
                                    contractor = contractor.trim().ifBlank { null },
                                    subContractor = subContractor.trim().ifBlank { null },
                                    employerLogoDataUri = employerLogo,
                                    logoDataUri = employerLogo,
                                    consultantLogoDataUri = consultantLogo,
                                    contractorLogoDataUri = contractorLogo,
                                    subContractorLogoDataUri = subContractorLogo,
                                    consultantRequestTemplateFileName = templateFileName,
                                    consultantRequestTemplateMimeType = templateMimeType,
                                    consultantRequestTemplateDataUri = templateDataUri,
                                    consultantRequestTemplateNotes = templateNotes.trim().ifBlank { null },
                                    startDate = startDate.trim().ifBlank { null },
                                    completionDate = completionDate.trim().ifBlank { null },
                                    description = description.trim().ifBlank { null }
                                )
                            )
                        }
                    }
                },
                enabled = name.isNotBlank() && contract.isNotBlank(),
                modifier = Modifier.testTag("save_project_dialog_btn")
            ) { Text(if (initialProject == null) "Create Project" else "Save Changes") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun readSmallFileAsDataUri(context: android.content.Context, uri: Uri, mimeType: String): String? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val bytes = input.readBytes()
            if (bytes.size > 450_000) return null
            val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            "data:$mimeType;base64,$b64"
        }
    } catch (_: Throwable) {
        null
    }
}

private fun resolveDocumentDisplayName(context: android.content.Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
                val name = cursor.getString(idx)
                if (!name.isNullOrBlank()) return name
            }
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "project_document" } ?: "project_document"
}

private fun roleCapabilitySummary(role: ProjectRole): String = when (role) {
    ProjectRole.Administrator -> "QA/QC Engineer (Lead): full project settings, team invites & Google Mail backups"
    else -> "QA/QC Engineer: FDT logging, lab reports, WIRs, site photos, original verification & team chat"
}

@Composable
private fun ReadinessCheckRow(
    label: String,
    detail: String,
    ready: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (ready) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = if (ready) "Ready" else "Action needed",
            tint = if (ready) PassGreen else FailRed,
            modifier = Modifier.size(18.dp).padding(top = 1.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
