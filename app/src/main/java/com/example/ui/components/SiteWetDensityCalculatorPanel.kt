package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.FdtCalculations
import com.example.model.FdtProject
import com.example.model.FdtResult
import com.example.model.FdtTestingStandard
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
import java.util.Locale

enum class WetDensityMethod(val label: String, val tag: String) {
    SAND_CONE("Sand Replacement", "calc_mode_sand_cone"),
    CORE_CUTTER("Core Cutter", "calc_mode_core_cutter"),
    MASS_VOLUME("Mass / Hole Vol", "calc_mode_mass_vol"),
    DIRECT_WET("Direct Wet Density", "calc_mode_direct_wet")
}

/**
 * Separate dedicated panel for Inside (In-Situ) Wet Density calculation (ASTM D1556 / BS 1377-9):
 * Sand Replacement, Core Cutter, Mass/Hole Volume, and Direct Wet Density.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsideWetDensityCalculatorPanel(
    initialStandard: FdtTestingStandard = FdtTestingStandard.ASTM,
    initialWetDensity: String = "",
    onStandardChange: ((FdtTestingStandard) -> Unit)? = null,
    onApplyWetDensity: ((wetDensityGcc: Double, sandInHoleGrams: Double?, holeVolumeCc: Double?, methodLabel: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var standard by remember(initialStandard) { mutableStateOf(initialStandard) }
    var method by remember(initialWetDensity) {
        mutableStateOf(
            if (initialWetDensity.isNotBlank()) WetDensityMethod.DIRECT_WET else WetDensityMethod.SAND_CONE
        )
    }

    // Sand Replacement inputs
    var soilWetMassText by remember { mutableStateOf("") }
    var trayWeightText by remember { mutableStateOf("0") }
    var sandBeforeText by remember { mutableStateOf("") }
    var sandAfterText by remember { mutableStateOf("") }
    var sandInConeText by remember { mutableStateOf("1350") }
    var sandBulkDensityText by remember { mutableStateOf("1.42") }

    // Core Cutter inputs
    var cutterPlusWetText by remember { mutableStateOf("") }
    var emptyCutterText by remember { mutableStateOf("") }
    var cutterDiameterMmText by remember { mutableStateOf("100") }
    var cutterHeightMmText by remember { mutableStateOf("127.3") }
    var cutterVolumeOverrideText by remember { mutableStateOf("") }

    // Direct Hole Volume / Direct Wet Density
    var holeVolumeText by remember { mutableStateOf("") }
    var directWetText by remember(initialWetDensity) { mutableStateOf(initialWetDensity) }

    val insideResult = when (method) {
        WetDensityMethod.SAND_CONE -> FdtCalculations.calculateInsideWetDensitySandReplacement(
            wetSoilPlusTrayGrams = soilWetMassText.toDoubleOrNull(),
            trayGrams = trayWeightText.toDoubleOrNull() ?: 0.0,
            sandBeforeGrams = sandBeforeText.toDoubleOrNull(),
            sandAfterGrams = sandAfterText.toDoubleOrNull(),
            sandInConeGrams = sandInConeText.toDoubleOrNull(),
            sandBulkDensityGcc = sandBulkDensityText.toDoubleOrNull()
        )
        WetDensityMethod.CORE_CUTTER -> {
            val autoVol = cutterVolumeOverrideText.toDoubleOrNull()
                ?: FdtCalculations.calculateCutterVolumeCc(
                    diameterMm = cutterDiameterMmText.toDoubleOrNull(),
                    heightMm = cutterHeightMmText.toDoubleOrNull()
                )
            FdtCalculations.calculateInsideWetDensityCoreCutter(
                cutterPlusWetSoilGrams = cutterPlusWetText.toDoubleOrNull(),
                emptyCutterGrams = emptyCutterText.toDoubleOrNull(),
                cutterVolumeCc = autoVol
            )
        }
        WetDensityMethod.MASS_VOLUME -> {
            val netMass = soilWetMassText.toDoubleOrNull()
            val holeVol = holeVolumeText.toDoubleOrNull()
            val wet = FdtCalculations.calculateWetDensityFromMassVolume(netMass, holeVol)
            FdtCalculations.InsideWetDensityResult(
                netWetSoilGrams = netMass,
                sandInHoleGrams = null,
                holeVolumeCc = holeVol,
                wetDensityGcc = wet,
                validationError = FdtCalculations.validateWetDensity(wet, required = false)
            )
        }
        WetDensityMethod.DIRECT_WET -> {
            val wet = directWetText.toDoubleOrNull()
            FdtCalculations.InsideWetDensityResult(
                netWetSoilGrams = null,
                sandInHoleGrams = null,
                holeVolumeCc = null,
                wetDensityGcc = wet,
                validationError = FdtCalculations.validateWetDensity(wet, required = false)
            )
        }
    }

    val resolvedMethodLabel = standard.code

    SectionCard(
        title = "Inside (In-Situ) Wet Density Calculation Panel",
        subtitle = "Sand-in-hole, test hole volume & excavated wet soil mass (${standard.code})",
        modifier = modifier.testTag("inside_wet_density_panel"),
        action = {
            Icon(
                imageVector = Icons.Default.Scale,
                contentDescription = "Inside Wet Density Calculator",
                tint = Navy800
            )
        }
    ) {
        Text(
            text = "Testing Standard",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = standard == FdtTestingStandard.ASTM,
                onClick = {
                    standard = FdtTestingStandard.ASTM
                    onStandardChange?.invoke(FdtTestingStandard.ASTM)
                },
                label = { Text("ASTM") },
                modifier = Modifier.testTag("inside_wet_std_astm")
            )
            FilterChip(
                selected = standard == FdtTestingStandard.BS_EN,
                onClick = {
                    standard = FdtTestingStandard.BS_EN
                    onStandardChange?.invoke(FdtTestingStandard.BS_EN)
                },
                label = { Text("BSEN") },
                modifier = Modifier.testTag("inside_wet_std_bsen")
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "Inside Wet Density Method",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            WetDensityMethod.entries.forEach { m ->
                FilterChip(
                    selected = method == m,
                    onClick = { method = m },
                    label = { Text(m.label) },
                    modifier = Modifier.testTag(m.tag)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        when (method) {
            WetDensityMethod.SAND_CONE -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = soilWetMassText,
                            onValueChange = { soilWetMassText = it },
                            label = { Text("Excavated Wet Soil (g)") },
                            placeholder = { Text("e.g., 3850") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("calc_wet_mass_input")
                        )
                        OutlinedTextField(
                            value = trayWeightText,
                            onValueChange = { trayWeightText = it },
                            label = { Text("Tray (g)") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(0.75f)
                                .testTag("calc_tray_mass_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sandBeforeText,
                            onValueChange = { sandBeforeText = it },
                            label = { Text("Sand + Cyl Before (g)") },
                            placeholder = { Text("e.g., 6500") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_sand_before_input")
                        )
                        OutlinedTextField(
                            value = sandAfterText,
                            onValueChange = { sandAfterText = it },
                            label = { Text("Sand + Cyl After (g)") },
                            placeholder = { Text("e.g., 2720") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_sand_after_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sandInConeText,
                            onValueChange = { sandInConeText = it },
                            label = { Text("Sand in Cone (g)") },
                            placeholder = { Text("1350") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_sand_cone_input")
                        )
                        OutlinedTextField(
                            value = sandBulkDensityText,
                            onValueChange = { sandBulkDensityText = it },
                            label = { Text("Sand Bulk Density (g/cc)") },
                            placeholder = { Text("1.42") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_sand_density_input")
                        )
                    }
                }
            }

            WetDensityMethod.CORE_CUTTER -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cutterPlusWetText,
                            onValueChange = { cutterPlusWetText = it },
                            label = { Text("Cutter + Wet Soil (g)") },
                            placeholder = { Text("e.g., 3180") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_cutter_wet_input")
                        )
                        OutlinedTextField(
                            value = emptyCutterText,
                            onValueChange = { emptyCutterText = it },
                            label = { Text("Empty Cutter (g)") },
                            placeholder = { Text("e.g., 980") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_cutter_empty_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cutterDiameterMmText,
                            onValueChange = { cutterDiameterMmText = it },
                            label = { Text("Dia (mm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cutterHeightMmText,
                            onValueChange = { cutterHeightMmText = it },
                            label = { Text("Height (mm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cutterVolumeOverrideText,
                            onValueChange = { cutterVolumeOverrideText = it },
                            label = { Text("Vol Override (cm³)") },
                            placeholder = { Text("Auto") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("calc_cutter_vol_input")
                        )
                    }
                }
            }

            WetDensityMethod.MASS_VOLUME -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = soilWetMassText,
                        onValueChange = { soilWetMassText = it },
                        label = { Text("Wet Soil Mass (g)") },
                        placeholder = { Text("e.g., 3850") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_wet_mass_input")
                    )
                    OutlinedTextField(
                        value = holeVolumeText,
                        onValueChange = { holeVolumeText = it },
                        label = { Text("Hole Volume (cm³)") },
                        placeholder = { Text("e.g., 1710") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_hole_vol_input")
                    )
                }
            }

            WetDensityMethod.DIRECT_WET -> {
                OutlinedTextField(
                    value = directWetText,
                    onValueChange = { directWetText = it },
                    label = { Text("Field Wet Density (g/cc)") },
                    placeholder = { Text("e.g., 2.250") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_direct_wet_input")
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Surface(
            color = PrimaryBlueContainer.copy(alpha = 0.5f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("inside_wet_density_result_card")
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
                    Text(
                        text = "Inside Wet Density Output (${standard.code})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Navy800
                    )
                    Text(
                        text = insideResult.wetDensityGcc?.let { "${FdtCalculations.formatNumber(it, 3)} g/cc" } ?: "-",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = PrimaryBlue
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Net Wet Soil: ${insideResult.netWetSoilGrams?.let { "${FdtCalculations.formatNumber(it, 1)} g" } ?: "-"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (insideResult.sandInHoleGrams != null) {
                        Text(
                            text = "Sand in Hole: ${FdtCalculations.formatNumber(insideResult.sandInHoleGrams, 1)} g",
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Hole Vol: ${insideResult.holeVolumeCc?.let { "${FdtCalculations.formatNumber(it, 1)} cm³" } ?: "-"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!insideResult.validationError.isNullOrBlank()) {
                    Text(
                        text = insideResult.validationError,
                        style = MaterialTheme.typography.labelSmall,
                        color = FailRed
                    )
                }
                if (onApplyWetDensity != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                soilWetMassText = ""
                                trayWeightText = "0"
                                sandBeforeText = ""
                                sandAfterText = ""
                                cutterPlusWetText = ""
                                emptyCutterText = ""
                                cutterVolumeOverrideText = ""
                                holeVolumeText = ""
                                directWetText = ""
                            },
                            modifier = Modifier.height(42.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset inside wet calc", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                        Button(
                            onClick = {
                                val wet = insideResult.wetDensityGcc ?: return@Button
                                onApplyWetDensity(
                                    wet,
                                    insideResult.sandInHoleGrams,
                                    insideResult.holeVolumeCc,
                                    resolvedMethodLabel
                                )
                            },
                            enabled = insideResult.wetDensityGcc != null,
                            colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("inside_wet_apply_btn")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Apply Inside Wet Density", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SiteWetDensityCalculatorPanel(
    project: FdtProject?,
    initialLayer: String = FdtCalculations.DEFAULT_SOIL_TYPES.first(),
    initialMdd: String = "",
    initialWetDensity: String = "",
    initialMoisture: String = "",
    initialStandard: FdtTestingStandard = FdtTestingStandard.ASTM,
    onApplyToSpot: ((wetDensity: Double, moisture: Double?, dryDensity: Double?, mdd: Double?, compaction: Double?, layer: String, result: FdtResult) -> Unit)? = null,
    onLogNewFdtFromCalc: ((wetDensity: Double, moisture: Double?, dryDensity: Double?, mdd: Double?, compaction: Double?, layer: String, result: FdtResult, thresholdPct: Double?, testMethod: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedStandard by remember(initialStandard) { mutableStateOf(initialStandard) }
    var selectedSoil by remember(initialLayer) { mutableStateOf(initialLayer) }

    // Synchronized state from separate Inside Wet Density panel
    var computedWetDensity by remember(initialWetDensity) {
        mutableStateOf(initialWetDensity.toDoubleOrNull())
    }
    var activeMethodLabel by remember(initialStandard) {
        mutableStateOf(initialStandard.defaultMethod)
    }

    var method by remember(initialWetDensity) {
        mutableStateOf(
            if (initialWetDensity.isNotBlank()) WetDensityMethod.DIRECT_WET else WetDensityMethod.SAND_CONE
        )
    }
    var useOvenWeightsMode by remember { mutableStateOf(false) }

    // Sand Cone / Core Cutter / Mass-Volume inputs
    var soilWetMassText by remember { mutableStateOf("") }
    var trayWeightText by remember { mutableStateOf("0") }
    var sandBeforeText by remember { mutableStateOf("") }
    var sandAfterText by remember { mutableStateOf("") }
    var sandInConeText by remember { mutableStateOf("1350") }
    var sandBulkDensityText by remember { mutableStateOf("1.42") }
    var cutterPlusWetText by remember { mutableStateOf("") }
    var emptyCutterText by remember { mutableStateOf("") }
    var cutterVolText by remember { mutableStateOf("1000") }
    var holeVolumeText by remember { mutableStateOf("") }
    var directWetText by remember(initialWetDensity) { mutableStateOf(initialWetDensity) }

    // Moisture inputs
    var directMoistText by remember(initialMoisture) { mutableStateOf(initialMoisture) }
    var ovenWetPlusTinText by remember { mutableStateOf("") }
    var ovenDryPlusTinText by remember { mutableStateOf("") }
    var tinWeightText by remember { mutableStateOf("0") }

    // Lab Proctor & Acceptance Criteria
    var mddText by remember(initialMdd) { mutableStateOf(initialMdd.ifBlank { "2.16" }) }
    var omcText by remember { mutableStateOf("") }
    var thresholdText by remember(project?.id, selectedSoil) {
        mutableStateOf(
            (FdtCalculations.resolveAcceptanceThreshold(project, selectedSoil) ?: 95.0).toString()
        )
    }

    val insideCalc = when (method) {
        WetDensityMethod.SAND_CONE -> FdtCalculations.calculateInsideWetDensitySandReplacement(
            wetSoilPlusTrayGrams = soilWetMassText.toDoubleOrNull(),
            trayGrams = trayWeightText.toDoubleOrNull() ?: 0.0,
            sandBeforeGrams = sandBeforeText.toDoubleOrNull(),
            sandAfterGrams = sandAfterText.toDoubleOrNull(),
            sandInConeGrams = sandInConeText.toDoubleOrNull(),
            sandBulkDensityGcc = sandBulkDensityText.toDoubleOrNull()
        )
        WetDensityMethod.CORE_CUTTER -> FdtCalculations.calculateInsideWetDensityCoreCutter(
            cutterPlusWetSoilGrams = cutterPlusWetText.toDoubleOrNull(),
            emptyCutterGrams = emptyCutterText.toDoubleOrNull(),
            cutterVolumeCc = cutterVolText.toDoubleOrNull()
        )
        WetDensityMethod.MASS_VOLUME -> {
            val wet = FdtCalculations.calculateWetDensityFromMassVolume(
                wetMassGrams = soilWetMassText.toDoubleOrNull(),
                holeVolumeCc = holeVolumeText.toDoubleOrNull()
            )
            FdtCalculations.InsideWetDensityResult(
                netWetSoilGrams = soilWetMassText.toDoubleOrNull(),
                sandInHoleGrams = null,
                holeVolumeCc = holeVolumeText.toDoubleOrNull(),
                wetDensityGcc = wet
            )
        }
        WetDensityMethod.DIRECT_WET -> FdtCalculations.InsideWetDensityResult(
            netWetSoilGrams = null,
            sandInHoleGrams = null,
            holeVolumeCc = null,
            wetDensityGcc = directWetText.toDoubleOrNull()
        )
    }

    val resolvedWetDensity = insideCalc.wetDensityGcc ?: computedWetDensity
    val resolvedMoisture = if (useOvenWeightsMode) {
        FdtCalculations.calculateMoistureFromTinWeights(
            wetPlusTinGrams = ovenWetPlusTinText.toDoubleOrNull(),
            dryPlusTinGrams = ovenDryPlusTinText.toDoubleOrNull(),
            tinWeightGrams = tinWeightText.toDoubleOrNull() ?: 0.0
        )
    } else {
        directMoistText.toDoubleOrNull()
    }

    val resolvedMdd = mddText.toDoubleOrNull()
    val resolvedOmc = omcText.toDoubleOrNull()
    val resolvedThreshold = thresholdText.toDoubleOrNull()

    val calc = FdtCalculations.evaluateSiteFdtFromWetDensity(
        wetDensity = resolvedWetDensity,
        moistureContentPct = resolvedMoisture,
        mdd = resolvedMdd,
        acceptanceThresholdPct = resolvedThreshold
    )

    val moistureDeviation = if (calc.moistureContentPct != null && resolvedOmc != null) {
        calc.moistureContentPct - resolvedOmc
    } else null

    val resultContainerColor = when (calc.result) {
        FdtResult.PASS -> PassGreenContainer
        FdtResult.FAIL -> FailRedContainer
        else -> PendingOrangeContainer.copy(alpha = 0.65f)
    }
    val resultAccentColor = when (calc.result) {
        FdtResult.PASS -> PassGreen
        FdtResult.FAIL -> FailRed
        else -> PendingOrange
    }

    Column(
        modifier = modifier.testTag("site_wet_density_calc_panel"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // SEPARATE PANEL 1: Inside (In-Situ) Wet Density Calculation
        SectionCard(
            title = "Panel 1: Inside (In-Situ) Wet Density Calculation",
            subtitle = "Calculate Field Wet Density from excavated soil mass & hole volume (${selectedStandard.code})",
            modifier = Modifier.testTag("inside_wet_density_panel"),
            action = {
                Icon(
                    imageVector = Icons.Default.Scale,
                    contentDescription = "Inside Wet Density Calculator",
                    tint = Navy800
                )
            }
        ) {
            Text(
                text = "Testing Standard",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedStandard == FdtTestingStandard.ASTM,
                    onClick = {
                        selectedStandard = FdtTestingStandard.ASTM
                        activeMethodLabel = if (method == WetDensityMethod.CORE_CUTTER) {
                            "Core Cutter (ASTM D2937)"
                        } else {
                            FdtTestingStandard.ASTM.defaultMethod
                        }
                    },
                    label = { Text("ASTM") },
                    modifier = Modifier.testTag("inside_wet_std_astm")
                )
                FilterChip(
                    selected = selectedStandard == FdtTestingStandard.BS_EN,
                    onClick = {
                        selectedStandard = FdtTestingStandard.BS_EN
                        activeMethodLabel = FdtTestingStandard.BS_EN.code
                    },
                    label = { Text("BSEN") },
                    modifier = Modifier.testTag("inside_wet_std_bsen")
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Inside Wet Density Method",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WetDensityMethod.entries.forEach { m ->
                    FilterChip(
                        selected = method == m,
                        onClick = {
                            method = m
                            activeMethodLabel = selectedStandard.code
                        },
                        label = { Text(m.label) },
                        modifier = Modifier.testTag(m.tag)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            when (method) {
                WetDensityMethod.SAND_CONE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = soilWetMassText,
                                onValueChange = { soilWetMassText = it },
                                label = { Text("Excavated Wet Soil (g)") },
                                placeholder = { Text("e.g., 3850") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.25f)
                                    .testTag("calc_wet_mass_input")
                            )
                            OutlinedTextField(
                                value = trayWeightText,
                                onValueChange = { trayWeightText = it },
                                label = { Text("Tray (g)") },
                                placeholder = { Text("0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(0.75f)
                                    .testTag("calc_tray_mass_input")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = sandBeforeText,
                                onValueChange = { sandBeforeText = it },
                                label = { Text("Sand + Cyl Before (g)") },
                                placeholder = { Text("e.g., 6500") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_sand_before_input")
                            )
                            OutlinedTextField(
                                value = sandAfterText,
                                onValueChange = { sandAfterText = it },
                                label = { Text("Sand + Cyl After (g)") },
                                placeholder = { Text("e.g., 2720") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_sand_after_input")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = sandInConeText,
                                onValueChange = { sandInConeText = it },
                                label = { Text("Sand in Cone (g)") },
                                placeholder = { Text("1350") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_sand_cone_input")
                            )
                            OutlinedTextField(
                                value = sandBulkDensityText,
                                onValueChange = { sandBulkDensityText = it },
                                label = { Text("Sand Bulk Density (g/cc)") },
                                placeholder = { Text("1.42") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_sand_density_input")
                            )
                        }
                    }
                }

                WetDensityMethod.CORE_CUTTER -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = cutterPlusWetText,
                                onValueChange = { cutterPlusWetText = it },
                                label = { Text("Cutter + Wet Soil (g)") },
                                placeholder = { Text("e.g., 3180") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_cutter_wet_input")
                            )
                            OutlinedTextField(
                                value = emptyCutterText,
                                onValueChange = { emptyCutterText = it },
                                label = { Text("Empty Cutter (g)") },
                                placeholder = { Text("e.g., 980") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calc_cutter_empty_input")
                            )
                        }
                        OutlinedTextField(
                            value = cutterVolText,
                            onValueChange = { cutterVolText = it },
                            label = { Text("Cutter Volume (cm³)") },
                            placeholder = { Text("1000") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calc_cutter_vol_input")
                        )
                    }
                }

                WetDensityMethod.MASS_VOLUME -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = soilWetMassText,
                            onValueChange = { soilWetMassText = it },
                            label = { Text("Wet Soil Mass (g)") },
                            placeholder = { Text("e.g., 3850") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_wet_mass_input")
                        )
                        OutlinedTextField(
                            value = holeVolumeText,
                            onValueChange = { holeVolumeText = it },
                            label = { Text("Hole Volume (cm³)") },
                            placeholder = { Text("e.g., 1710") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_hole_vol_input")
                        )
                    }
                }

                WetDensityMethod.DIRECT_WET -> {
                    OutlinedTextField(
                        value = directWetText,
                        onValueChange = {
                            directWetText = it
                            computedWetDensity = it.toDoubleOrNull()
                        },
                        label = { Text("Field Wet Density (g/cc)") },
                        placeholder = { Text("e.g., 2.250") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calc_direct_wet_input")
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                color = PrimaryBlueContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inside_wet_density_result_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Inside Wet Density (${selectedStandard.code})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Navy800
                        )
                        Text(
                            text = resolvedWetDensity?.let { "${FdtCalculations.formatNumber(it, 3)} g/cc" } ?: "-",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = PrimaryBlue
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Net Soil: ${insideCalc.netWetSoilGrams?.let { "${FdtCalculations.formatNumber(it, 1)} g" } ?: "-"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (insideCalc.sandInHoleGrams != null) {
                            Text(
                                text = "Sand in Hole: ${FdtCalculations.formatNumber(insideCalc.sandInHoleGrams, 1)} g",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "Hole Vol: ${insideCalc.holeVolumeCc?.let { "${FdtCalculations.formatNumber(it, 1)} cm³" } ?: "-"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // SEPARATE PANEL 2: Moisture, Dry Density & Compaction % Compliance
        SectionCard(
            title = "Panel 2: Dry Density, Moisture & Compaction %",
            subtitle = "Convert Inside Wet Density with Moisture & Lab MDD (${selectedStandard.code})",
            action = {
                Icon(
                    imageVector = Icons.Default.Calculate,
                    contentDescription = "Dry Density & Compaction Calculator",
                    tint = Navy800
                )
            }
        ) {
            OutlinedTextField(
                value = selectedSoil,
                onValueChange = { v ->
                    selectedSoil = v
                    val t = FdtCalculations.resolveAcceptanceThreshold(project, v)
                    if (t != null) thresholdText = t.toString()
                },
                label = { Text("Soil Type (Manual Entry)") },
                placeholder = { Text("Enter soil type manually") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_soil_type_input")
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Moisture Content",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !useOvenWeightsMode,
                    onClick = { useOvenWeightsMode = false },
                    label = { Text("Direct Moisture %") },
                    modifier = Modifier.testTag("calc_mode_direct_moist")
                )
                FilterChip(
                    selected = useOvenWeightsMode,
                    onClick = { useOvenWeightsMode = true },
                    label = { Text("Oven / Tin Weights") },
                    modifier = Modifier.testTag("calc_mode_oven_weights")
                )
            }

            Spacer(Modifier.height(6.dp))
            if (!useOvenWeightsMode) {
                OutlinedTextField(
                    value = directMoistText,
                    onValueChange = { directMoistText = it },
                    label = { Text("Field Moisture Content (%)") },
                    placeholder = { Text("e.g., 7.2") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_direct_moist_input")
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ovenWetPlusTinText,
                            onValueChange = { ovenWetPlusTinText = it },
                            label = { Text("Wet Soil + Tin (g)") },
                            placeholder = { Text("e.g., 214.4") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_oven_wet_input")
                        )
                        OutlinedTextField(
                            value = ovenDryPlusTinText,
                            onValueChange = { ovenDryPlusTinText = it },
                            label = { Text("Dry Soil + Tin (g)") },
                            placeholder = { Text("e.g., 200.0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_oven_dry_input")
                        )
                    }
                    OutlinedTextField(
                        value = tinWeightText,
                        onValueChange = { tinWeightText = it },
                        label = { Text("Tin Weight (g) — 0 if net soil weights") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calc_oven_tin_input")
                    )
                }
                if (resolvedMoisture != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Computed Moisture Content = ${FdtCalculations.formatNumber(resolvedMoisture, 1)}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = Navy800,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Lab Proctor & Acceptance Criteria",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = mddText,
                    onValueChange = { mddText = it },
                    label = { Text("Lab MDD (g/cc)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calc_mdd_input")
                )
                OutlinedTextField(
                    value = omcText,
                    onValueChange = { omcText = it },
                    label = { Text("Lab OMC (%)") },
                    placeholder = { Text("Optional") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calc_omc_input")
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = thresholdText,
                onValueChange = { thresholdText = it },
                label = { Text("Configured Acceptance Criteria (%)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_threshold_input")
            )

            Spacer(Modifier.height(12.dp))

            // Live Computed FDT Outcome Panel
            Surface(
                color = resultContainerColor,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, resultAccentColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_result_summary_box")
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
                        Text(
                            text = "Calculated Site FDT Result (${selectedStandard.code})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        ResultBadge(calc.result)
                    }
                    HorizontalDivider(color = resultAccentColor.copy(alpha = 0.25f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Wet Density", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = calc.wetDensity?.let { "${FdtCalculations.formatNumber(it, 3)} g/cc" } ?: "-",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column {
                            Text("Moisture", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = calc.moistureContentPct?.let { "${FdtCalculations.formatNumber(it, 1)}%" } ?: "-",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column {
                            Text("Dry Density", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = calc.fieldDryDensity?.let { "${FdtCalculations.formatNumber(it, 3)} g/cc" } ?: "-",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Navy800
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Compaction", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = FdtCalculations.formatPercent(calc.compactionPct),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = resultAccentColor
                            )
                        }
                    }
                    if (moistureDeviation != null) {
                        val mSign = if (moistureDeviation >= 0) "+" else ""
                        Text(
                            text = "Moisture vs OMC: $mSign${String.format(Locale.US, "%.1f%%", moistureDeviation)} (Lab OMC ${FdtCalculations.formatNumber(resolvedOmc, 1)}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (calc.marginPct != null && calc.thresholdPct != null) {
                        val sign = if (calc.marginPct >= 0) "+" else ""
                        val direction = if (calc.marginPct >= 0) "above" else "below"
                        Text(
                            text = "$sign${String.format(Locale.US, "%.1f%%", calc.marginPct)} $direction ${String.format(Locale.US, "%.1f%%", calc.thresholdPct)} required minimum ($selectedSoil)",
                            style = MaterialTheme.typography.labelMedium,
                            color = resultAccentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (!calc.validationWarning.isNullOrBlank()) {
                        Text(
                            text = "Engineering Check: ${calc.validationWarning}",
                            style = MaterialTheme.typography.bodySmall,
                            color = FailRed
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        directWetText = ""
                        soilWetMassText = ""
                        trayWeightText = "0"
                        sandBeforeText = ""
                        sandAfterText = ""
                        cutterPlusWetText = ""
                        emptyCutterText = ""
                        holeVolumeText = ""
                        computedWetDensity = null
                        directMoistText = ""
                        ovenWetPlusTinText = ""
                        ovenDryPlusTinText = ""
                        tinWeightText = "0"
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("wet_calc_reset_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset calculator", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }

                if (onApplyToSpot != null) {
                    Button(
                        onClick = {
                            val wet = calc.wetDensity ?: return@Button
                            onApplyToSpot(
                                wet,
                                calc.moistureContentPct,
                                calc.fieldDryDensity,
                                resolvedMdd,
                                calc.compactionPct,
                                selectedSoil,
                                calc.result
                            )
                        },
                        enabled = calc.wetDensity != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Navy800, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wet_calc_apply_spot_btn")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply to Spot")
                    }
                }

                if (onLogNewFdtFromCalc != null) {
                    Button(
                        onClick = {
                            val wet = calc.wetDensity ?: return@Button
                            onLogNewFdtFromCalc(
                                wet,
                                calc.moistureContentPct,
                                calc.fieldDryDensity,
                                resolvedMdd,
                                calc.compactionPct,
                                selectedSoil,
                                calc.result,
                                resolvedThreshold,
                                activeMethodLabel
                            )
                        },
                        enabled = calc.wetDensity != null,
                        colors = ButtonDefaults.buttonColors(containerColor = PassGreen, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("wet_calc_log_fdt_btn")
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Raise FDT")
                    }
                }
            }
        }
    }
}
