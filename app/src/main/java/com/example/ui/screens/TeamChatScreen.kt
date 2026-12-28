package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AttachmentKind
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.ProjectChatMessage
import com.example.model.ProjectRole
import com.example.model.SitePhotoAttachment
import com.example.ui.components.AttachmentPreviewDialog
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.FdtNotificationHelper
import com.example.ui.components.SitePhotoUtils
import com.example.ui.theme.DeepTestContainer
import com.example.ui.theme.DeepTestIndigo
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ManualAmber
import com.example.ui.theme.ManualAmberContainer
import com.example.ui.theme.Navy800
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite

private val CHAT_ACTIVITY_TAGS = listOf(
    "Site Update",
    "Sample Collected",
    "Lab Result Ready",
    "FDT Raised",
    "Urgent"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamChatScreen(
    project: FdtProject?,
    records: List<FdtRecord>,
    messages: List<ProjectChatMessage>,
    currentUserId: String,
    popupNotificationsEnabled: Boolean,
    onTogglePopupNotifications: (Boolean) -> Unit,
    onSendMessage: (
        activityTag: String,
        linkedFdtRef: String?,
        messageText: String,
        photoDataUri: String?,
        photoCaption: String?
    ) -> Unit,
    onOpenRecordByRef: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var messageText by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf(CHAT_ACTIVITY_TAGS.first()) }
    var linkedFdtRef by remember { mutableStateOf("") }
    var showRefMenu by remember { mutableStateOf(false) }
    var pendingPhotoUri by remember { mutableStateOf<String?>(null) }
    var pendingPhotoCaption by remember { mutableStateOf("") }
    var showCameraDialog by remember { mutableStateOf(false) }
    var previewAttachment by remember { mutableStateOf<Pair<SitePhotoAttachment, String?>?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onTogglePopupNotifications(true)
        } else {
            onTogglePopupNotifications(true) // Keeps in-app popup banners active cleanly
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = SitePhotoUtils.compressUriToDataUri(context, uri, AttachmentKind.SITE_PHOTO)
            if (!encoded.isNullOrBlank()) {
                pendingPhotoUri = encoded
                if (pendingPhotoCaption.isBlank()) {
                    pendingPhotoCaption = "Site photo"
                }
            }
        }
    }

    if (project == null) {
        Box(modifier = Modifier.fillMaxSize().testTag("team_chat_screen"), contentAlignment = Alignment.Center) {
            Text("Select or create a project to open Team & Lab Activity Chat.")
        }
        return
    }

    val availableRefs = remember(records) {
        records.filter { !it.archived }.map { it.senderRefNumber }.distinct().take(40)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("team_chat_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = PrimaryBlueContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Forum, contentDescription = null, tint = PrimaryBlue)
                            }
                        }
                        Column {
                            Text(
                                text = "Site & Lab Activity Chat",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${project.projectName} • Lab Technicians & Site Engineers",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = "Popup notifications",
                            tint = if (popupNotificationsEnabled) PassGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Popups", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = popupNotificationsEnabled,
                            onCheckedChange = { enable ->
                                onTogglePopupNotifications(enable)
                                if (enable &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !FdtNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.testTag("team_chat_notif_switch")
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "No site or laboratory updates posted yet.",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Post site density updates, sample pickup notes, lab report notifications, or site photos with FDT reference tags.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id.ifBlank { "${it.senderUid}_${it.clientTimestampMs}" } }) { msg ->
                        val isMine = msg.senderUid == currentUserId
                        val (tagBg, tagFg) = when (msg.activityTag) {
                            "Urgent" -> FailRedContainer to FailRed
                            "Lab Result Ready" -> PassGreenContainer to PassGreen
                            "Sample Collected" -> ManualAmberContainer to ManualAmber
                            "FDT Raised" -> DeepTestContainer to DeepTestIndigo
                            else -> PrimaryBlueContainer to PrimaryBlue
                        }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMine) PrimaryBlueContainer.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isMine) PrimaryBlue.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = msg.senderName.ifBlank { "Team Member" },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Navy800
                                        )
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "QA/QC Engineer",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = msg.timeDisplay,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(color = tagBg, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = msg.activityTag,
                                            color = tagFg,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (!msg.linkedFdtRef.isNullOrBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.clickable { onOpenRecordByRef(msg.linkedFdtRef) }
                                        ) {
                                            Text(
                                                text = "Ref: ${msg.linkedFdtRef}",
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = PrimaryBlue,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                if (msg.messageText.isNotBlank()) {
                                    Text(
                                        text = msg.messageText,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }

                                if (!msg.photoDataUri.isNullOrBlank()) {
                                    val att = remember(msg.id, msg.photoDataUri) {
                                        SitePhotoAttachment(
                                            photoId = msg.id.ifBlank { msg.clientTimestampMs.toString() },
                                            dataUri = msg.photoDataUri,
                                            caption = msg.photoCaption ?: msg.activityTag,
                                            attachmentType = AttachmentKind.SITE_PHOTO.name,
                                            capturedByUid = msg.senderUid,
                                            capturedByName = msg.senderName,
                                            capturedAtDisplay = msg.timeDisplay
                                        )
                                    }
                                    AsyncImage(
                                        model = msg.photoDataUri,
                                        contentDescription = msg.photoCaption ?: "Chat site photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 120.dp, max = 210.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { previewAttachment = att to msg.linkedFdtRef }
                                    )
                                    if (!msg.photoCaption.isNullOrBlank()) {
                                        Text(
                                            text = msg.photoCaption,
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

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CHAT_ACTIVITY_TAGS.forEach { tag ->
                            FilterChip(
                                selected = selectedTag == tag,
                                onClick = { selectedTag = tag },
                                label = { Text(tag, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        Box {
                            OutlinedButton(
                                onClick = { showRefMenu = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (linkedFdtRef.isBlank()) "Link FDT Ref" else "Ref: $linkedFdtRef",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            DropdownMenu(expanded = showRefMenu, onDismissRequest = { showRefMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("No Linked FDT") },
                                    onClick = {
                                        linkedFdtRef = ""
                                        showRefMenu = false
                                    }
                                )
                                availableRefs.forEach { ref ->
                                    DropdownMenuItem(
                                        text = { Text(ref) },
                                        onClick = {
                                            linkedFdtRef = ref
                                            showRefMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (!pendingPhotoUri.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AsyncImage(
                                    model = pendingPhotoUri,
                                    contentDescription = "Pending chat photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                OutlinedTextField(
                                    value = pendingPhotoCaption,
                                    onValueChange = { pendingPhotoCaption = it },
                                    label = { Text("Photo caption") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    pendingPhotoUri = null
                                    pendingPhotoCaption = ""
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove attached photo")
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { showCameraDialog = true },
                            modifier = Modifier.testTag("team_chat_camera_btn")
                        ) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = "Take site photo", tint = PrimaryBlue)
                        }
                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("team_chat_gallery_btn")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Pick photo from gallery", tint = PrimaryBlue)
                        }
                        OutlinedTextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            placeholder = { Text("Share site activity, sample or lab update...") },
                            maxLines = 3,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("team_chat_input")
                        )
                        Button(
                            onClick = {
                                onSendMessage(
                                    selectedTag,
                                    linkedFdtRef.ifBlank { null },
                                    messageText,
                                    pendingPhotoUri,
                                    pendingPhotoCaption.ifBlank { null }
                                )
                                messageText = ""
                                pendingPhotoUri = null
                                pendingPhotoCaption = ""
                            },
                            enabled = messageText.isNotBlank() || !pendingPhotoUri.isNullOrBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("team_chat_send_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send update")
                        }
                    }
                }
            }
        }
    }

    if (showCameraDialog) {
        CameraCaptureDialog(
            initialKind = AttachmentKind.SITE_PHOTO,
            allowKindSelection = false,
            targetRecordLabel = linkedFdtRef.ifBlank { project.projectName },
            onDismiss = { showCameraDialog = false },
            onPhotoCaptured = { dataUri, caption, _ ->
                pendingPhotoUri = dataUri
                pendingPhotoCaption = caption.ifBlank { "Site activity photo" }
                showCameraDialog = false
            },
            onPickFromGallery = {
                showCameraDialog = false
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }

    previewAttachment?.let { (att, ref) ->
        AttachmentPreviewDialog(
            attachment = att,
            recordRef = ref,
            onDismiss = { previewAttachment = null }
        )
    }
}
