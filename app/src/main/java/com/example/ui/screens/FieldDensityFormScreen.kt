package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.FdtCalculations
import com.example.model.DensityTestMethod
import com.example.model.FdtProject
import com.example.model.FdtRecord
import com.example.model.FdtResult
import com.example.model.FdtTestingStandard
import com.example.model.FieldDensityTest
import com.example.model.MaterialTestingRequest
import com.example.model.MaterialTestingRequestStatus
import com.example.ui.components.ResultBadge
import com.example.ui.components.SectionCard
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
import com.example.ui.theme.PendingOrange
import com.example.ui.theme.PendingOrangeContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FieldDensityFormScreen(
    project: FdtProject?,
    isBusy: Boolean,
    existingRecords: List<FdtRecord> = emptyList(),
    materialRequests: List<MaterialTestingRequest> = emptyList(),
    onRaiseQualityReportRequest: (materialName: String, fdtRef: String, standard: FdtTestingStandard) -> Unit = { _, _, _ -> },
    onSaveFieldDensityTest: (FieldDensityTest) -> Unit,
    onCancel: () -> Unit
) {
    val defaultRef = remember(project?.id, project?.nextRefSequence) {
        if (project != null) {
            FdtCalculations.formatReferenceNumber(project.refPrefix, project.nextRefSequence)
        } else {
            "FDT-1"
        }
    }
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var station by remember { mutableStateOf("") }
    var offset by remember { mutableStateOf("") }
    var depth by remember { mutableStateOf("") }
    var projectReference by remember(defaultRef) { mutableStateOf(defaultRef) }
    var soilType by remember { mutableStateOf("") }
    var testingDate by remember { mutableStateOf(today) }
    var selectedStandard by remember { mutableStateOf(FdtTestingStandard.ASTM) }
    var selectedMethod by remember { mutableStateOf(DensityTestMethod.SAND_CONE) }

    // Sand Cone parameters (auto-calculates Wet Density)
    var showSandConeSection by remember { mutableStateOf(true) }
    var wetSoilPlusTrayStr by remember { mutableStateOf("") }
    var trayWeightStr by remember { mutableStateOf("") }
    var sandBeforeStr by remember { mutableStateOf("") }
    var sandAfterStr by remember { mutableStateOf("") }
    var coneSandStr by remember { mutableStateOf("425") }
    var sandBulkDensityStr by remember { mutableStateOf("1.42") }

    // Moisture Content Tin parameters (auto-calculates Moisture %)
    var showMoistureTinSection by remember { mutableStateOf(true) }
    var tinIdStr by remember { mutableStateOf("") }
    var wetPlusTinStr by remember { mutableStateOf("") }
    var dryPlusTinStr by remember { mutableStateOf("") }
    var emptyTinStr by remember { mutableStateOf("") }

    var moistureStr by remember { mutableStateOf("") }
    var dryDensityStr by remember { mutableStateOf("") }
    var wetDensityStr by remember { mutableStateOf("") }
    var mddStr by remember { mutableStateOf("") }
    var omcStr by remember { mutableStateOf("") }
    var qualityReportRef by remember { mutableStateOf("") }
    var showQualityRefMenu by remember { mutableStateOf(false) }
    var remarks by remember { mutableStateOf("") }
    var showErrors by remember { mutableStateOf(false) }

    val materialSerial = remember(project?.id, project?.materialSerialCounters, existingRecords, soilType) {
        FdtCalculations.computeNextMaterialSerial(project, existingRecords, soilType.ifBlank { "Embankment" })
    }

    // Live Sand Cone auto-calculation
    val wetSoilPlusTray = wetSoilPlusTrayStr.trim().toDoubleOrNull()
    val trayWt = trayWeightStr.trim().toDoubleOrNull() ?: 0.0
    val wetSoilMass = if (wetSoilPlusTray != null) (wetSoilPlusTray - trayWt).takeIf { it > 0.0 } else null
    val sandBefore = sandBeforeStr.trim().toDoubleOrNull()
    val sandAfter = sandAfterStr.trim().toDoubleOrNull()
    val coneSand = coneSandStr.trim().toDoubleOrNull() ?: 0.0
    val sandBulkDensity = sandBulkDensityStr.trim().toDoubleOrNull()
    val sandInHole = if (sandBefore != null && sandAfter != null) {
        (sandBefore - sandAfter - coneSand).takeIf { it > 0.0 }
    } else null
    val holeVolumeCc = if (sandInHole != null && sandBulkDensity != null && sandBulkDensity > 0.0) {
        ((sandInHole / sandBulkDensity) * 10.0).roundToInt() / 10.0
    } else null
    val autoSandConeWetDensity = if (wetSoilMass != null && holeVolumeCc != null && holeVolumeCc > 0.0) {
        ((wetSoilMass / holeVolumeCc) * 1000.0).roundToInt() / 1000.0
    } else null

    LaunchedEffect(autoSandConeWetDensity) {
        if (autoSandConeWetDensity != null && selectedMethod == DensityTestMethod.SAND_CONE) {
            wetDensityStr = String.format(Locale.US, "%.3f", autoSandConeWetDensity)
        }
    }

    // Live Moisture Content Tin auto-calculation
    val tinResult = remember(wetPlusTinStr, dryPlusTinStr, emptyTinStr) {
        FdtCalculations.calculateMoistureTinResult(
            wetSoilPlusTinGrams = wetPlusTinStr.trim().toDoubleOrNull(),
            drySoilPlusTinGrams = dryPlusTinStr.trim().toDoubleOrNull(),
            emptyTinGrams = emptyTinStr.trim().toDoubleOrNull()
        )
    }

    LaunchedEffect(tinResult.moistureContentPct) {
        tinResult.moistureContentPct?.let { m ->
            moistureStr = String.format(Locale.US, "%.1f", m)
        }
    }

    val parsedMoisture = moistureStr.trim().toDoubleOrNull()
    val parsedWet = wetDensityStr.trim().toDoubleOrNull()
    val parsedDryInput = dryDensityStr.trim().toDoubleOrNull()
    val effectiveDryDensity = parsedDryInput ?: FdtCalculations.calculateDryDensity(parsedWet, parsedMoisture)
    val parsedMdd = mddStr.trim().toDoubleOrNull()
    val parsedOmc = omcStr.trim().toDoubleOrNull()

    val threshold = FdtCalculations.resolveAcceptanceThreshold(project, soilType.ifBlank { null }) ?: 95.0
    val liveCompaction = FdtCalculations.calculateCompactionPercentage(effectiveDryDensity, parsedMdd)
    val (liveResult, _) = FdtCalculations.evaluateSpotResult(liveCompaction, threshold, null)

    val activeFdtMaterials = remember(materialRequests) {
        materialRequests.filter { !it.archived && it.relatedToFdt }
    }
    val matchedApprovedQualityReport = remember(activeFdtMaterials, soilType) {
        val target = soilType.trim()
        if (target.isBlank()) null
        else activeFdtMaterials.firstOrNull { mtr ->
            (mtr.materialName.contains(target, ignoreCase = true) ||
                target.contains(mtr.materialName, ignoreCase = true) ||
                mtr.layerOrStructure.equals(target, ignoreCase = true)) &&
                mtr.statusEnum != MaterialTestingRequestStatus.COMPLETED_FAIL
        }
    }

    val stationError = if (showErrors && station.trim().length < 2) "Station is required (min 2 chars)." else null
    val offsetError = if (showErrors && offset.trim().isEmpty()) "Offset is required (e.g., 3.5m LHS or CL)." else null
    val depthError = if (showErrors && depth.trim().isEmpty()) "Depth is required (e.g., 250 mm)." else null
    val refError = if (showErrors && projectReference.trim().isEmpty()) "Project reference is required." else null
    val moistureError = if (showErrors || moistureStr.isNotEmpty()) {
        FdtCalculations.validateMoistureContent(parsedMoisture, required = showErrors)
    } else null
    val dryDensityError = if (showErrors || dryDensityStr.isNotEmpty()) {
        FdtCalculations.validateDryDensity(effectiveDryDensity, required = showErrors, wetDensity = parsedWet)
    } else null
    val wetDensityError = if (wetDensityStr.isNotEmpty()) {
        FdtCalculations.validateWetDensity(parsedWet, required = false)
    } else null
    val mddError = if (mddStr.isNotEmpty()) FdtCalculations.validateMdd(parsedMdd) else null

    val hasValidationError = station.trim().length < 2 ||
        offset.trim().isEmpty() ||
        depth.trim().isEmpty() ||
        projectReference.trim().isEmpty() ||
        FdtCalculations.validateMoistureContent(parsedMoisture, required = true) != null ||
        FdtCalculations.validateDryDensity(effectiveDryDensity, required = true, wetDensity = parsedWet) != null ||
        FdtCalculations.validateWetDensity(parsedWet, required = false) != null ||
        FdtCalculations.validateMdd(parsedMdd) != null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 840.dp
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 1140.dp else 780.dp)
                .testTag("field_density_form_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    color = PrimaryBlueContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Field Density Test (Sand Cone & Moisture Tins)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Navy800
                                )
                                Text(
                                    text = project?.let { "${it.projectName} • ${it.contractNumber}" }
                                        ?: "Automatic wet/dry density & compaction evaluation",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = DeepTestContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("field_form_material_serial_badge")
                            ) {
                                Text(
                                    text = "Mat Serial: ${materialSerial.formattedLabel}",
                                    color = DeepTestIndigo,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        if (!project?.consultantRequestTemplateFileName.isNullOrBlank()) {
                            Surface(
                                color = PassGreenContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, PassGreen.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Assignment, contentDescription = null, tint = PassGreen, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Consultant Request Format: ${project?.consultantRequestTemplateFileName}" +
                                            (project?.consultantRequestTemplateNotes?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Navy800,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                val leftPane: @Composable () -> Unit = {
                    SectionCard(
                        title = "1. Station, Offset, Standard & Quality Ref",
                        subtitle = "ASTM / BSEN standard, material serial, and Quality Test Report linkage",
                        leadingIcon = Icons.Default.EditLocationAlt
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FdtTestingStandard.entries.forEach { std ->
                                FilterChip(
                                    selected = selectedStandard == std,
                                    onClick = { selectedStandard = std },
                                    label = { Text(std.code, fontWeight = FontWeight.SemiBold) }
                                )
                            }
                            DensityTestMethod.entries.forEach { method ->
                                FilterChip(
                                    selected = selectedMethod == method,
                                    onClick = { selectedMethod = method },
                                    label = { Text(method.shortLabel) }
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = projectReference,
                            onValueChange = { projectReference = it },
                            label = { Text("Project Reference / Test No. *") },
                            placeholder = { Text("e.g., FDT-105") },
                            isError = refError != null,
                            supportingText = refError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("field_form_ref_input")
                        )

                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = station,
                            onValueChange = { station = it },
                            label = { Text("Station (Chainage) *") },
                            placeholder = { Text("e.g., 10+150") },
                            isError = stationError != null,
                            supportingText = stationError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("field_form_station_input")
                        )

                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = offset,
                                onValueChange = { offset = it },
                                label = { Text("Offset *") },
                                placeholder = { Text("e.g., 3.5m LHS / CL") },
                                isError = offsetError != null,
                                supportingText = offsetError?.let { err -> { Text(err) } },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("field_form_offset_input")
                            )
                            OutlinedTextField(
                                value = depth,
                                onValueChange = { depth = it },
                                label = { Text("Depth *") },
                                placeholder = { Text("e.g., 250 mm") },
                                isError = depthError != null,
                                supportingText = depthError?.let { err -> { Text(err) } },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("field_form_depth_input")
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = soilType,
                                onValueChange = { soilType = it },
                                label = { Text("Material / Soil Type") },
                                placeholder = { Text("e.g., Embankment, Subbase, Road Base") },
                                leadingIcon = { Icon(Icons.Default.Terrain, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .testTag("field_form_soil_input")
                            )
                            OutlinedTextField(
                                value = testingDate,
                                onValueChange = { testingDate = it },
                                label = { Text("Test Date") },
                                placeholder = { Text("YYYY-MM-DD") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier.weight(0.75f)
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Embankment", "Backfilling", "Subgrade", "Subbase", "Road Base", "Wet Mix Macadam").forEach { mat ->
                                SuggestionChip(
                                    onClick = { soilType = mat },
                                    label = { Text(mat, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = qualityReportRef,
                                onValueChange = { qualityReportRef = it },
                                label = { Text("Quality Test Report Ref") },
                                placeholder = { Text("e.g., QTR-001 or Lab Approval #") },
                                singleLine = true,
                                trailingIcon = {
                                    if (activeFdtMaterials.isNotEmpty()) {
                                        TextButton(onClick = { showQualityRefMenu = true }) {
                                            Text("Pick", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("field_form_quality_report_ref")
                            )
                            DropdownMenu(expanded = showQualityRefMenu, onDismissRequest = { showQualityRefMenu = false }) {
                                activeFdtMaterials.forEach { mtr ->
                                    val label = mtr.labReportNumber?.takeIf { it.isNotBlank() } ?: mtr.requestNumber
                                    DropdownMenuItem(
                                        text = { Text("$label • ${mtr.materialName} (${mtr.statusEnum.label})") },
                                        onClick = {
                                            qualityReportRef = label
                                            if (mddStr.isBlank() && mtr.mddValue != null) mddStr = mtr.mddValue.toString()
                                            if (omcStr.isBlank() && mtr.omcValue != null) omcStr = mtr.omcValue.toString()
                                            showQualityRefMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        if (soilType.isNotBlank() && qualityReportRef.isBlank() && matchedApprovedQualityReport == null) {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                color = ManualAmberContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ManualAmber.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = ManualAmber, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "No Quality Test Report linked for '${soilType.trim()}'",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Navy800
                                        )
                                        Text(
                                            text = "Raise a material quality test request so lab Proctor/CBR/Sieve reports stay linked.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val cleanMat = soilType.trim()
                                            onRaiseQualityReportRequest(cleanMat, projectReference.trim(), selectedStandard)
                                            if (qualityReportRef.isBlank()) {
                                                val nextSeq = (materialRequests.maxOfOrNull { it.serialNumber } ?: 0L) + 1L
                                                qualityReportRef = "QTR-${nextSeq.toString().padStart(3, '0')}"
                                            }
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("field_form_raise_quality_report_btn")
                                    ) {
                                        Text("Raise Request", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                val rightPane: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (selectedMethod == DensityTestMethod.SAND_CONE) {
                            SectionCard(
                                title = "2. Sand Cone Method Parameters (Auto Wet Density)",
                                subtitle = "Enter field cone & excavated soil weights to compute Wet Density automatically",
                                leadingIcon = Icons.Default.Calculate,
                                action = {
                                    TextButton(
                                        onClick = { showSandConeSection = !showSandConeSection },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(if (showSandConeSection) "Hide" else "Show")
                                        Icon(
                                            imageVector = if (showSandConeSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = "Toggle Sand Cone Parameters"
                                        )
                                    }
                                }
                            ) {
                                if (showSandConeSection) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = wetSoilPlusTrayStr,
                                            onValueChange = { wetSoilPlusTrayStr = it },
                                            label = { Text("Wet Soil + Tray (g)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("field_form_sand_wet_tray_input")
                                        )
                                        OutlinedTextField(
                                            value = trayWeightStr,
                                            onValueChange = { trayWeightStr = it },
                                            label = { Text("Empty Tray (g)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("field_form_sand_tray_input")
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = sandBeforeStr,
                                            onValueChange = { sandBeforeStr = it },
                                            label = { Text("Sand + Cyl Before (g)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("field_form_sand_before_input")
                                        )
                                        OutlinedTextField(
                                            value = sandAfterStr,
                                            onValueChange = { sandAfterStr = it },
                                            label = { Text("Sand + Cyl After (g)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("field_form_sand_after_input")
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = coneSandStr,
                                            onValueChange = { coneSandStr = it },
                                            label = { Text("Cone Sand Wt (g)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("field_form_sand_cone_wt_input")
                                        )
                                        OutlinedTextField(
                                            value = sandBulkDensityStr,
                                            onValueChange = { sandBulkDensityStr = it },
                                            label = { Text("Sand Bulk Density (g/cc)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("field_form_sand_bulk_density_input")
                                        )
                                    }
                                    if (sandInHole != null || holeVolumeCc != null || autoSandConeWetDensity != null) {
                                        Spacer(Modifier.height(8.dp))
                                        Surface(
                                            color = PassGreenContainer.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Sand in Hole: ${FdtCalculations.formatNumber(sandInHole, 1)} g • Hole Vol: ${FdtCalculations.formatNumber(holeVolumeCc, 1)} cc • Auto Wet Density: ${FdtCalculations.formatNumber(autoSandConeWetDensity, 3)} g/cc",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = PassGreen,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SectionCard(
                            title = "3. Moisture Content Tins (Auto Moisture %)",
                            subtitle = "Enter moisture tin oven weights to auto-compute Moisture Content %",
                            leadingIcon = Icons.Default.Science,
                            action = {
                                TextButton(
                                    onClick = { showMoistureTinSection = !showMoistureTinSection },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (showMoistureTinSection) "Hide" else "Show")
                                    Icon(
                                        imageVector = if (showMoistureTinSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = "Toggle Moisture Content Tins"
                                    )
                                }
                            }
                        ) {
                            if (showMoistureTinSection) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = tinIdStr,
                                        onValueChange = { tinIdStr = it },
                                        label = { Text("Tin ID") },
                                        placeholder = { Text("e.g., T-14") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.8f).testTag("field_form_tin_id_input")
                                    )
                                    OutlinedTextField(
                                        value = emptyTinStr,
                                        onValueChange = { emptyTinStr = it },
                                        label = { Text("Empty Tin (g)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("field_form_tin_empty_input")
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = wetPlusTinStr,
                                        onValueChange = { wetPlusTinStr = it },
                                        label = { Text("Wet Soil + Tin (g)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("field_form_tin_wet_input")
                                    )
                                    OutlinedTextField(
                                        value = dryPlusTinStr,
                                        onValueChange = { dryPlusTinStr = it },
                                        label = { Text("Dry Soil + Tin (g)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("field_form_tin_dry_input")
                                    )
                                }
                                if (tinResult.validationError != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(tinResult.validationError, color = FailRed, style = MaterialTheme.typography.labelSmall)
                                } else if (tinResult.moistureContentPct != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Surface(
                                        color = PrimaryBlueContainer.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Water: ${FdtCalculations.formatNumber(tinResult.waterMassGrams, 2)} g • Dry Soil: ${FdtCalculations.formatNumber(tinResult.drySoilMassGrams, 2)} g • Auto Moisture: ${FdtCalculations.formatNumber(tinResult.moistureContentPct, 1)}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryBlue,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }

                        SectionCard(
                            title = "4. Density, Proctor & Compaction Result",
                            subtitle = "Wet density & moisture auto-populate Dry Density and % Compaction",
                            leadingIcon = Icons.Default.Science
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = moistureStr,
                                    onValueChange = { moistureStr = it },
                                    label = { Text("Moisture Content (%) *") },
                                    placeholder = { Text("e.g., 7.4") },
                                    isError = moistureError != null,
                                    supportingText = { Text(moistureError ?: "0.0% – 50.0%") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("field_form_moisture_input")
                                )
                                OutlinedTextField(
                                    value = dryDensityStr,
                                    onValueChange = { dryDensityStr = it },
                                    label = { Text("Dry Density (g/cc) *") },
                                    placeholder = {
                                        Text(effectiveDryDensity?.let { FdtCalculations.formatNumber(it, 3) } ?: "e.g., 2.125")
                                    },
                                    isError = dryDensityError != null,
                                    supportingText = {
                                        Text(
                                            dryDensityError ?: if (parsedDryInput == null && effectiveDryDensity != null) {
                                                "Auto-computed: ${FdtCalculations.formatNumber(effectiveDryDensity, 3)}"
                                            } else {
                                                "1.10 – 2.65 g/cc"
                                            }
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("field_form_dry_density_input")
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = wetDensityStr,
                                    onValueChange = { wetDensityStr = it },
                                    label = { Text("Wet Density (g/cc)") },
                                    placeholder = { Text("Auto or e.g., 2.28") },
                                    isError = wetDensityError != null,
                                    supportingText = wetDensityError?.let { err -> { Text(err) } },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("field_form_wet_density_input")
                                )
                                OutlinedTextField(
                                    value = mddStr,
                                    onValueChange = { mddStr = it },
                                    label = { Text("Lab MDD (g/cc)") },
                                    placeholder = { Text("e.g., 2.18") },
                                    isError = mddError != null,
                                    supportingText = mddError?.let { err -> { Text(err) } },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("field_form_mdd_input")
                                )
                                OutlinedTextField(
                                    value = omcStr,
                                    onValueChange = { omcStr = it },
                                    label = { Text("OMC (%)") },
                                    placeholder = { Text("e.g., 8.5") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                    modifier = Modifier.weight(0.8f)
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = remarks,
                                onValueChange = { remarks = it },
                                label = { Text("Remarks / Field Observation") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(Modifier.height(12.dp))
                            val (bg, fg) = when (liveResult) {
                                FdtResult.PASS -> PassGreenContainer to PassGreen
                                FdtResult.FAIL -> FailRedContainer to FailRed
                                else -> PendingOrangeContainer.copy(alpha = 0.55f) to PendingOrange
                            }
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("field_form_preview_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Live Compaction Preview (${selectedStandard.code} • Min >= ${FdtCalculations.formatNumber(threshold, 1)}%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Wet: ${FdtCalculations.formatNumber(parsedWet, 3)} | Dry: ${FdtCalculations.formatNumber(effectiveDryDensity, 3)} g/cc | Comp: ${FdtCalculations.formatPercent(liveCompaction)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = fg
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    ResultBadge(liveResult)
                                }
                            }
                        }
                    }
                }

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1f)) { leftPane() }
                        Box(modifier = Modifier.weight(1.1f)) { rightPane() }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        leftPane()
                        rightPane()
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(0.85f)
                            .height(50.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (hasValidationError) {
                                showErrors = true
                            } else {
                                val resolvedDry = effectiveDryDensity ?: 0.0
                                val resolvedMoist = parsedMoisture ?: 0.0
                                val locSummary = listOfNotNull(
                                    station.trim().takeIf { it.isNotBlank() },
                                    offset.trim().takeIf { it.isNotBlank() }?.let { "Offset $it" },
                                    depth.trim().takeIf { it.isNotBlank() }?.let { "Depth $it" }
                                ).joinToString(" • ")
                                val compliantFlag = when (liveResult) {
                                    FdtResult.PASS -> true
                                    FdtResult.FAIL -> false
                                    else -> null
                                }
                                onSaveFieldDensityTest(
                                    FieldDensityTest(
                                        location = locSummary,
                                        station = station.trim(),
                                        offset = offset.trim(),
                                        depth = depth.trim(),
                                        moistureContent = resolvedMoist,
                                        dryDensity = resolvedDry,
                                        projectReference = project?.let {
                                            "${it.projectName} • ${projectReference.trim()}"
                                        } ?: projectReference.trim(),
                                        wetDensity = parsedWet,
                                        maxDryDensity = parsedMdd,
                                        omc = parsedOmc,
                                        compactionPct = liveCompaction,
                                        soilType = soilType.trim().ifBlank { null },
                                        testingDate = testingDate.trim().ifBlank { today },
                                        testMethod = selectedMethod.labelFor(selectedStandard),
                                        sandWeightGrams = sandInHole,
                                        wetSoilPlusTrayGrams = wetSoilPlusTray,
                                        trayWeightGrams = trayWt.takeIf { it > 0.0 },
                                        sandBeforeGrams = sandBefore,
                                        sandAfterGrams = sandAfter,
                                        coneSandGrams = coneSand.takeIf { it > 0.0 },
                                        sandBulkDensityGcc = sandBulkDensity,
                                        holeVolumeCc = holeVolumeCc,
                                        moistureTinId = tinIdStr.trim().ifBlank { null },
                                        wetSoilPlusTinGrams = wetPlusTinStr.trim().toDoubleOrNull(),
                                        drySoilPlusTinGrams = dryPlusTinStr.trim().toDoubleOrNull(),
                                        emptyTinGrams = emptyTinStr.trim().toDoubleOrNull(),
                                        materialSerialLabel = materialSerial.formattedLabel,
                                        qualityTestReportRef = qualityReportRef.trim().ifBlank { null },
                                        result = liveResult.name,
                                        compliant = compliantFlag,
                                        remarks = remarks.trim().ifBlank { null }
                                    )
                                )
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .testTag("field_form_save_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save FieldDensityTest", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
