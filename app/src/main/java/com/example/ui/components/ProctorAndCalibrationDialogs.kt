package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ProctorPreset
import com.example.data.SandConeCalibration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class CalibrationExpiryStatus(val label: String) {
    VALID("Valid"),
    EXPIRING_SOON("Expiring Soon"),
    EXPIRED("Expired")
}

fun evaluateCalibrationExpiry(expiryDate: String): CalibrationExpiryStatus {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val parsed = runCatching { fmt.parse(expiryDate.trim()) }.getOrNull() ?: return CalibrationExpiryStatus.VALID
    val todayStart = runCatching { fmt.parse(fmt.format(Date())) }.getOrNull() ?: Date()
    val diffDays = ((parsed.time - todayStart.time) / 86_400_000L)
    return when {
        diffDays < 0 -> CalibrationExpiryStatus.EXPIRED
        diffDays <= 7 -> CalibrationExpiryStatus.EXPIRING_SOON
        else -> CalibrationExpiryStatus.VALID
    }
}

@Composable
fun ProctorPresetsDialog(
    presets: List<ProctorPreset>,
    layerSuggestions: List<String>,
    onDismiss: () -> Unit,
    onSavePreset: (ProctorPreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onApplyPreset: ((ProctorPreset) -> Unit)? = null
) {
    var showAdd by remember { mutableStateOf(presets.isEmpty()) }
    var name by remember { mutableStateOf("") }
    var layer by remember { mutableStateOf(layerSuggestions.firstOrNull().orEmpty()) }
    var mddText by remember { mutableStateOf("") }
    var omcText by remember { mutableStateOf("") }
    var minCompText by remember { mutableStateOf("95.0") }
    var labRef by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Science, contentDescription = null) },
        title = { Text("Proctor MDD / OMC Presets") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Save reusable lab Proctor curves to auto-fill MDD, OMC, Layer, and minimum compaction on new FDT entries.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (presets.isEmpty()) {
                    Text(
                        "No presets saved yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    presets.forEach { preset ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            preset.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            buildString {
                                                append("MDD ${String.format(Locale.US, "%.3f", preset.mdd)}")
                                                append(" • OMC ${String.format(Locale.US, "%.1f", preset.omc)}%")
                                                preset.minCompactionPct?.let { append(" • Min ${String.format(Locale.US, "%.1f", it)}%") }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (preset.materialLayer.isNotBlank() || preset.labRef.isNotBlank()) {
                                            Text(
                                                listOf(preset.materialLayer, preset.labRef).filter { it.isNotBlank() }.joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeletePreset(preset.id) },
                                        modifier = Modifier.testTag("delete_proctor_preset_${preset.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete preset",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                if (onApplyPreset != null) {
                                    Button(
                                        onClick = {
                                            onApplyPreset(preset)
                                            onDismiss()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("apply_proctor_preset_${preset.id}")
                                    ) {
                                        Text("Apply to FDT Entry")
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                if (!showAdd) {
                    OutlinedButton(
                        onClick = { showAdd = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("proctor_show_add_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add New Proctor Preset")
                    }
                } else {
                    Text(
                        "New Preset",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; formError = null },
                        label = { Text("Preset Name (e.g. Subbase Pit A)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("proctor_name_input")
                    )
                    OutlinedTextField(
                        value = layer,
                        onValueChange = { layer = it },
                        label = { Text("Material / Layer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("proctor_layer_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = mddText,
                            onValueChange = { mddText = it; formError = null },
                            label = { Text("MDD (g/cc)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("proctor_mdd_input")
                        )
                        OutlinedTextField(
                            value = omcText,
                            onValueChange = { omcText = it; formError = null },
                            label = { Text("OMC (%)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("proctor_omc_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minCompText,
                            onValueChange = { minCompText = it },
                            label = { Text("Min % Spec") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("proctor_spec_input")
                        )
                        OutlinedTextField(
                            value = labRef,
                            onValueChange = { labRef = it },
                            label = { Text("Lab Report Ref") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("proctor_lab_ref_input")
                        )
                    }
                    if (formError != null) {
                        Text(formError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            val mdd = mddText.trim().toDoubleOrNull()
                            val omc = omcText.trim().toDoubleOrNull()
                            when {
                                name.isBlank() -> formError = "Enter a preset name."
                                mdd == null || mdd <= 0.0 -> formError = "Enter a valid positive MDD."
                                omc == null || omc < 0.0 -> formError = "Enter a valid OMC %."
                                else -> {
                                    onSavePreset(
                                        ProctorPreset(
                                            id = UUID.randomUUID().toString(),
                                            name = name.trim(),
                                            materialLayer = layer.trim(),
                                            mdd = mdd,
                                            omc = omc,
                                            minCompactionPct = minCompText.trim().toDoubleOrNull(),
                                            labRef = labRef.trim()
                                        )
                                    )
                                    name = ""
                                    mddText = ""
                                    omcText = ""
                                    labRef = ""
                                    showAdd = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("proctor_save_button")
                    ) {
                        Text("Save Preset")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun SandConeCalibrationDialog(
    calibrations: List<SandConeCalibration>,
    onDismiss: () -> Unit,
    onSave: (SandConeCalibration) -> Unit,
    onDelete: (String) -> Unit
) {
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var showAdd by remember { mutableStateOf(calibrations.isEmpty()) }
    var apparatusId by remember { mutableStateOf("") }
    var bulkDensityText by remember { mutableStateOf("") }
    var coneSandText by remember { mutableStateOf("") }
    var calibratedDate by remember { mutableStateOf(todayStr) }
    var expiryDate by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Speed, contentDescription = null) },
        title = { Text("Sand Cone Calibration Log") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Track Ottawa sand bulk density (g/cc), cone factor (g), and calibration expiry dates with automatic alerts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (calibrations.isEmpty()) {
                    Text(
                        "No Sand Cone calibrations recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    calibrations.forEach { cal ->
                        val status = evaluateCalibrationExpiry(cal.expiryDate)
                        val badgeColor = when (status) {
                            CalibrationExpiryStatus.EXPIRED -> MaterialTheme.colorScheme.errorContainer
                            CalibrationExpiryStatus.EXPIRING_SOON -> MaterialTheme.colorScheme.tertiaryContainer
                            CalibrationExpiryStatus.VALID -> MaterialTheme.colorScheme.primaryContainer
                        }
                        val badgeInk = when (status) {
                            CalibrationExpiryStatus.EXPIRED -> MaterialTheme.colorScheme.onErrorContainer
                            CalibrationExpiryStatus.EXPIRING_SOON -> MaterialTheme.colorScheme.onTertiaryContainer
                            CalibrationExpiryStatus.VALID -> MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            cal.apparatusId,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Surface(
                                            color = badgeColor,
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                if (status != CalibrationExpiryStatus.VALID) {
                                                    Icon(
                                                        Icons.Default.Warning,
                                                        contentDescription = null,
                                                        tint = badgeInk,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                                Text(
                                                    status.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = badgeInk,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        "Bulk Density: ${String.format(Locale.US, "%.3f", cal.sandBulkDensityGcc)} g/cc • Cone Sand: ${String.format(Locale.US, "%.1f", cal.coneSandGrams)} g",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "Calibrated: ${cal.calibratedDate.ifBlank { "-" }} • Expires: ${cal.expiryDate.ifBlank { "-" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (cal.notes.isNotBlank()) {
                                        Text(cal.notes, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                IconButton(
                                    onClick = { onDelete(cal.id) },
                                    modifier = Modifier.testTag("delete_calibration_${cal.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete calibration",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                if (!showAdd) {
                    OutlinedButton(
                        onClick = { showAdd = true },
                        modifier = Modifier.fillMaxWidth().testTag("calibration_show_add_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Calibration Record")
                    }
                } else {
                    OutlinedTextField(
                        value = apparatusId,
                        onValueChange = { apparatusId = it; formError = null },
                        label = { Text("Apparatus / Cone ID (e.g. SC-01)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("calibration_id_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bulkDensityText,
                            onValueChange = { bulkDensityText = it; formError = null },
                            label = { Text("Bulk (g/cc)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("calibration_bulk_input")
                        )
                        OutlinedTextField(
                            value = coneSandText,
                            onValueChange = { coneSandText = it; formError = null },
                            label = { Text("Cone (g)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("calibration_cone_input")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = calibratedDate,
                            onValueChange = { calibratedDate = it },
                            label = { Text("Cal. yyyy-MM-dd") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("calibration_date_input")
                        )
                        OutlinedTextField(
                            value = expiryDate,
                            onValueChange = { expiryDate = it; formError = null },
                            label = { Text("Exp. yyyy-MM-dd") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("calibration_expiry_input")
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Sand Batch") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("calibration_notes_input")
                    )
                    if (formError != null) {
                        Text(formError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            val bulk = bulkDensityText.trim().toDoubleOrNull()
                            val cone = coneSandText.trim().toDoubleOrNull()
                            when {
                                apparatusId.isBlank() -> formError = "Enter an Apparatus / Cone ID."
                                bulk == null || bulk <= 0.0 -> formError = "Enter a valid bulk density (g/cc)."
                                cone == null || cone <= 0.0 -> formError = "Enter a valid cone sand weight (g)."
                                expiryDate.isBlank() -> formError = "Enter an expiry date (yyyy-MM-dd)."
                                else -> {
                                    onSave(
                                        SandConeCalibration(
                                            id = UUID.randomUUID().toString(),
                                            apparatusId = apparatusId.trim(),
                                            sandBulkDensityGcc = bulk,
                                            coneSandGrams = cone,
                                            calibratedDate = calibratedDate.trim().ifBlank { todayStr },
                                            expiryDate = expiryDate.trim(),
                                            notes = notes.trim()
                                        )
                                    )
                                    apparatusId = ""
                                    bulkDensityText = ""
                                    coneSandText = ""
                                    expiryDate = ""
                                    notes = ""
                                    showAdd = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("calibration_save_button")
                    ) {
                        Text("Save Calibration")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
