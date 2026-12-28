package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FdtCalculations
import com.example.model.AttachmentKind
import com.example.model.DataSyncStatus
import com.example.model.DensityTestMethod
import com.example.model.FdtProject
import com.example.model.FdtResult
import com.example.model.FdtTestingStandard
import com.example.model.FieldDensityTest
import com.example.model.SitePhotoAttachment
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.InsideWetDensityCalculatorPanel
import com.example.ui.components.ResultBadge
import com.example.ui.components.SectionCard
import com.example.ui.components.SitePhotoUtils
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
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
import java.util.UUID

@Composable
fun DataEntryScreen(
    project: FdtProject?,
    recentTests: List<FieldDensityTest>,
    syncStatus: DataSyncStatus,
    currentUserId: String = "",
    currentUserName: String = "Field Engineer",
    isBusy: Boolean,
    onSaveDensityTest: (FieldDensityTest) -> Unit,
    onSyncToCloud: () -> Unit,
    onExportCloudBackup: () -> Unit,
    onRestoreCloudBackup: (Uri) -> Unit,
    onOpenTestDetail: (String) -> Unit = {},
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val defaultRef = remember(project?.id, project?.nextRefSequence) {
        if (project != null) {
            FdtCalculations.formatReferenceNumber(project.refPrefix, project.nextRefSequence)
        } else {
            "FDT-1"
        }
    }
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var selectedStandard by remember { mutableStateOf(FdtTestingStandard.ASTM) }
    var selectedMethod by remember { mutableStateOf(DensityTestMethod.SAND_CONE) }
    var gaugeMode by remember { mutableStateOf("Direct Transmission") }
    var showInsideWetPanel by remember { mutableStateOf(false) }
    var projectReference by remember(defaultRef) { mutableStateOf(defaultRef) }
    var station by remember { mutableStateOf("") }
    var offset by remember { mutableStateOf("") }
    var depth by remember { mutableStateOf("") }
    var soilType by remember { mutableStateOf("") }
    var testingDate by remember { mutableStateOf(today) }
    var moistureStr by remember { mutableStateOf("") }
    var sandWeightStr by remember { mutableStateOf("") }
    var wetDensityStr by remember { mutableStateOf("") }
    var dryDensityStr by remember { mutableStateOf("") }
    var mddStr by remember { mutableStateOf("") }
    var omcStr by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var sitePhotos by remember { mutableStateOf<List<SitePhotoAttachment>>(emptyList()) }
    var showCameraDialog by remember { mutableStateOf(false) }
    var showErrors by remember { mutableStateOf(false) }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && sitePhotos.size < 20) {
            val encoded = SitePhotoUtils.compressUriToDataUri(
                context = context,
                uri = uri,
                kind = AttachmentKind.SITE_PHOTO
            )
            if (!encoded.isNullOrBlank()) {
                val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                val photo = SitePhotoAttachment(
                    photoId = "photo_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                    dataUri = encoded,
                    caption = listOfNotNull(
                        station.trim().takeIf { it.isNotBlank() },
                        depth.trim().takeIf { it.isNotBlank() }
                    ).joinToString(" • ").ifBlank { "Test Site Photo" },
                    attachmentType = AttachmentKind.SITE_PHOTO.name,
                    capturedByUid = currentUserId,
                    capturedByName = currentUserName,
                    capturedAtDisplay = nowStr,
                    fileName = "site_photo_${sitePhotos.size + 1}.jpg",
                    mimeType = "image/jpeg"
                )
                sitePhotos = sitePhotos + photo
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onRestoreCloudBackup(uri)
        }
    }

    val parsedMoisture = moistureStr.trim().toDoubleOrNull()
    val parsedSandWeight = sandWeightStr.trim().toDoubleOrNull()
    val parsedWet = wetDensityStr.trim().toDoubleOrNull()
    val parsedDryInput = dryDensityStr.trim().toDoubleOrNull()
    val effectiveDryDensity = parsedDryInput ?: FdtCalculations.calculateDryDensity(parsedWet, parsedMoisture)
    val parsedMdd = mddStr.trim().toDoubleOrNull()
    val parsedOmc = omcStr.trim().toDoubleOrNull()

    val threshold = FdtCalculations.resolveAcceptanceThreshold(project, soilType.ifBlank { null }) ?: 95.0
    val liveCompaction = FdtCalculations.calculateCompactionPercentage(effectiveDryDensity, parsedMdd)
    val (liveResult, _) = FdtCalculations.evaluateSpotResult(liveCompaction, threshold, null)

    val refError = if (showErrors && projectReference.trim().isEmpty()) "Test reference is required." else null
    val stationError = if (showErrors && station.trim().length < 2) "Station (chainage) is required (min 2 chars)." else null
    val depthError = if (showErrors && depth.trim().isEmpty()) "Depth is required (e.g., 250 mm)." else null
    val moistureError = if (showErrors || moistureStr.isNotEmpty()) {
        FdtCalculations.validateMoistureContent(parsedMoisture, required = showErrors)
    } else null
    val sandWeightError = if (selectedMethod == DensityTestMethod.SAND_CONE && sandWeightStr.isNotEmpty()) {
        FdtCalculations.validateSandWeight(parsedSandWeight)
    } else null
    val wetDensityError = if (wetDensityStr.isNotEmpty()) {
        FdtCalculations.validateWetDensity(parsedWet, required = false)
    } else null
    val dryDensityError = if (showErrors || dryDensityStr.isNotEmpty()) {
        FdtCalculations.validateDryDensity(effectiveDryDensity, required = showErrors, wetDensity = parsedWet)
    } else null
    val mddError = if (mddStr.isNotEmpty()) FdtCalculations.validateMdd(parsedMdd) else null
    val omcError = if (omcStr.isNotEmpty()) FdtCalculations.validateOmc(parsedOmc) else null

    val missingMandatoryFields = buildList {
        if (projectReference.trim().isEmpty()) add("Test Reference")
        if (station.trim().length < 2) add("Station")
        if (depth.trim().isEmpty()) add("Depth")
        if (FdtCalculations.validateMoistureContent(parsedMoisture, required = true) != null) add("Moisture Content (%)")
        if (FdtCalculations.validateDryDensity(effectiveDryDensity, required = true, wetDensity = parsedWet) != null) add("Dry Density (g/cc)")
    }

    val hasValidationError = missingMandatoryFields.isNotEmpty() ||
        FdtCalculations.validateWetDensity(parsedWet, required = false) != null ||
        FdtCalculations.validateMdd(parsedMdd) != null ||
        FdtCalculations.validateOmc(parsedOmc) != null ||
        (selectedMethod == DensityTestMethod.SAND_CONE && sandWeightStr.isNotEmpty() && FdtCalculations.validateSandWeight(parsedSandWeight) != null)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 780.dp)
                .testTag("data_entry_screen"),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Header with Cloud Sync Status
            item {
                val statusColors = when {
                    !syncStatus.isCloudBacked -> PendingOrangeContainer.copy(alpha = 0.45f) to PendingOrange
                    !syncStatus.isOnline || syncStatus.pendingUploads > 0 -> PrimaryBlueContainer.copy(alpha = 0.55f) to PrimaryBlue
                    else -> PassGreenContainer.copy(alpha = 0.65f) to PassGreen
                }
                Surface(
                    color = Navy800,
                    shape = RoundedCornerShape(16.dp),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Field Density Data Entry",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite
                                )
                                Text(
                                    text = project?.let { "${it.projectName} • ${it.contractNumber}" }
                                        ?: "Project FDT Test Storage & Cloud Sync",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = statusColors.first,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, statusColors.second.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            !syncStatus.isCloudBacked -> Icons.Default.CloudOff
                                            syncStatus.pendingUploads > 0 -> Icons.Default.CloudSync
                                            else -> Icons.Default.CloudDone
                                        },
                                        contentDescription = "Cloud Sync Status",
                                        tint = statusColors.second,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = when {
                                            !syncStatus.isCloudBacked -> "Local Mode"
                                            !syncStatus.isOnline -> "Offline (${syncStatus.pendingUploads} queued)"
                                            syncStatus.pendingUploads > 0 -> "Syncing (${syncStatus.pendingUploads})"
                                            else -> "Firestore Synced"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColors.second
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 1. Testing Standard (ASTM / BS EN) & Method Selector (Sand Cone vs Nuclear Gauge)
            item {
                SectionCard(
                    title = "1. Density Test Standard & Method",
                    subtitle = "Choose ASTM or BS EN standard and Sand Replacement or Nuclear Gauge",
                    leadingIcon = Icons.Default.PrecisionManufacturing
                ) {
                    Text(
                        text = "Testing Standard (ASTM / BS EN)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FdtTestingStandard.entries.forEach { std ->
                            FilterChip(
                                selected = selectedStandard == std,
                                onClick = { selectedStandard = std },
                                label = { Text("${std.code} Standard") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("data_entry_std_${if (std == FdtTestingStandard.ASTM) "astm" else "bsen"}")
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("data_entry_method_selector"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MethodChoiceCard(
                            title = if (selectedStandard == FdtTestingStandard.BS_EN) "Sand Replacement" else "Sand Cone",
                            standard = DensityTestMethod.SAND_CONE.standardCodeFor(selectedStandard),
                            selected = selectedMethod == DensityTestMethod.SAND_CONE,
                            icon = Icons.Default.Science,
                            onClick = { selectedMethod = DensityTestMethod.SAND_CONE },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_entry_method_sand_cone")
                        )
                        MethodChoiceCard(
                            title = "Nuclear Gauge",
                            standard = DensityTestMethod.NUCLEAR_GAUGE.standardCodeFor(selectedStandard),
                            selected = selectedMethod == DensityTestMethod.NUCLEAR_GAUGE,
                            icon = Icons.Default.Sensors,
                            onClick = { selectedMethod = DensityTestMethod.NUCLEAR_GAUGE },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_entry_method_nuclear_gauge")
                        )
                    }

                    if (selectedMethod == DensityTestMethod.NUCLEAR_GAUGE) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Gauge Mode:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            listOf("Direct Transmission", "Backscatter").forEach { mode ->
                                FilterChip(
                                    selected = gaugeMode == mode,
                                    onClick = { gaugeMode = mode },
                                    label = { Text(mode) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PrimaryBlueContainer,
                                        selectedLabelColor = Navy800
                                    ),
                                    modifier = Modifier.height(40.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Station, Offset, Depth & Soil Classification
            item {
                SectionCard(
                    title = "2. Station, Offset & Depth",
                    subtitle = "Record exact stationing, lift depth, and manual soil type",
                    leadingIcon = Icons.Default.EditLocationAlt
                ) {
                    OutlinedTextField(
                        value = projectReference,
                        onValueChange = { projectReference = it },
                        label = { Text("Project Reference / Test No. *") },
                        placeholder = { Text("e.g., FDT-1540") },
                        isError = refError != null,
                        supportingText = refError?.let { err -> { Text(err) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("data_entry_ref_input")
                    )

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = station,
                        onValueChange = { station = it },
                        label = { Text("Station (Chainage) *") },
                        placeholder = { Text("e.g., 10+250 or 0+150") },
                        isError = stationError != null,
                        supportingText = stationError?.let { err -> { Text(err) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("data_entry_station_input")
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = offset,
                            onValueChange = { offset = it },
                            label = { Text("Offset / Side") },
                            placeholder = { Text("e.g., 3.5m LHS / CL") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_entry_offset_input")
                        )
                        OutlinedTextField(
                            value = depth,
                            onValueChange = { depth = it },
                            label = { Text("Test Depth *") },
                            placeholder = { Text("e.g., 250 mm") },
                            isError = depthError != null,
                            supportingText = depthError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_entry_depth_input")
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("150 mm", "200 mm", "250 mm", "300 mm").forEach { presetDepth ->
                            FilterChip(
                                selected = depth.trim().equals(presetDepth, ignoreCase = true),
                                onClick = { depth = presetDepth },
                                label = { Text(presetDepth) }
                            )
                        }
                        listOf("CL", "LHS", "RHS").forEach { presetOffset ->
                            FilterChip(
                                selected = offset.trim().equals(presetOffset, ignoreCase = true),
                                onClick = { offset = presetOffset },
                                label = { Text(presetOffset) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = soilType,
                            onValueChange = { soilType = it },
                            label = { Text("Soil Type (Manual Entry)") },
                            placeholder = { Text("Enter soil / layer type") },
                            leadingIcon = {
                                Icon(Icons.Default.Terrain, contentDescription = null)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("data_entry_soil_input")
                        )
                        OutlinedTextField(
                            value = testingDate,
                            onValueChange = { testingDate = it },
                            label = { Text("Test Date") },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .weight(0.75f)
                                .testTag("data_entry_date_input")
                        )
                    }
                }
            }

            // 3. Moisture Content & Method-Specific Density Readings + Separate Inside Wet Density Panel
            item {
                val cardSubtitle = if (selectedMethod == DensityTestMethod.SAND_CONE) {
                    "${selectedMethod.labelFor(selectedStandard)}: enter moisture %, optional calibration sand weight, or calculate inside wet density below"
                } else {
                    "${selectedMethod.labelFor(selectedStandard)}: enter gauge moisture %, wet density, and field dry density"
                }
                SectionCard(
                    title = "3. Moisture & Density Readings",
                    subtitle = cardSubtitle,
                    leadingIcon = Icons.Default.Science,
                    action = {
                        OutlinedButton(
                            onClick = { showInsideWetPanel = !showInsideWetPanel },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("data_entry_toggle_inside_wet_btn")
                        ) {
                            Text(
                                text = if (showInsideWetPanel) "Hide Wet Calc" else "Inside Wet Calc",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                ) {
                    AnimatedVisibility(visible = showInsideWetPanel) {
                        Column {
                            InsideWetDensityCalculatorPanel(
                                initialStandard = selectedStandard,
                                onStandardChange = { selectedStandard = it },
                                onApplyWetDensity = { wetDensityGcc, sandInHoleGrams, _, _ ->
                                    wetDensityStr = String.format(Locale.US, "%.3f", wetDensityGcc)
                                    if (sandInHoleGrams != null) {
                                        sandWeightStr = String.format(Locale.US, "%.1f", sandInHoleGrams)
                                    }
                                    showInsideWetPanel = false
                                },
                                modifier = Modifier.testTag("data_entry_inside_wet_calc_panel")
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = moistureStr,
                            onValueChange = { moistureStr = it },
                            label = { Text("Moisture Content (%) *") },
                            placeholder = { Text("e.g., 7.4") },
                            isError = moistureError != null,
                            supportingText = {
                                Text(moistureError ?: "0.0% – 50.0%")
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_entry_moisture_input")
                        )

                        OutlinedTextField(
                            value = dryDensityStr,
                            onValueChange = { dryDensityStr = it },
                            label = {
                                Text(
                                    if (selectedMethod == DensityTestMethod.NUCLEAR_GAUGE) {
                                        "Gauge Dry Density (g/cc) *"
                                    } else {
                                        "Dry Density (g/cc) *"
                                    }
                                )
                            },
                            placeholder = {
                                Text(
                                    effectiveDryDensity?.let { FdtCalculations.formatNumber(it, 3) } ?: "e.g., 2.115"
                                )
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
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_entry_dry_density_input")
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = wetDensityStr,
                            onValueChange = { wetDensityStr = it },
                            label = {
                                Text(
                                    if (selectedMethod == DensityTestMethod.NUCLEAR_GAUGE) {
                                        "Gauge Wet Density (g/cc)"
                                    } else {
                                        "Wet Density (g/cc)"
                                    }
                                )
                            },
                            placeholder = { Text("Optional, e.g., 2.28") },
                            isError = wetDensityError != null,
                            supportingText = wetDensityError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_entry_wet_density_input")
                        )

                        if (selectedMethod == DensityTestMethod.SAND_CONE) {
                            OutlinedTextField(
                                value = sandWeightStr,
                                onValueChange = { sandWeightStr = it },
                                label = { Text("Sand Weight (g)") },
                                placeholder = { Text("Optional, e.g., 1650") },
                                isError = sandWeightError != null,
                                supportingText = sandWeightError?.let { err -> { Text(err) } },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("data_entry_sand_weight_input")
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = mddStr,
                            onValueChange = { mddStr = it },
                            label = { Text("Lab MDD (g/cc)") },
                            placeholder = { Text("Optional, e.g., 2.18") },
                            isError = mddError != null,
                            supportingText = mddError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_entry_mdd_input")
                        )
                        OutlinedTextField(
                            value = omcStr,
                            onValueChange = { omcStr = it },
                            label = { Text("Lab OMC (%)") },
                            placeholder = { Text("Optional, e.g., 7.0") },
                            isError = omcError != null,
                            supportingText = omcError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("data_entry_omc_input")
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Field Remarks / Gauge Serial") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("data_entry_remarks_input")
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
                            .testTag("data_entry_preview_card")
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
                                    text = "${selectedMethod.shortLabel} Preview (Req >= ${FdtCalculations.formatNumber(threshold, 1)}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Dry: ${FdtCalculations.formatNumber(effectiveDryDensity, 3)} g/cc  |  Compaction: ${FdtCalculations.formatPercent(liveCompaction)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                                if (parsedMoisture != null && parsedOmc != null) {
                                    val delta = parsedMoisture - parsedOmc
                                    val sign = if (delta >= 0.0) "+" else ""
                                    Text(
                                        text = "Moisture vs OMC: $sign${FdtCalculations.formatNumber(delta, 1)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            ResultBadge(liveResult)
                        }
                    }
                }
            }

            // 4. Test Site Photo Capture (CameraX API)
            item {
                SectionCard(
                    title = "4. Test Site Photos (CameraX)",
                    subtitle = "Capture a geo-reference photo of the test hole/gauge setup to attach in Firestore",
                    leadingIcon = Icons.Default.CameraAlt
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showCameraDialog = true },
                            enabled = !isBusy && sitePhotos.size < 20,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryBlue,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("data_entry_camera_btn")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Capture Site Photo", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Capture Site Photo", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                galleryPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isBusy && sitePhotos.size < 20,
                            modifier = Modifier
                                .weight(0.75f)
                                .height(48.dp)
                                .testTag("data_entry_gallery_btn")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Choose Photo", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery", maxLines = 1)
                        }
                    }

                    if (sitePhotos.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "${sitePhotos.size} site photo(s) ready to store with this test",
                            style = MaterialTheme.typography.labelMedium,
                            color = PassGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("data_entry_photos_strip")
                        ) {
                            itemsIndexed(sitePhotos, key = { _, p -> p.photoId }) { index, photo ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.width(126.dp)
                                ) {
                                    Box {
                                        Column {
                                            AsyncImage(
                                                model = photo.dataUri,
                                                contentDescription = photo.caption.ifBlank { "Captured site photo ${index + 1}" },
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(84.dp)
                                                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                            )
                                            Text(
                                                text = photo.caption.ifBlank { photo.fileName.ifBlank { "Site Photo" } },
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                sitePhotos = sitePhotos.filterNot { it.photoId == photo.photoId }
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(32.dp)
                                                .testTag("data_entry_remove_photo_$index")
                                        ) {
                                            Surface(
                                                color = Navy800.copy(alpha = 0.78f),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remove captured photo",
                                                    tint = PureWhite,
                                                    modifier = Modifier
                                                        .padding(3.dp)
                                                        .size(14.dp)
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

            // Validation Summary Banner (shown when submit tapped with missing mandatory fields)
            if (showErrors && hasValidationError) {
                item {
                    Surface(
                        color = FailRedContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FailRed.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("data_entry_validation_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Validation error",
                                tint = FailRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (missingMandatoryFields.isNotEmpty()) {
                                    "Complete mandatory fields before saving to Firestore: ${missingMandatoryFields.joinToString(", ")}"
                                } else {
                                    "Correct highlighted measurement ranges before saving to Firestore."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = FailRed
                            )
                        }
                    }
                }
            }

            // Action Buttons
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
                            .testTag("data_entry_cancel_btn")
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
                                val resolvedOffset = offset.trim().ifBlank { "CL" }
                                val locSummary = listOfNotNull(
                                    station.trim().takeIf { it.isNotBlank() },
                                    "Offset $resolvedOffset",
                                    depth.trim().takeIf { it.isNotBlank() }?.let { "Depth $it" }
                                ).joinToString(" • ")
                                val compliantFlag = when (liveResult) {
                                    FdtResult.PASS -> true
                                    FdtResult.FAIL -> false
                                    else -> null
                                }
                                val methodNote = if (selectedMethod == DensityTestMethod.NUCLEAR_GAUGE) {
                                    "Gauge Mode: $gaugeMode"
                                } else {
                                    null
                                }
                                val combinedRemarks = listOfNotNull(
                                    methodNote,
                                    remarks.trim().takeIf { it.isNotBlank() }
                                ).joinToString(" | ").ifBlank { null }

                                onSaveDensityTest(
                                    FieldDensityTest(
                                        location = locSummary,
                                        station = station.trim(),
                                        offset = resolvedOffset,
                                        depth = depth.trim(),
                                        moistureContent = resolvedMoist,
                                        dryDensity = resolvedDry,
                                        projectReference = project?.let {
                                            "${it.projectName} • ${projectReference.trim()}"
                                        } ?: projectReference.trim(),
                                        wetDensity = parsedWet,
                                        maxDryDensity = parsedMdd,
                                        omc = parsedOmc,
                                        sandWeightGrams = if (selectedMethod == DensityTestMethod.SAND_CONE) parsedSandWeight else null,
                                        testMethod = selectedMethod.labelFor(selectedStandard),
                                        sitePhotos = sitePhotos,
                                        compactionPct = liveCompaction,
                                        soilType = soilType.trim().ifBlank { null },
                                        testingDate = testingDate.trim().ifBlank { today },
                                        result = liveResult.name,
                                        compliant = compliantFlag,
                                        remarks = combinedRemarks
                                    )
                                )
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1.45f)
                            .height(50.dp)
                            .testTag("data_entry_save_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save & Sync Test", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 5. Cloud Backup & Sync Controls
            item {
                SectionCard(
                    title = "5. Cloud Sync & Project Backups",
                    subtitle = syncStatus.lastSyncedAtDisplay?.let { "Last synced: $it" }
                        ?: "Automatic Firestore offline cache + portable JSON cloud backups",
                    leadingIcon = Icons.Default.CloudSync,
                    modifier = Modifier.testTag("data_entry_cloud_sync_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSyncToCloud,
                            enabled = !isBusy && !syncStatus.isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("data_entry_sync_btn")
                        ) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (syncStatus.isSyncing) "Syncing..." else "Sync Now", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onExportCloudBackup,
                            enabled = !isBusy && project != null,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("data_entry_backup_export_btn")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup JSON", maxLines = 1)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        enabled = !isBusy && project != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("data_entry_backup_restore_btn")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Restore Project Backup from JSON")
                    }

                    if (!syncStatus.lastError.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = syncStatus.lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = FailRed
                        )
                    }
                }
            }

            // 6. Recent Tests List Fetched from Firestore (Summary View)
            item {
                val passCount = recentTests.count { it.resultEnum == FdtResult.PASS }
                val failCount = recentTests.count { it.resultEnum == FdtResult.FAIL }
                val pendingCount = recentTests.count { it.resultEnum == FdtResult.PENDING }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("data_entry_recent_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Tests from Firestore (${recentTests.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Navy800
                        )
                        Text(
                            text = "$passCount Pass • $failCount Fail • $pendingCount Pending",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (recentTests.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No tests recorded yet for this project. Complete the form above to store and sync your first FDT entry.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = recentTests.take(15),
                key = { idx, test -> test.id.ifBlank { "${test.projectReference}_${test.station}_$idx" } }
            ) { idx, test ->
                RecentTestSummaryCard(
                    test = test,
                    onClick = {
                        if (test.id.isNotBlank()) {
                            onOpenTestDetail(test.id)
                        }
                    },
                    modifier = Modifier.testTag("data_entry_recent_item_$idx")
                )
            }
        }
    }

    if (showCameraDialog) {
        CameraCaptureDialog(
            initialKind = AttachmentKind.SITE_PHOTO,
            allowKindSelection = false,
            targetRecordLabel = projectReference.trim().ifBlank { station.trim().ifBlank { "FDT Site" } },
            onDismiss = { showCameraDialog = false },
            onPhotoCaptured = { dataUri, caption, kind ->
                showCameraDialog = false
                if (dataUri.isNotBlank() && sitePhotos.size < 20) {
                    val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                    val photo = SitePhotoAttachment(
                        photoId = "photo_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                        dataUri = dataUri,
                        caption = caption.trim().ifBlank {
                            listOfNotNull(
                                station.trim().takeIf { it.isNotBlank() },
                                depth.trim().takeIf { it.isNotBlank() }
                            ).joinToString(" • ").ifBlank { "CameraX Site Photo" }
                        },
                        attachmentType = kind.name,
                        capturedByUid = currentUserId,
                        capturedByName = currentUserName,
                        capturedAtDisplay = nowStr,
                        fileName = "camerax_site_${sitePhotos.size + 1}.jpg",
                        mimeType = "image/jpeg"
                    )
                    sitePhotos = sitePhotos + photo
                }
            },
            onPickFromGallery = {
                showCameraDialog = false
                galleryPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }
}

@Composable
private fun RecentTestSummaryCard(
    test: FieldDensityTest,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${test.station.ifBlank { test.location }} • ${test.testMethodEnum.shortLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = test.projectReference.ifBlank { test.testingDate },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                ResultBadge(test.resultEnum)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SummaryMetricInline(label = "Depth", value = test.depth.ifBlank { "-" })
                SummaryMetricInline(label = "Moisture", value = "${FdtCalculations.formatNumber(test.moistureContent, 1)}%")
                SummaryMetricInline(label = "Dry Dens.", value = "${FdtCalculations.formatNumber(test.dryDensity, 3)} g/cc")
                SummaryMetricInline(label = "Comp.", value = FdtCalculations.formatPercent(test.compactionPct))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (test.pendingSync) "Pending cloud sync • ${test.testingDate}" else "Synced to Firestore • ${test.testingDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (test.pendingSync) PendingOrange else PassGreen
                )
                if (test.sitePhotos.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Site photos attached",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${test.sitePhotos.size} photo(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricInline(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MethodChoiceCard(
    title: String,
    standard: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) PrimaryBlueContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.height(74.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Navy800 else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = standard,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
