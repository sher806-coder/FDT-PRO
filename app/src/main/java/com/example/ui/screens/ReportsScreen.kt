package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableView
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ImportExportManager
import com.example.model.FdtProject
import com.example.model.ReportType
import com.example.ui.components.SectionCard
import com.example.ui.theme.Navy800
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    project: FdtProject?,
    lastExportedFile: Pair<File, String>?,
    isBusy: Boolean,
    onExportReport: (ReportType, String, String, String?, String?) -> Unit,
    onShareLastExport: () -> Unit = {},
    onPrintLastExport: () -> Unit = {},
    onEmailConsultant: () -> Unit = {},
    onCreateDriveBackupZip: (Uri?) -> Unit = {},
    onRestoreDriveBackupZip: (Uri) -> Unit = {},
    onExportWebCompanion: () -> Unit = {},
    onImportWebSyncJson: (Uri) -> Unit = {}
) {
    if (project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Select or create a project to generate QA/QC reports.")
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dateFilter by remember { mutableStateOf("") }
    var packageFilter by remember { mutableStateOf("") }
    var layerFilter by remember { mutableStateOf("") }
    var selectedReportType by remember { mutableStateOf(ReportType.COMPLETE_REGISTER) }

    val saveCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val exported = lastExportedFile?.first
        if (uri != null && exported != null && exported.exists()) {
            scope.launch {
                ImportExportManager.writeFileToSafUri(context, exported, uri)
            }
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

    val webSyncJsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportWebSyncJson(uri)
        }
    }

    val employerLogo = project.resolvedEmployerLogo()
    val consultantLogo = project.resolvedConsultantLogo()
    val contractorLogo = project.resolvedContractorLogo()
    val subContractorLogo = project.resolvedSubContractorLogo()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Export & Parameters Card (Mockup Panel 7)
        item {
            SectionCard(
                title = "Reports & Exports (PDF / Excel / Word)",
                subtitle = "Every export embeds your project company logos, contract header, 33-col FDT register, quality report refs, and sign-off."
            ) {
                OptionPickerField(
                    label = "Report Type",
                    selected = selectedReportType.title,
                    options = ReportType.entries.map { it.title },
                    onSelect = { chosen ->
                        ReportType.entries.firstOrNull { it.title == chosen }?.let {
                            selectedReportType = it
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = dateFilter,
                    onValueChange = { dateFilter = it },
                    label = { Text("Date / Month Scope (YYYY-MM-DD or YYYY-MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OptionPickerField(
                        label = "Package Filter",
                        selected = packageFilter,
                        options = listOf("") + project.packageOptions,
                        onSelect = { packageFilter = it },
                        modifier = Modifier.weight(1f)
                    )
                    OptionPickerField(
                        label = "Layer Filter",
                        selected = layerFilter,
                        options = listOf("") + project.layerOptions,
                        onSelect = { layerFilter = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(10.dp))
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackExportGrid = maxWidth < 480.dp
                    val pdfBtn: @Composable (Modifier) -> Unit = { mod ->
                        Button(
                            onClick = {
                                onExportReport(
                                    selectedReportType,
                                    "PDF",
                                    dateFilter.trim(),
                                    packageFilter.ifBlank { null },
                                    layerFilter.ifBlank { null }
                                )
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                            modifier = mod
                                .height(48.dp)
                                .testTag("quick_export_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", maxLines = 1)
                        }
                    }
                    val xlsxBtn: @Composable (Modifier) -> Unit = { mod ->
                        Button(
                            onClick = {
                                onExportReport(
                                    selectedReportType,
                                    "XLSX",
                                    dateFilter.trim(),
                                    packageFilter.ifBlank { null },
                                    layerFilter.ifBlank { null }
                                )
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                            modifier = mod
                                .height(48.dp)
                                .testTag("quick_export_xlsx_btn")
                        ) {
                            Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("XLSX", maxLines = 1)
                        }
                    }
                    val docxBtn: @Composable (Modifier) -> Unit = { mod ->
                        Button(
                            onClick = {
                                onExportReport(
                                    selectedReportType,
                                    "DOCX",
                                    dateFilter.trim(),
                                    packageFilter.ifBlank { null },
                                    layerFilter.ifBlank { null }
                                )
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                            modifier = mod
                                .height(48.dp)
                                .testTag("quick_export_docx_btn")
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("DOCX", maxLines = 1)
                        }
                    }
                    val csvBtn: @Composable (Modifier) -> Unit = { mod ->
                        OutlinedButton(
                            onClick = {
                                onExportReport(
                                    selectedReportType,
                                    "CSV",
                                    dateFilter.trim(),
                                    packageFilter.ifBlank { null },
                                    layerFilter.ifBlank { null }
                                )
                            },
                            enabled = !isBusy,
                            modifier = mod
                                .height(48.dp)
                                .testTag("quick_export_csv_btn")
                        ) { Text("CSV", maxLines = 1) }
                    }

                    if (stackExportGrid) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pdfBtn(Modifier.weight(1f))
                                xlsxBtn(Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                docxBtn(Modifier.weight(1f))
                                csvBtn(Modifier.weight(1f))
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pdfBtn(Modifier.weight(1f))
                            xlsxBtn(Modifier.weight(1f))
                            docxBtn(Modifier.weight(1f))
                            csvBtn(Modifier.weight(0.85f))
                        }
                    }
                }

                if (lastExportedFile != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Last Export: ${lastExportedFile.first.name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onShareLastExport,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reports_share_last_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share exported report", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share", maxLines = 1)
                        }
                        if (lastExportedFile.second == "application/pdf") {
                            OutlinedButton(
                                onClick = onPrintLastExport,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("reports_print_last_btn")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = "Print PDF report", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print PDF", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = { saveCopyLauncher.launch(lastExportedFile.first.name) },
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .testTag("reports_save_last_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Save copy to device", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Copy", maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = onEmailConsultant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reports_email_consultant_btn")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = "Email report to consultant", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Email Report to Consultant (Gmail)")
                    }
                }
            }
        }

        // Safe Google Drive Backup (.zip) & Web / Desktop Portal Card
        item {
            SectionCard(
                title = "Google Drive Backup & Web / Desktop Companion",
                subtitle = "SHA-256 verified non-destructive ZIP backup (projects, FDTs, quality reports, logos, chat) and standalone Web/Desktop HTML workspace."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            driveBackupSaveLauncher.launch("FDT_Pro_Drive_Backup_$stamp.zip")
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reports_drive_backup_save_btn")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = "Save backup to Google Drive", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save to Drive", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { onCreateDriveBackupZip(null) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reports_drive_backup_share_btn")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = "Share ZIP to Drive", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share ZIP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            driveBackupRestoreLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reports_drive_restore_btn")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = "Restore verified backup", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Verify & Restore", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onExportWebCompanion,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reports_export_web_btn")
                    ) {
                        Icon(Icons.Default.Language, contentDescription = "Export Web and Desktop HTML portal", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Web / Desktop", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { webSyncJsonImportLauncher.launch(arrayOf("application/json", "*/*")) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reports_import_web_sync_btn")
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = "Import Desktop Sync JSON", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import Desktop Sync JSON (Non-Destructive)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Live Register Document Header Preview (Mockup Panel 7)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.testTag("report_header_preview_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Register Header Preview",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PreviewLogoChip("Client", project.employer ?: "Client", employerLogo, Modifier.weight(1f))
                        PreviewLogoChip("Consultant", project.consultant ?: "Consultant", consultantLogo, Modifier.weight(1f))
                        PreviewLogoChip("Main Contr.", project.contractor ?: "Main Contr.", contractorLogo, Modifier.weight(1f))
                        PreviewLogoChip("Sub-Contr.", project.subContractor ?: "Sub-Contr.", subContractorLogo, Modifier.weight(1f))
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Field Density Test (FDT) — ${selectedReportType.title}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${project.projectName} • Contract: ${project.contractNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!project.startDate.isNullOrBlank() || !project.completionDate.isNullOrBlank()) {
                                Text(
                                    text = "Duration: ${project.startDate ?: "-"} to ${project.completionDate ?: "-"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Doc: FDT-REG-001", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "With Project Logos",
                            "19-Col Summary Register",
                            "Lab Status Included",
                            "Approval Sign-Off"
                        ).forEach { badge ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PassGreen, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(badge, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // All Report Templates
        items(ReportType.entries) { reportType ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = reportType.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = reportType.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                onExportReport(
                                    reportType,
                                    "PDF",
                                    dateFilter.trim(),
                                    packageFilter.ifBlank { null },
                                    layerFilter.ifBlank { null }
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("export_pdf_${reportType.name}"),
                            colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("PDF", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                onExportReport(
                                    reportType,
                                    "XLSX",
                                    dateFilter.trim(),
                                    packageFilter.ifBlank { null },
                                    layerFilter.ifBlank { null }
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("export_xlsx_${reportType.name}"),
                            colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite)
                        ) {
                            Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("XLSX", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                onExportReport(
                                    reportType,
                                    "DOCX",
                                    dateFilter.trim(),
                                    packageFilter.ifBlank { null },
                                    layerFilter.ifBlank { null }
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("export_docx_${reportType.name}"),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = PureWhite)
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("DOCX", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                onExportReport(
                                    reportType,
                                    "CSV",
                                    dateFilter.trim(),
                                    packageFilter.ifBlank { null },
                                    layerFilter.ifBlank { null }
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(0.8f)
                                .height(44.dp)
                        ) { Text("CSV", maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewLogoChip(
    role: String,
    entityName: String,
    logoDataUri: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!logoDataUri.isNullOrBlank()) {
                AsyncImage(
                    model = logoDataUri,
                    contentDescription = "$role Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(PureWhite)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Business,
                    contentDescription = "$role Logo Placeholder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = entityName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
