package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.FieldWorkflowHelpers
import com.example.model.FdtResult
import com.example.model.FdtTestSpot
import com.example.ui.theme.FailRed
import com.example.ui.theme.PassGreen
import java.util.Locale
import java.util.UUID

private data class BulkSpotDraft(
    val id: String = UUID.randomUUID().toString().take(12),
    val chainage: String = "",
    val position: String = "CL",
    val wetDensity: String = "",
    val moisturePct: String = "",
    val dryDensityOverride: String = ""
)

/**
 * Rapid multi-spot bulk entry grid for road layers with auto +25m chainage increment
 * and zero-permission Android voice dictation for wet density and moisture readings.
 */
@Composable
fun MultiSpotBulkEntryDialog(
    initialSpots: List<FdtTestSpot>,
    mdd: Double?,
    threshold: Double?,
    positionOptions: List<String>,
    onDismiss: () -> Unit,
    onApplySpots: (List<FdtTestSpot>) -> Unit
) {
    val rows = remember {
        mutableStateListOf<BulkSpotDraft>().apply {
            val seed = initialSpots.ifEmpty { listOf(FdtTestSpot(spotChainage = "0+100", spotPosition = "CL")) }
            seed.forEach { s ->
                add(
                    BulkSpotDraft(
                        id = s.spotId,
                        chainage = s.spotChainage,
                        position = s.spotPosition.ifBlank { "CL" },
                        wetDensity = s.wetDensity?.let { String.format(Locale.US, "%.3f", it) }.orEmpty(),
                        moisturePct = s.moistureContentPct?.let { String.format(Locale.US, "%.1f", it) }.orEmpty(),
                        dryDensityOverride = s.fieldDryDensity?.let { String.format(Locale.US, "%.3f", it) }.orEmpty()
                    )
                )
            }
        }
    }

    var voiceTargetIndex by remember { mutableIntStateOf(-1) }
    var voiceStatus by remember { mutableStateOf<String?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && voiceTargetIndex in rows.indices) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()
            val parsed = FieldWorkflowHelpers.parseVoiceDensityReading(spoken)
            if (parsed.hasAnyValue) {
                val cur = rows[voiceTargetIndex]
                rows[voiceTargetIndex] = cur.copy(
                    wetDensity = parsed.wetDensity?.let { String.format(Locale.US, "%.3f", it) } ?: cur.wetDensity,
                    moisturePct = parsed.moistureContentPct?.let { String.format(Locale.US, "%.1f", it) } ?: cur.moisturePct,
                    dryDensityOverride = parsed.dryDensity?.let { String.format(Locale.US, "%.3f", it) } ?: cur.dryDensityOverride
                )
                voiceStatus = "Spot #${voiceTargetIndex + 1} updated from \"$spoken\""
            } else {
                voiceStatus = "Heard \"$spoken\" — try saying: wet 2.28 moisture 7.5"
            }
        }
        voiceTargetIndex = -1
    }

    fun launchVoiceForRow(idx: Int) {
        voiceTargetIndex = idx
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say wet density & moisture % (e.g. wet 2.28 moisture 7.5)")
            }
            voiceLauncher.launch(intent)
        }.onFailure {
            voiceStatus = "Voice input not available on this device."
        }
    }

    val cyclePos = remember(positionOptions) { positionOptions.ifEmpty { listOf("L", "CL", "R") } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Multi-Spot Bulk Entry Grid",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Fast road-layer entry • Tap mic to dictate readings",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val last = rows.lastOrNull()
                            val nextCh = if (last != null) {
                                FieldWorkflowHelpers.incrementChainage(last.chainage, 25.0)
                            } else {
                                "0+100"
                            }
                            val nextPosIdx = last?.let { cyclePos.indexOf(it.position) + 1 } ?: 0
                            rows.add(
                                BulkSpotDraft(
                                    chainage = nextCh,
                                    position = cyclePos[nextPosIdx.mod(cyclePos.size)]
                                )
                            )
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("bulk_add_row_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("+25m Row")
                    }
                }

                voiceStatus?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(rows, key = { _, r -> r.id }) { idx, row ->
                        val wet = row.wetDensity.toDoubleOrNull()
                        val moist = row.moisturePct.toDoubleOrNull()
                        val dry = if (wet != null && wet > 0 && moist != null && moist >= 0) {
                            wet / (1.0 + moist / 100.0)
                        } else {
                            row.dryDensityOverride.toDoubleOrNull()
                        }
                        val comp = if (dry != null && mdd != null && mdd > 0) (dry / mdd) * 100.0 else null
                        val status = when {
                            comp == null || threshold == null -> FdtResult.PENDING
                            comp >= threshold -> FdtResult.PASS
                            else -> FdtResult.FAIL
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "#${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedTextField(
                                        value = row.chainage,
                                        onValueChange = { rows[idx] = row.copy(chainage = it) },
                                        label = { Text("Chainage") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val curIdx = cyclePos.indexOf(row.position)
                                            rows[idx] = row.copy(position = cyclePos[(curIdx + 1).mod(cyclePos.size)])
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(row.position)
                                    }
                                    IconButton(
                                        onClick = { launchVoiceForRow(idx) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("bulk_voice_btn_$idx")
                                    ) {
                                        Icon(Icons.Default.Mic, contentDescription = "Dictate reading for spot ${idx + 1}")
                                    }
                                    if (rows.size > 1) {
                                        IconButton(
                                            onClick = { rows.removeAt(idx) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove spot ${idx + 1}")
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = row.wetDensity,
                                        onValueChange = { rows[idx] = row.copy(wetDensity = it) },
                                        label = { Text("Wet g/cc") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = row.moisturePct,
                                        onValueChange = { rows[idx] = row.copy(moisturePct = it) },
                                        label = { Text("Moist %") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        modifier = Modifier.width(78.dp)
                                    ) {
                                        Text(
                                            text = dry?.let { String.format(Locale.US, "%.3f", it) } ?: "-",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = comp?.let { String.format(Locale.US, "%.1f%%", it) } ?: status.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (status) {
                                                FdtResult.PASS -> PassGreen
                                                FdtResult.FAIL -> FailRed
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val built = rows.map { row ->
                                val wet = row.wetDensity.toDoubleOrNull()
                                val moist = row.moisturePct.toDoubleOrNull()
                                val dry = if (wet != null && wet > 0 && moist != null && moist >= 0) {
                                    wet / (1.0 + moist / 100.0)
                                } else {
                                    row.dryDensityOverride.toDoubleOrNull()
                                }
                                val comp = if (dry != null && mdd != null && mdd > 0) (dry / mdd) * 100.0 else null
                                val status = when {
                                    comp == null || threshold == null -> FdtResult.PENDING
                                    comp >= threshold -> FdtResult.PASS
                                    else -> FdtResult.FAIL
                                }
                                FdtTestSpot(
                                    spotId = row.id,
                                    spotChainage = row.chainage.trim(),
                                    spotPosition = row.position,
                                    wetDensity = wet,
                                    moistureContentPct = moist,
                                    fieldDryDensity = dry,
                                    compactionPct = comp,
                                    result = status.name
                                )
                            }
                            onApplySpots(built)
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("bulk_apply_spots_btn")
                    ) {
                        Text("Apply ${rows.size} Spot(s)")
                    }
                }
            }
        }
    }
}
