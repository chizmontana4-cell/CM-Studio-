package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BuiltInVocalPresets
import com.example.data.model.SavedVocalPreset
import com.example.data.model.VocalFxChain
import com.example.data.model.VocalTrack
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.ElectricAmberSoft
import com.example.ui.theme.PlayGreen
import com.example.ui.theme.RecordRed
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VocalFxRackSection(
    track: VocalTrack,
    savedPresets: List<SavedVocalPreset>,
    onUpdateFx: (VocalFxChain, String) -> Unit,
    onSavePreset: (String, VocalFxChain) -> Unit
) {
    val fx = track.fx
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var expandAdvanced by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Preset bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(16.dp))
                Text(
                    text = "VOCAL CHAIN • ${track.activePresetName.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold)
                )
            }
            Surface(
                onClick = { showSavePresetDialog = true },
                shape = RoundedCornerShape(8.dp),
                color = StudioElevated,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(0.75.dp, StudioTeal.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .testTag("save_vocal_preset_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Save Vocal Preset", tint = StudioTeal, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save Preset", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal))
                }
            }
        }

        // Built-in + Custom Presets Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (BuiltInVocalPresets.ALL + savedPresets).forEach { preset ->
                val active = track.activePresetName == preset.name
                Surface(
                    onClick = { onUpdateFx(preset.fx, preset.name) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) ElectricAmberSoft else StudioPanel,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(
                            width = if (active) 1.5.dp else 0.75.dp,
                            color = if (active) ElectricAmber else StudioBorder,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .testTag("vocal_preset_${preset.name.lowercase().replace(' ', '_')}")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (active) ElectricAmber else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = preset.genreTag,
                            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp)
                        )
                    }
                }
            }
        }

        // High-Pass & 4-Band Parametric EQ
        VocalModuleCard(title = "HIGH-PASS & 4-BAND PARAMETRIC EQ", accent = StudioTeal) {
            VocalSliderRow("HPF", fx.highPassHz, 40f..250f, "${fx.highPassHz.toInt()} Hz", StudioTeal) {
                onUpdateFx(fx.copy(highPassHz = it), "Custom")
            }
            VocalSliderRow("Low", fx.eqLowDb, -12f..12f, formatDb(fx.eqLowDb), StudioTeal) {
                onUpdateFx(fx.copy(eqLowDb = it), "Custom")
            }
            VocalSliderRow("Mid", fx.eqMidDb, -12f..12f, formatDb(fx.eqMidDb), StudioTeal) {
                onUpdateFx(fx.copy(eqMidDb = it), "Custom")
            }
            VocalSliderRow("3.5k", fx.eqPresenceDb, -12f..12f, formatDb(fx.eqPresenceDb), ElectricAmber) {
                onUpdateFx(fx.copy(eqPresenceDb = it), "Custom")
            }
            VocalSliderRow("Air", fx.eqHighDb, -12f..12f, formatDb(fx.eqHighDb), ElectricAmber) {
                onUpdateFx(fx.copy(eqHighDb = it), "Custom")
            }
        }

        // Compressor
        VocalToggleModuleCard(
            title = "COMPRESSOR",
            enabled = fx.compEnabled,
            accent = PlayGreen,
            onToggle = { onUpdateFx(fx.copy(compEnabled = it), "Custom") }
        ) {
            VocalSliderRow("Thresh", fx.compThresholdDb, -36f..0f, "${fx.compThresholdDb.toInt()} dB", PlayGreen) {
                onUpdateFx(fx.copy(compThresholdDb = it), "Custom")
            }
            VocalSliderRow("Ratio", fx.compRatio, 1.2f..10f, "${"%.1f".format(fx.compRatio)}:1", PlayGreen) {
                onUpdateFx(fx.copy(compRatio = it), "Custom")
            }
            VocalSliderRow("Makeup", fx.compMakeupDb, 0f..12f, "+${"%.1f".format(fx.compMakeupDb)} dB", PlayGreen) {
                onUpdateFx(fx.copy(compMakeupDb = it), "Custom")
            }
        }

        // De-Esser & Cleanup (Noise Reduction + Gate)
        VocalToggleModuleCard(
            title = "DE-ESSER",
            enabled = fx.deEsserEnabled,
            accent = Color(0xFF38BDF8),
            onToggle = { onUpdateFx(fx.copy(deEsserEnabled = it), "Custom") }
        ) {
            VocalSliderRow("Amount", fx.deEsserAmount, 0f..1f, "${(fx.deEsserAmount * 100).toInt()}%", Color(0xFF38BDF8)) {
                onUpdateFx(fx.copy(deEsserAmount = it), "Custom")
            }
        }

        VocalToggleModuleCard(
            title = "NOISE REDUCTION",
            enabled = fx.noiseReductionEnabled,
            accent = StudioTeal,
            onToggle = { onUpdateFx(fx.copy(noiseReductionEnabled = it), "Custom") }
        ) {
            VocalSliderRow("Reduce", fx.noiseReductionAmount, 0f..1f, "${(fx.noiseReductionAmount * 100).toInt()}%", StudioTeal) {
                onUpdateFx(fx.copy(noiseReductionAmount = it), "Custom")
            }
        }

        VocalToggleModuleCard(
            title = "NOISE GATE",
            enabled = fx.gateEnabled,
            accent = StudioTeal,
            onToggle = { onUpdateFx(fx.copy(gateEnabled = it), "Custom") }
        ) {
            VocalSliderRow("Thresh", fx.gateThresholdDb, -60f..-15f, "${fx.gateThresholdDb.toInt()} dB", StudioTeal) {
                onUpdateFx(fx.copy(gateThresholdDb = it), "Custom")
            }
        }

        // Space: Reverb & Delay
        VocalToggleModuleCard(
            title = "STEREO REVERB",
            enabled = fx.reverbEnabled,
            accent = Color(0xFFA855F7),
            onToggle = { onUpdateFx(fx.copy(reverbEnabled = it), "Custom") }
        ) {
            VocalSliderRow("Mix", fx.reverbMix, 0f..1f, "${(fx.reverbMix * 100).toInt()}%", Color(0xFFA855F7)) {
                onUpdateFx(fx.copy(reverbMix = it), "Custom")
            }
            VocalSliderRow("Decay", fx.reverbDecay, 0f..1f, "${(fx.reverbDecay * 100).toInt()}%", Color(0xFFA855F7)) {
                onUpdateFx(fx.copy(reverbDecay = it), "Custom")
            }
        }

        VocalToggleModuleCard(
            title = "ECHO / DELAY",
            enabled = fx.delayEnabled,
            accent = ElectricAmber,
            onToggle = { onUpdateFx(fx.copy(delayEnabled = it), "Custom") }
        ) {
            VocalSliderRow("Mix", fx.delayMix, 0f..0.8f, "${(fx.delayMix * 100).toInt()}%", ElectricAmber) {
                onUpdateFx(fx.copy(delayMix = it), "Custom")
            }
            VocalSliderRow("Time", fx.delayTimeMs.toFloat(), 90f..600f, "${fx.delayTimeMs} ms", ElectricAmber) {
                onUpdateFx(fx.copy(delayTimeMs = it.toInt()), "Custom")
            }
        }

        // Expand/collapse advanced color, width, pitch correction, limiter modules
        Surface(
            onClick = { expandAdvanced = !expandAdvanced },
            shape = RoundedCornerShape(8.dp),
            color = StudioPanel,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .border(0.75.dp, StudioBorder, RoundedCornerShape(8.dp))
                .testTag("toggle_advanced_vocal_fx")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "SATURATION, DOUBLER, WIDTH, PITCH & LIMITER",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = if (expandAdvanced) "Hide" else "Show",
                    style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold)
                )
            }
        }

        if (expandAdvanced) {
            VocalToggleModuleCard(
                title = "ANALOG SATURATION",
                enabled = fx.saturationEnabled,
                accent = RecordRed,
                onToggle = { onUpdateFx(fx.copy(saturationEnabled = it), "Custom") }
            ) {
                VocalSliderRow("Drive", fx.saturationDrive, 0f..1f, "${(fx.saturationDrive * 100).toInt()}%", RecordRed) {
                    onUpdateFx(fx.copy(saturationDrive = it), "Custom")
                }
            }

            VocalToggleModuleCard(
                title = "VOCAL DOUBLER",
                enabled = fx.doublerEnabled,
                accent = StudioTeal,
                onToggle = { onUpdateFx(fx.copy(doublerEnabled = it), "Custom") }
            ) {
                VocalSliderRow("Mix", fx.doublerMix, 0f..1f, "${(fx.doublerMix * 100).toInt()}%", StudioTeal) {
                    onUpdateFx(fx.copy(doublerMix = it), "Custom")
                }
            }

            VocalModuleCard(title = "STEREO WIDENER", accent = Color(0xFF38BDF8)) {
                VocalSliderRow("Width", fx.stereoWidth, 0f..1.8f, "${(fx.stereoWidth * 100).toInt()}%", Color(0xFF38BDF8)) {
                    onUpdateFx(fx.copy(stereoWidth = it), "Custom")
                }
            }

            // Opt-in Pitch Correction (OFF by default — explicit user toggle)
            VocalToggleModuleCard(
                title = "PITCH CORRECTION (OPT-IN • OFF BY DEFAULT)",
                enabled = fx.pitchCorrectionEnabled,
                accent = ElectricAmber,
                onToggle = { onUpdateFx(fx.copy(pitchCorrectionEnabled = it), "Custom") }
            ) {
                Text(
                    text = "Subtle tuning keeps your natural tone intact. Adjust carefully to taste.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                )
                Spacer(Modifier.height(2.dp))
                VocalSliderRow("Strength", fx.pitchCorrectionStrength, 0f..1f, "${(fx.pitchCorrectionStrength * 100).toInt()}%", ElectricAmber) {
                    onUpdateFx(fx.copy(pitchCorrectionStrength = it), "Custom")
                }
            }

            VocalToggleModuleCard(
                title = "PEAK LIMITER",
                enabled = fx.limiterEnabled,
                accent = PlayGreen,
                onToggle = { onUpdateFx(fx.copy(limiterEnabled = it), "Custom") }
            ) {
                VocalSliderRow("Ceiling", fx.limiterCeilingDb, -6f..0f, "${"%.1f".format(fx.limiterCeilingDb)} dB", PlayGreen) {
                    onUpdateFx(fx.copy(limiterCeilingDb = it), "Custom")
                }
            }
        }
    }

    if (showSavePresetDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = StudioPanel,
            title = { Text("Save Vocal Preset", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset name") },
                    placeholder = { Text("e.g. Warm Hook Lead") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricAmber,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSavePreset(presetName.ifBlank { "My Vocal Chain" }, fx)
                        showSavePresetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricAmber, contentColor = StudioObsidian)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VocalModuleCard(title: String, accent: Color, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioPanel)
            .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold))
        content()
    }
}

@Composable
private fun VocalToggleModuleCard(
    title: String,
    enabled: Boolean,
    accent: Color,
    onToggle: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioPanel)
            .border(0.75.dp, if (enabled) accent.copy(alpha = 0.7f) else StudioBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (enabled) accent else TextMuted,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = accent)
            )
        }
        if (enabled) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun VocalSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary), modifier = Modifier.width(52.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.weight(1f).height(26.dp)
        )
        Text(readout, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.width(58.dp))
    }
}

private fun formatDb(db: Float): String = if (db > 0.05f) "+${"%.1f".format(db)} dB" else "${"%.1f".format(db)} dB"
