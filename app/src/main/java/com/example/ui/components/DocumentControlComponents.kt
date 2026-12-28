package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.model.ConsultantApprovalStatus
import com.example.model.DocumentControlStatus
import com.example.model.FdtRecord
import com.example.model.OriginalHardCopyStatus
import com.example.model.OriginalPhysicalVisibilityStatus
import com.example.model.OriginalVerificationStatus
import com.example.model.OverallDocumentStatus
import com.example.model.ProjectRole
import com.example.model.SitePhotoAttachment
import com.example.model.SoftCopyVisibilityStatus
import com.example.ui.theme.DeepTestContainer
import com.example.ui.theme.DeepTestIndigo
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.ManualAmber
import com.example.ui.theme.ManualAmberContainer
import com.example.ui.theme.Navy800
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DocumentControlStatusBadge(status: DocumentControlStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        DocumentControlStatus.VERIFIED_ARCHIVED -> PassGreenContainer to PassGreen
        DocumentControlStatus.ORIGINAL_RECEIVED_SCANNED_RECORDED -> PrimaryBlueContainer to PrimaryBlue
        DocumentControlStatus.SOFT_COPY_RECEIVED_ORIGINAL_PENDING -> ManualAmberContainer to ManualAmber
        DocumentControlStatus.MISSING_SOFT_COPY -> FailRedContainer to FailRed
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = status.label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SoftCopyStatusBadge(status: SoftCopyVisibilityStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        SoftCopyVisibilityStatus.RECEIVED -> PassGreenContainer to PassGreen
        SoftCopyVisibilityStatus.PENDING -> FailRedContainer to FailRed
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = "Soft: ${status.label}",
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun OriginalPhysicalStatusBadge(status: OriginalPhysicalVisibilityStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        OriginalPhysicalVisibilityStatus.ORIGINAL_RECEIVED -> PassGreenContainer to PassGreen
        OriginalPhysicalVisibilityStatus.ORIGINAL_PENDING -> ManualAmberContainer to ManualAmber
        OriginalPhysicalVisibilityStatus.NOT_RECEIVED -> FailRedContainer to FailRed
        OriginalPhysicalVisibilityStatus.RECEIVED_VERIFICATION_PENDING -> PrimaryBlueContainer to PrimaryBlue
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = "Orig: ${status.label}",
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun OverallDocStatusBadge(
    status: OverallDocumentStatus,
    showFullDescription: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        OverallDocumentStatus.COMPLETE -> PassGreenContainer to PassGreen
        OverallDocumentStatus.INCOMPLETE -> FailRedContainer to FailRed
        OverallDocumentStatus.VERIFICATION_PENDING -> PrimaryBlueContainer to PrimaryBlue
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = if (showFullDescription) status.fullDescription else status.shortLabel,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PendingDaysBadge(pendingDays: Int, modifier: Modifier = Modifier) {
    val (bg, fg) = when {
        pendingDays <= 0 -> PassGreenContainer to PassGreen
        pendingDays >= 7 -> FailRedContainer to FailRed
        else -> ManualAmberContainer to ManualAmber
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = if (pendingDays <= 0) "0d pending" else "${pendingDays}d pending",
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ConsultantApprovalBadge(status: ConsultantApprovalStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        ConsultantApprovalStatus.APPROVED -> PassGreenContainer to PassGreen
        ConsultantApprovalStatus.REJECTED -> FailRedContainer to FailRed
        ConsultantApprovalStatus.REVISE_RESUBMIT -> ManualAmberContainer to ManualAmber
        ConsultantApprovalStatus.PENDING -> DeepTestContainer to DeepTestIndigo
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = "Consultant: ${status.label}",
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentControlSectionCard(
    record: FdtRecord,
    role: ProjectRole,
    currentUserName: String,
    isBusy: Boolean = false,
    onUploadSoftCopy: (dataUri: String, fileName: String, mimeType: String, receivedDate: String?, labReportNumber: String?, laboratoryName: String?, remarks: String?) -> Unit,
    onReceiveOriginalReport: (scanDataUri: String, scanFileName: String, scanMimeType: String, receivedByName: String, labReportNumber: String?, laboratoryName: String?, remarks: String?) -> Unit,
    onVerifyOriginalReport: (OriginalVerificationStatus, String?) -> Unit,
    onPreviewAttachment: (SitePhotoAttachment) -> Unit,
    onDownloadAttachment: (SitePhotoAttachment) -> Unit
) {
    val docStatus = record.resolvedDocControlStatus()
    val softCopyAtt = record.softCopyAttachments().lastOrNull()
    val origScanAtt = record.originalScanAttachments().lastOrNull()
    val origStatus = record.originalHardCopyStatusEnum
    val verifStatus = record.originalVerificationStatusEnum

    var showSoftCopyDialog by remember { mutableStateOf(false) }
    var showReceiveOriginalDialog by remember { mutableStateOf(false) }
    var showVerifyDialog by remember { mutableStateOf<OriginalVerificationStatus?>(null) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.FactCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Document Control (Soft & Original)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            DocumentControlStatusBadge(status = docStatus)

            DocInfoLine("Laboratory Name", record.laboratoryName?.takeIf { it.isNotBlank() } ?: "-")
            DocInfoLine("Laboratory Report Number", record.labReportNumber?.takeIf { it.isNotBlank() } ?: "-")
            DocInfoLine("Test Method", record.testMethod?.takeIf { it.isNotBlank() } ?: "-")

            HorizontalDivider()

            // Soft Copy Section
            Text(
                text = "Soft Copy Tracking",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            DocInfoLine("Soft Copy Received", if (record.hasSoftCopyAttachmentOrFlag()) "YES" else "NO")
            DocInfoLine("Soft Copy Received Date", record.softCopyReceivedDate?.takeIf { it.isNotBlank() } ?: "-")
            DocInfoLine(
                "Soft Copy File",
                record.softCopyFileName?.takeIf { it.isNotBlank() }
                    ?: softCopyAtt?.fileName?.takeIf { it.isNotBlank() }
                    ?: softCopyAtt?.caption
                    ?: "Not uploaded"
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (role.canUploadSoftCopy) {
                    Button(
                        onClick = { showSoftCopyDialog = true },
                        enabled = !isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("doc_upload_soft_copy_btn")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (record.hasSoftCopyAttachmentOrFlag()) "Update Soft Copy" else "Upload Soft Copy (PDF)")
                    }
                }
                if (softCopyAtt != null) {
                    OutlinedButton(
                        onClick = { onPreviewAttachment(softCopyAtt) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("doc_preview_soft_copy_btn")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Preview Soft")
                    }
                    OutlinedButton(
                        onClick = { onDownloadAttachment(softCopyAtt) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("doc_download_soft_copy_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download Soft")
                    }
                }
            }

            HorizontalDivider()

            // Original Hard Copy Section
            Text(
                text = "Original Hard Copy Tracking",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            DocInfoLine("Original Hard Copy Received", origStatus.label)
            DocInfoLine("Original Received Date", record.originalReceivedDate?.takeIf { it.isNotBlank() } ?: "-")
            if (!record.originalReceivedTimestamp.isNullOrBlank()) {
                DocInfoLine("Recorded Timestamp", record.originalReceivedTimestamp)
            }
            DocInfoLine("Received By", record.originalReceivedBy?.takeIf { it.isNotBlank() } ?: "-")
            DocInfoLine(
                "Original Report Scan",
                record.originalScanFileName?.takeIf { it.isNotBlank() }
                    ?: origScanAtt?.fileName?.takeIf { it.isNotBlank() }
                    ?: origScanAtt?.caption
                    ?: "Not scanned"
            )
            DocInfoLine("Original Verification Status", verifStatus.label)
            if (!record.originalVerifiedBy.isNullOrBlank()) {
                DocInfoLine("Verified By", "${record.originalVerifiedBy} (${record.originalVerifiedDate ?: "-"})")
            }
            DocInfoLine(
                "Document Controller Remarks",
                record.docControllerRemarks?.takeIf { it.isNotBlank() } ?: "-"
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (role.canReceiveOriginalReport) {
                    Button(
                        onClick = { showReceiveOriginalDialog = true },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("receive_original_report_btn")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("RECEIVE ORIGINAL REPORT")
                    }
                }
                if (origScanAtt != null) {
                    OutlinedButton(
                        onClick = { onPreviewAttachment(origScanAtt) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("doc_preview_original_scan_btn")
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Preview Original")
                    }
                    OutlinedButton(
                        onClick = { onDownloadAttachment(origScanAtt) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("doc_download_original_scan_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download Original")
                    }
                }
            }

            if (role.canVerifyOriginalReport && origStatus == OriginalHardCopyStatus.YES && record.hasOriginalScan()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showVerifyDialog = OriginalVerificationStatus.VERIFIED },
                        enabled = !isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("doc_verify_original_btn")
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = PassGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Verify & Archive Original")
                    }
                    OutlinedButton(
                        onClick = { showVerifyDialog = OriginalVerificationStatus.REJECTED },
                        enabled = !isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("doc_reject_original_btn")
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = FailRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reject / Re-Scan")
                    }
                }
            }

            if (!role.canDeleteProtectedDocs) {
                Text(
                    text = "Uploaded lab reports and original scans are protected against unauthorized deletion.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showSoftCopyDialog) {
        UploadSoftCopyDialog(
            record = record,
            onDismiss = { showSoftCopyDialog = false },
            onConfirmUpload = { uri, name, mime, recDate, labNo, labName, rem ->
                showSoftCopyDialog = false
                onUploadSoftCopy(uri, name, mime, recDate, labNo, labName, rem)
            }
        )
    }

    if (showReceiveOriginalDialog) {
        ReceiveOriginalReportDialog(
            record = record,
            defaultReceiverName = currentUserName,
            onDismiss = { showReceiveOriginalDialog = false },
            onConfirmedReceive = { scanUri, scanName, scanMime, recvBy, labNo, labName, rem ->
                showReceiveOriginalDialog = false
                onReceiveOriginalReport(scanUri, scanName, scanMime, recvBy, labNo, labName, rem)
            }
        )
    }

    val pendingVerif = showVerifyDialog
    if (pendingVerif != null) {
        var verifRemarks by remember(pendingVerif) { mutableStateOf(record.docControllerRemarks.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showVerifyDialog = null },
            title = {
                Text(
                    if (pendingVerif == OriginalVerificationStatus.VERIFIED) "Verify Original Report"
                    else "Reject Original Scan"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (pendingVerif == OriginalVerificationStatus.VERIFIED)
                            "Mark original hard copy for ${record.senderRefNumber} as Verified & Archived?"
                        else
                            "Request re-scan of the physical original report for ${record.senderRefNumber}?"
                    )
                    OutlinedTextField(
                        value = verifRemarks,
                        onValueChange = { verifRemarks = it },
                        label = { Text("Document Controller Remarks") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showVerifyDialog = null
                        onVerifyOriginalReport(pendingVerif, verifRemarks.trim().ifBlank { null })
                    },
                    modifier = Modifier.testTag("confirm_verify_original_btn")
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showVerifyDialog = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConsultantApprovalCard(
    record: FdtRecord,
    role: ProjectRole,
    isBusy: Boolean = false,
    onUpdateApproval: (ConsultantApprovalStatus, String?) -> Unit
) {
    val approvalStatus = record.consultantApprovalStatusEnum
    var pendingStatus by remember { mutableStateOf<ConsultantApprovalStatus?>(null) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Consultant Approval",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                ConsultantApprovalBadge(status = approvalStatus)
            }
            DocInfoLine("Approval Status", approvalStatus.label)
            DocInfoLine("Reviewed / Approved By", record.consultantApprovedBy?.takeIf { it.isNotBlank() } ?: "-")
            DocInfoLine("Review Date", record.consultantApprovedDate?.takeIf { it.isNotBlank() } ?: "-")
            DocInfoLine("Consultant Remarks", record.consultantApprovalRemarks?.takeIf { it.isNotBlank() } ?: "-")

            if (role.canApproveConsultant) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { pendingStatus = ConsultantApprovalStatus.APPROVED },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("consultant_approve_btn")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Approve")
                    }
                    OutlinedButton(
                        onClick = { pendingStatus = ConsultantApprovalStatus.REVISE_RESUBMIT },
                        enabled = !isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("consultant_revise_btn")
                    ) {
                        Text("Revise & Resubmit")
                    }
                    OutlinedButton(
                        onClick = { pendingStatus = ConsultantApprovalStatus.REJECTED },
                        enabled = !isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("consultant_reject_btn")
                    ) {
                        Text("Reject")
                    }
                }
            }
        }
    }

    val chosen = pendingStatus
    if (chosen != null) {
        var remarks by remember(chosen) { mutableStateOf(record.consultantApprovalRemarks.orEmpty()) }
        AlertDialog(
            onDismissRequest = { pendingStatus = null },
            title = { Text("Consultant ${chosen.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Update Consultant Approval for ${record.senderRefNumber} to ${chosen.label}?")
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Consultant Remarks") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingStatus = null
                        onUpdateApproval(chosen, remarks.trim().ifBlank { null })
                    },
                    modifier = Modifier.testTag("consultant_confirm_dialog_btn")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStatus = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun UploadSoftCopyDialog(
    record: FdtRecord,
    onDismiss: () -> Unit,
    onConfirmUpload: (
        dataUri: String,
        fileName: String,
        mimeType: String,
        receivedDate: String?,
        labReportNumber: String?,
        laboratoryName: String?,
        remarks: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var labReportNumber by remember { mutableStateOf(record.labReportNumber.orEmpty()) }
    var laboratoryName by remember { mutableStateOf(record.laboratoryName.orEmpty()) }
    var receivedDate by remember { mutableStateOf(record.softCopyReceivedDate?.takeIf { it.isNotBlank() } ?: today) }
    var remarks by remember { mutableStateOf(record.docControllerRemarks.orEmpty()) }
    var encodedUri by remember { mutableStateOf<String?>(null) }
    var pickedFileName by remember { mutableStateOf("") }
    var pickedMimeType by remember { mutableStateOf("application/pdf") }
    var showCamera by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val encoded = SitePhotoUtils.encodePickedFileForAttachment(
                context = context,
                uri = uri,
                kind = AttachmentKind.LAB_REPORT,
                enhanceContrast = false
            )
            if (encoded != null) {
                encodedUri = encoded.dataUri
                pickedFileName = encoded.fileName
                pickedMimeType = encoded.mimeType
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upload Soft Copy (PDF)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = ManualAmberContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Uploading a soft copy automatically sets status to SOFT COPY RECEIVED – ORIGINAL PENDING and never confirms physical original receipt.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ManualAmber,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                OutlinedTextField(
                    value = labReportNumber,
                    onValueChange = { labReportNumber = it },
                    label = { Text("Laboratory Report Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = laboratoryName,
                    onValueChange = { laboratoryName = it },
                    label = { Text("Laboratory Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = receivedDate,
                    onValueChange = { receivedDate = it },
                    label = { Text("Soft Copy Received Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Document Controller Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { picker.launch(arrayOf("application/pdf", "image/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("soft_copy_pick_file_btn")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pick PDF / File")
                    }
                    OutlinedButton(
                        onClick = { showCamera = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Camera")
                    }
                }
                if (pickedFileName.isNotBlank()) {
                    Text(
                        text = "Selected: $pickedFileName",
                        style = MaterialTheme.typography.labelMedium,
                        color = PassGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val data = encodedUri ?: return@Button
                    onConfirmUpload(
                        data,
                        pickedFileName.ifBlank { "soft_copy_${record.senderRefNumber}.pdf" },
                        pickedMimeType,
                        receivedDate.trim().ifBlank { today },
                        labReportNumber.trim().ifBlank { null },
                        laboratoryName.trim().ifBlank { null },
                        remarks.trim().ifBlank { null }
                    )
                },
                enabled = !encodedUri.isNullOrBlank(),
                modifier = Modifier.testTag("soft_copy_confirm_upload_btn")
            ) {
                Text("Upload Soft Copy")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showCamera) {
        CameraCaptureDialog(
            initialKind = AttachmentKind.LAB_REPORT,
            allowKindSelection = false,
            targetRecordLabel = record.senderRefNumber,
            onDismiss = { showCamera = false },
            onPhotoCaptured = { uri, caption, _ ->
                showCamera = false
                encodedUri = uri
                pickedFileName = "${caption.ifBlank { "soft_copy" }}.jpg"
                pickedMimeType = "image/jpeg"
            },
            onPickFromGallery = {
                showCamera = false
                picker.launch(arrayOf("application/pdf", "image/*"))
            }
        )
    }
}

@Composable
fun ReceiveOriginalReportDialog(
    record: FdtRecord,
    defaultReceiverName: String,
    onDismiss: () -> Unit,
    onConfirmedReceive: (
        scanDataUri: String,
        scanFileName: String,
        scanMimeType: String,
        receivedByName: String,
        labReportNumber: String?,
        laboratoryName: String?,
        remarks: String?
    ) -> Unit
) {
    val context = LocalContext.current
    var receiverName by remember { mutableStateOf(defaultReceiverName) }
    var labReportNumber by remember { mutableStateOf(record.labReportNumber.orEmpty()) }
    var laboratoryName by remember { mutableStateOf(record.laboratoryName.orEmpty()) }
    var remarks by remember { mutableStateOf(record.docControllerRemarks.orEmpty()) }
    var scanUri by remember { mutableStateOf<String?>(null) }
    var scanFileName by remember { mutableStateOf("") }
    var scanMimeType by remember { mutableStateOf("image/jpeg") }
    var showCamera by remember { mutableStateOf(false) }
    var showPhysicalConfirmStep by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val encoded = SitePhotoUtils.encodePickedFileForAttachment(
                context = context,
                uri = uri,
                kind = AttachmentKind.ORIGINAL_LAB_SCAN,
                enhanceContrast = true
            )
            if (encoded != null) {
                scanUri = encoded.dataUri
                scanFileName = encoded.fileName
                scanMimeType = encoded.mimeType
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Receive Original Physical Report") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Step 1: Attach a scan or photograph of the signed physical laboratory report for ${record.senderRefNumber}.",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showCamera = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("orig_scan_camera_btn")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Scan Photo")
                    }
                    OutlinedButton(
                        onClick = { picker.launch(arrayOf("application/pdf", "image/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("orig_scan_pick_file_btn")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF / Image")
                    }
                }
                if (scanFileName.isNotBlank()) {
                    Text(
                        text = "Original Scan Ready: $scanFileName",
                        style = MaterialTheme.typography.labelMedium,
                        color = PassGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedTextField(
                    value = receiverName,
                    onValueChange = { receiverName = it },
                    label = { Text("Received By (Employee Name)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = labReportNumber,
                    onValueChange = { labReportNumber = it },
                    label = { Text("Laboratory Report Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = laboratoryName,
                    onValueChange = { laboratoryName = it },
                    label = { Text("Laboratory Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Document Controller Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { showPhysicalConfirmStep = true },
                enabled = !scanUri.isNullOrBlank() && receiverName.trim().isNotBlank(),
                modifier = Modifier.testTag("orig_proceed_confirm_btn")
            ) {
                Text("Next: Confirm Physical Receipt")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showPhysicalConfirmStep) {
        val nowDisplay = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()) }
        AlertDialog(
            onDismissRequest = { showPhysicalConfirmStep = false },
            title = { Text("Physical Receipt Confirmation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "CONFIRM: Have you physically received the original FDT laboratory report?",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Employee: ${receiverName.trim()}\nDate & Time: $nowDisplay\nScan File: $scanFileName\nNew Status: ORIGINAL RECEIVED – SCANNED & RECORDED",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalScan = scanUri ?: return@Button
                        showPhysicalConfirmStep = false
                        onConfirmedReceive(
                            finalScan,
                            scanFileName.ifBlank { "original_scan_${record.senderRefNumber}.jpg" },
                            scanMimeType,
                            receiverName.trim(),
                            labReportNumber.trim().ifBlank { null },
                            laboratoryName.trim().ifBlank { null },
                            remarks.trim().ifBlank { null }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                    modifier = Modifier.testTag("orig_physical_confirm_yes_btn")
                ) {
                    Text("YES")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPhysicalConfirmStep = false },
                    modifier = Modifier.testTag("orig_physical_confirm_cancel_btn")
                ) {
                    Text("CANCEL")
                }
            }
        )
    }

    if (showCamera) {
        CameraCaptureDialog(
            initialKind = AttachmentKind.ORIGINAL_LAB_SCAN,
            allowKindSelection = false,
            targetRecordLabel = record.senderRefNumber,
            onDismiss = { showCamera = false },
            onPhotoCaptured = { uri, caption, _ ->
                showCamera = false
                scanUri = uri
                scanFileName = "${caption.ifBlank { "original_signed_report" }}.jpg"
                scanMimeType = "image/jpeg"
            },
            onPickFromGallery = {
                showCamera = false
                picker.launch(arrayOf("application/pdf", "image/*"))
            }
        )
    }
}

@Composable
private fun DocInfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.46f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.54f)
        )
    }
}
