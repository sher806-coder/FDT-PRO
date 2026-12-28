package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ColumnMapping
import com.example.model.FdtProject
import com.example.model.ImportBatch
import com.example.model.WirEntry
import com.example.model.WirStatus
import com.example.ui.ImportWizardState
import com.example.ui.components.ResultBadge
import com.example.ui.components.SectionCard
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PendingOrange
import com.example.ui.theme.PendingOrangeContainer

@Composable
fun ImportModuleScreen(
    project: FdtProject?,
    importState: ImportWizardState,
    importBatches: List<ImportBatch>,
    wirEntries: List<WirEntry>,
    userId: String,
    onStartTabularImport: (Uri) -> Unit,
    onStartPdfOrImageImport: (Uri, String) -> Unit,
    onUpdateMapping: (ColumnMapping) -> Unit,
    onTogglePreviewItem: (String) -> Unit,
    onEditPreviewRefAndDate: (String, String, String) -> Unit,
    onConfirmImport: () -> Unit,
    onScanWir: (Uri, String) -> Unit,
    onCreateFdtFromWir: (WirEntry) -> Unit
) {
    if (project == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Select or create a project before importing registers.")
        }
        return
    }

    val context = LocalContext.current
    val role = project.roleFor(userId)
    var tabIndex by remember { mutableIntStateOf(0) }

    val tabularPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onStartTabularImport(uri)
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            onStartPdfOrImageImport(uri, mime)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            onStartPdfOrImageImport(uri, mime)
        }
    }

    val wirDocPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            onScanWir(uri, mime)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("FDT Import") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("WIR Scanner (${wirEntries.size})") })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("Batches (${importBatches.size})") })
        }

        when (tabIndex) {
            0 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            color = PassGreen.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, PassGreen.copy(alpha = 0.32f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_mid_project_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Mid-Project FDT Register Extraction (Additive & Safe)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PassGreen
                                )
                                Text(
                                    text = "Joining mid-project? Upload your existing Excel/CSV/PDF FDT register. The extractor maps Testing Standard (ASTM/BSEN), Material Serials, Soil/Layer Type, Wet & Dry Density, Moisture %, Lab Quality Report Refs, and Document Receiving Statuses.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Non-destructive guarantee: Duplicate FDT references are flagged cleanly; existing records and projects are never deleted or overwritten.",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PassGreen
                                )
                            }
                        }
                    }

                    item {
                        SectionCard(
                            title = "Upload Historical FDT Register",
                            subtitle = "Supports XLSX, CSV, PDF registers, or FDT sheet photos. Blank template rows are safely skipped."
                        ) {
                            if (!role.canManageQuality) {
                                Text(
                                    "Only Administrators and QA/QC Engineers can import historical registers.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PendingOrange
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                tabularPicker.launch(
                                                    arrayOf(
                                                        "text/csv",
                                                        "text/comma-separated-values",
                                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                                    )
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("import_csv_xlsx_btn")
                                        ) {
                                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("CSV / XLSX")
                                        }
                                        OutlinedButton(
                                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("import_pdf_btn")
                                        ) {
                                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Scan PDF")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("import_photo_btn")
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Extract from FDT Sheet Photo")
                                    }
                                }
                            }
                        }
                    }

                    if (importState.isLoading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator()
                                    Spacer(Modifier.height(8.dp))
                                    Text("Parsing & validating ${importState.sourceFileName}...")
                                }
                            }
                        }
                    }

                    if (!importState.error.isNullOrBlank()) {
                        item {
                            Surface(
                                color = FailRedContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = importState.error,
                                    color = FailRed,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    if (importState.sheetData != null) {
                        item {
                            ColumnMappingCard(
                                headers = importState.sheetData.headers,
                                mapping = importState.mapping,
                                onUpdateMapping = onUpdateMapping
                            )
                        }
                    }

                    if (importState.previewItems.isNotEmpty()) {
                        item {
                            val selectedCount = importState.previewItems.count { it.includeInImport && !it.isDuplicateRef }
                            val dupCount = importState.previewItems.count { it.isDuplicateRef }
                            SectionCard(
                                title = "Preview & Validation (${importState.previewItems.size} refs)",
                                subtitle = "Skipped blank rows: ${importState.skippedBlankRows} • Duplicates: $dupCount",
                                action = {
                                    Button(
                                        onClick = onConfirmImport,
                                        enabled = selectedCount > 0 && !importState.isLoading,
                                        modifier = Modifier.testTag("confirm_import_btn")
                                    ) {
                                        Text("Import ($selectedCount)")
                                    }
                                }
                            ) {
                                if (importState.aiNotes.isNotBlank()) {
                                    Text(
                                        text = importState.aiNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        items(importState.previewItems, key = { it.previewId }) { item ->
                            var editInline by remember { mutableStateOf(false) }
                            var editRef by remember(item.previewId, item.record.senderRefNumber) {
                                mutableStateOf(item.record.senderRefNumber)
                            }
                            var editDate by remember(item.previewId, item.record.testingDate) {
                                mutableStateOf(item.record.testingDate)
                            }

                            Card(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        item.isDuplicateRef -> FailRed.copy(alpha = 0.5f)
                                        item.missingFields.isNotEmpty() -> PendingOrange.copy(alpha = 0.5f)
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = item.includeInImport && !item.isDuplicateRef,
                                            enabled = !item.isDuplicateRef,
                                            onCheckedChange = { onTogglePreviewItem(item.previewId) }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.record.senderRefNumber} • ${item.record.testingDate}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "WIR: ${item.record.wirNumber ?: "-"} | Layer: ${item.record.layerReference ?: "-"} | Spots: ${item.record.spots.size}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        ResultBadge(item.record.overallResultEnum)
                                    }

                                    if (item.isDuplicateRef) {
                                        Text(
                                            "Duplicate FDT Reference already in project — skipped unless renamed.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FailRed
                                        )
                                    } else if (item.missingFields.isNotEmpty()) {
                                        Text(
                                            "Flagged missing: ${item.missingFields.joinToString()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PendingOrange
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = { editInline = !editInline }) {
                                            Text(if (editInline) "Close Edit" else "Fix Ref / Date")
                                        }
                                    }

                                    if (editInline) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = editRef,
                                                onValueChange = { editRef = it },
                                                label = { Text("Sender's Ref") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = editDate,
                                                onValueChange = { editDate = it },
                                                label = { Text("Date") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Button(
                                            onClick = {
                                                onEditPreviewRefAndDate(item.previewId, editRef, editDate)
                                                editInline = false
                                            },
                                            modifier = Modifier.align(Alignment.End)
                                        ) { Text("Apply Fix") }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionCard(
                            title = "WIR Register Scanner",
                            subtitle = "Detects FDT-required WIRs across Existing, Excavated, Imported Fill, Structural Fill, Backfilling, Subbase, Road Base & Wet Mix Road Base."
                        ) {
                            Button(
                                onClick = {
                                    wirDocPicker.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "text/csv",
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "image/*"
                                        )
                                    )
                                },
                                enabled = role.canEditFdt && !importState.isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("scan_wir_register_btn")
                            ) {
                                Icon(Icons.Default.DocumentScanner, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Upload WIR Register (PDF / XLSX / CSV / Image)")
                            }
                            if (importState.isLoading) {
                                Spacer(Modifier.height(10.dp))
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }
                    }

                    items(wirEntries, key = { it.id }) { wir ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = wir.wirNumber,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${wir.materialCategory} • ${wir.packageName ?: "-"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!wir.location.isNullOrBlank()) {
                                            Text("Location: ${wir.location}", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    Surface(
                                        color = when (wir.statusEnum) {
                                            WirStatus.FDT_LOGGED -> PassGreen.copy(alpha = 0.14f)
                                            WirStatus.PENDING_FDT -> PendingOrangeContainer
                                            WirStatus.NOT_REQUIRED -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (wir.fdtRequired) Icons.Default.Warning else Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = if (wir.statusEnum == WirStatus.FDT_LOGGED) PassGreen else PendingOrange,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = wir.statusEnum.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                if (wir.fdtRequired && wir.statusEnum == WirStatus.PENDING_FDT && role.canEditFdt) {
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { onCreateFdtFromWir(wir) },
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Log FDT for WIR")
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (importBatches.isEmpty()) {
                        item {
                            Text(
                                "No import batches recorded yet.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(importBatches, key = { it.id }) { batch ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "${batch.fileName} (${batch.fileType})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Imported: ${batch.importedCount} • Skipped blank: ${batch.skippedBlankCount} • Duplicates: ${batch.duplicateCount} • Flagged: ${batch.flaggedCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "By: ${batch.importedByName ?: batch.importedBy}",
                                        style = MaterialTheme.typography.labelSmall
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

@Composable
private fun ColumnMappingCard(
    headers: List<String>,
    mapping: ColumnMapping,
    onUpdateMapping: (ColumnMapping) -> Unit
) {
    SectionCard(
        title = "Column Mapping",
        subtitle = "Auto-mapped from spreadsheet headers. Tap any field to adjust."
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColDropdown("Testing Date", mapping.dateCol, headers, { c -> onUpdateMapping(mapping.copy(dateCol = c)) }, Modifier.weight(1f))
                ColDropdown("Sender's Ref", mapping.senderRefCol, headers, { c -> onUpdateMapping(mapping.copy(senderRefCol = c)) }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColDropdown("WIR NO", mapping.wirCol, headers, { c -> onUpdateMapping(mapping.copy(wirCol = c)) }, Modifier.weight(1f))
                ColDropdown("Layer Ref", mapping.layerRefCol, headers, { c -> onUpdateMapping(mapping.copy(layerRefCol = c)) }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColDropdown("Spot Ch:", mapping.spotChainageCol, headers, { c -> onUpdateMapping(mapping.copy(spotChainageCol = c)) }, Modifier.weight(1f))
                ColDropdown("Compaction (%)", mapping.compactionCol, headers, { c -> onUpdateMapping(mapping.copy(compactionCol = c)) }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColDropdown("FAIL / PASS", mapping.resultCol, headers, { c -> onUpdateMapping(mapping.copy(resultCol = c)) }, Modifier.weight(1f))
                ColDropdown("Remarks", mapping.remarksCol, headers, { c -> onUpdateMapping(mapping.copy(remarksCol = c)) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ColDropdown(
    label: String,
    selectedIndex: Int,
    headers: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = if (selectedIndex in headers.indices) headers[selectedIndex] else "Unmapped"
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("$label: $selectedName", maxLines = 1, style = MaterialTheme.typography.labelMedium)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Unmapped") }, onClick = { onSelect(-1); expanded = false })
            headers.forEachIndexed { idx, h ->
                DropdownMenuItem(text = { Text(h) }, onClick = { onSelect(idx); expanded = false })
            }
        }
    }
}
