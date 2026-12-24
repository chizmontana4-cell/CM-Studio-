package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChannelFx
import com.example.data.model.DawProject
import com.example.data.model.MasterFx
import com.example.data.model.MasteringSettings
import com.example.data.model.VocalFxChain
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

private enum class EffectsRackTab(val label: String) {
    CHANNEL("Channel FX"),
    VOCAL("Vocal FX"),
    MASTER("Master FX")
}

@Composable
fun EffectsScreen(
    project: DawProject,
    selectedChannelId: String?,
    selectedVocalTrackId: String?,
    onSelectChannel: (String) -> Unit,
    onSelectVocalTrack: (String) -> Unit,
    onUpdateChannelFx: (String, ChannelFx) -> Unit,
    onUpdateMasterFx: (MasterFx) -> Unit,
    onUpdateVocalFx: (String, VocalFxChain, String) -> Unit,
    onSaveVocalPreset: (String, VocalFxChain) -> Unit,
    onUpdateMastering: (MasteringSettings) -> Unit,
    onToggleMasterAB: () -> Unit,
    onOpenVocalStudio: () -> Unit,
    onOpenMasteringSuite: () -> Unit
) {
    var activeSection by remember { mutableStateOf(EffectsRackTab.CHANNEL) }
    val selectedChannel = project.channels.find { it.id == selectedChannelId } ?: project.channels.firstOrNull()
    val selectedVocalTrack = project.vocalTracks.find { it.id == selectedVocalTrackId } ?: project.vocalTracks.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        // Header + Section Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioPanel)
                .border(0.5.dp, StudioBorder)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(20.dp))
                Column {
                    Text(
                        text = "EFFECTS RACK",
                        style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Real-time DSP insert chains for instruments, vocals & master bus",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EffectsRackTab.entries.forEach { tab ->
                    val selected = activeSection == tab
                    Surface(
                        onClick = { activeSection = tab },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) ElectricAmberSoft else StudioObsidian,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(if (selected) 1.5.dp else 0.75.dp, if (selected) ElectricAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .testTag("fx_tab_${tab.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (selected) ElectricAmber else TextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeSection) {
                EffectsRackTab.CHANNEL -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            project.channels.forEach { ch ->
                                val isSel = ch.id == selectedChannel?.id
                                val accent = Color(ch.colorHex)
                                Surface(
                                    onClick = { onSelectChannel(ch.id) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSel) accent.copy(alpha = 0.22f) else StudioPanel,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .border(if (isSel) 1.5.dp else 0.75.dp, if (isSel) accent else StudioBorder, RoundedCornerShape(8.dp))
                                ) {
                                    Text(
                                        text = ch.name,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (isSel) TextPrimary else TextSecondary,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (selectedChannel != null) {
                        val fx = selectedChannel.fx
                        val accent = Color(selectedChannel.colorHex)

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    EffectModuleCard("CHANNEL GAIN, PAN & 3-BAND EQ", accent) {
                                        EffectSliderRow("Gain", fx.volume, 0f..1.25f, "${(fx.volume * 100).toInt()}%", accent) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(volume = it))
                                        }
                                        val panText = if (fx.pan < -0.05f) "L${(-fx.pan * 100).toInt()}" else if (fx.pan > 0.05f) "R${(fx.pan * 100).toInt()}" else "Center"
                                        EffectSliderRow("Pan", fx.pan, -1f..1f, panText, accent) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(pan = it))
                                        }
                                        EffectSliderRow("Low EQ", fx.eqLow, -12f..12f, "${fx.eqLow.toInt()} dB", StudioTeal) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(eqLow = it))
                                        }
                                        EffectSliderRow("Mid EQ", fx.eqMid, -12f..12f, "${fx.eqMid.toInt()} dB", StudioTeal) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(eqMid = it))
                                        }
                                        EffectSliderRow("High EQ", fx.eqHigh, -12f..12f, "${fx.eqHigh.toInt()} dB", StudioTeal) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(eqHigh = it))
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    EffectToggleCard(
                                        title = "LOW-PASS FILTER",
                                        enabled = fx.filterEnabled,
                                        accent = StudioTeal,
                                        onToggle = { onUpdateChannelFx(selectedChannel.id, fx.copy(filterEnabled = it)) }
                                    ) {
                                        EffectSliderRow("Cutoff", fx.filterCutoff, 0.08f..1f, "${(fx.filterCutoff * 100).toInt()}%", StudioTeal) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(filterCutoff = it))
                                        }
                                    }
                                    EffectToggleCard(
                                        title = "STEREO REVERB SEND",
                                        enabled = fx.reverbEnabled,
                                        accent = Color(0xFF818CF8),
                                        onToggle = { onUpdateChannelFx(selectedChannel.id, fx.copy(reverbEnabled = it)) }
                                    ) {
                                        EffectSliderRow("Mix", fx.reverbMix, 0f..1f, "${(fx.reverbMix * 100).toInt()}%", Color(0xFF818CF8)) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(reverbMix = it))
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    EffectToggleCard(
                                        title = "SYNC DELAY",
                                        enabled = fx.delayEnabled,
                                        accent = ElectricAmber,
                                        onToggle = { onUpdateChannelFx(selectedChannel.id, fx.copy(delayEnabled = it)) }
                                    ) {
                                        EffectSliderRow("Mix", fx.delayMix, 0f..0.85f, "${(fx.delayMix * 100).toInt()}%", ElectricAmber) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(delayMix = it))
                                        }
                                        EffectSliderRow("Time", fx.delayTimeMs.toFloat(), 90f..550f, "${fx.delayTimeMs} ms", ElectricAmber) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(delayTimeMs = it.toInt()))
                                        }
                                    }
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    EffectToggleCard(
                                        title = "DRIVE / DISTORTION",
                                        enabled = fx.distortionEnabled,
                                        accent = RecordRed,
                                        onToggle = { onUpdateChannelFx(selectedChannel.id, fx.copy(distortionEnabled = it)) }
                                    ) {
                                        EffectSliderRow("Drive", fx.distortionDrive, 0f..1f, "${(fx.distortionDrive * 100).toInt()}%", RecordRed) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(distortionDrive = it))
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    EffectToggleCard(
                                        title = "STEREO CHORUS",
                                        enabled = fx.chorusEnabled,
                                        accent = StudioTeal,
                                        onToggle = { onUpdateChannelFx(selectedChannel.id, fx.copy(chorusEnabled = it)) }
                                    ) {
                                        EffectSliderRow("Mix", fx.chorusMix, 0f..1f, "${(fx.chorusMix * 100).toInt()}%", StudioTeal) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(chorusMix = it))
                                        }
                                    }
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    EffectModuleCard("M/S STEREO WIDTH", Color(0xFF38BDF8)) {
                                        EffectSliderRow("Width", fx.stereoWidth, 0f..2f, "${(fx.stereoWidth * 100).toInt()}%", Color(0xFF38BDF8)) {
                                            onUpdateChannelFx(selectedChannel.id, fx.copy(stereoWidth = it))
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            EffectToggleCard(
                                title = "DYNAMICS COMPRESSOR",
                                enabled = fx.compressorEnabled,
                                accent = PlayGreen,
                                onToggle = { onUpdateChannelFx(selectedChannel.id, fx.copy(compressorEnabled = it)) }
                            ) {
                                EffectSliderRow("Ratio", fx.compressorRatio, 0f..1f, "${(1 + fx.compressorRatio * 8).toInt()}:1", PlayGreen) {
                                    onUpdateChannelFx(selectedChannel.id, fx.copy(compressorRatio = it))
                                }
                            }
                        }
                    }
                }

                EffectsRackTab.VOCAL -> {
                    if (project.vocalTracks.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(StudioPanel)
                                    .border(0.75.dp, StudioBorder, RoundedCornerShape(12.dp))
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(32.dp))
                                Text(
                                    text = "No Vocal Tracks Yet",
                                    style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Add a vocal track or record your voice in Vocal Studio to tune its 12-module FX chain here.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                )
                                Button(
                                    onClick = onOpenVocalStudio,
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioTeal, contentColor = StudioObsidian),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Vocal Studio", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                project.vocalTracks.forEach { vt ->
                                    val isSel = vt.id == selectedVocalTrack?.id
                                    val accent = Color(vt.colorHex)
                                    Surface(
                                        onClick = { onSelectVocalTrack(vt.id) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSel) accent.copy(alpha = 0.22f) else StudioPanel,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .border(if (isSel) 1.5.dp else 0.75.dp, if (isSel) accent else StudioBorder, RoundedCornerShape(8.dp))
                                    ) {
                                        Text(
                                            text = vt.name,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (isSel) TextPrimary else TextSecondary,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedVocalTrack != null) {
                            item {
                                VocalFxRackSection(
                                    track = selectedVocalTrack,
                                    savedPresets = project.savedVocalPresets,
                                    onUpdateFx = { fx, presetName -> onUpdateVocalFx(selectedVocalTrack.id, fx, presetName) },
                                    onSavePreset = onSaveVocalPreset
                                )
                            }
                        }
                    }
                }

                EffectsRackTab.MASTER -> {
                    val mFx = project.masterFx
                    val mSet = project.mastering

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(StudioPanel)
                                .border(0.75.dp, ElectricAmber.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ElectricAmber)
                                Column {
                                    Text(
                                        text = if (mSet.bypassedForAB) "A/B: RAW MIX" else "A/B: MASTERED OUTPUT",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (mSet.bypassedForAB) TextSecondary else PlayGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = "Target ${"%.1f".format(mSet.targetLufs)} LUFS",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
                                    )
                                }
                            }
                            Surface(
                                onClick = onToggleMasterAB,
                                shape = RoundedCornerShape(8.dp),
                                color = if (mSet.bypassedForAB) StudioElevated else PlayGreen.copy(alpha = 0.22f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(1.dp, if (mSet.bypassedForAB) StudioBorder else PlayGreen, RoundedCornerShape(8.dp))
                                    .testTag("fx_master_ab_toggle")
                            ) {
                                Text(
                                    text = if (mSet.bypassedForAB) "Bypassed" else "Active",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (mSet.bypassedForAB) TextSecondary else PlayGreen,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    item {
                        EffectModuleCard("MASTER BUS OUTPUT & TONE", ElectricAmber) {
                            EffectSliderRow("Volume", mFx.volume, 0f..1.3f, "${(mFx.volume * 100).toInt()}%", ElectricAmber) {
                                onUpdateMasterFx(mFx.copy(volume = it))
                            }
                            EffectSliderRow("Bus Low", mFx.eqLow, -8f..8f, "${"%.1f".format(mFx.eqLow)} dB", StudioTeal) {
                                onUpdateMasterFx(mFx.copy(eqLow = it))
                            }
                            EffectSliderRow("Bus High", mFx.eqHigh, -8f..8f, "${"%.1f".format(mFx.eqHigh)} dB", StudioTeal) {
                                onUpdateMasterFx(mFx.copy(eqHigh = it))
                            }
                            EffectSliderRow("Verb Tail", mFx.reverbTail, 0.1f..0.95f, "${(mFx.reverbTail * 100).toInt()}%", Color(0xFF818CF8)) {
                                onUpdateMasterFx(mFx.copy(reverbTail = it))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Safety Limiter", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                                Switch(
                                    checked = mFx.limiterEnabled,
                                    onCheckedChange = { onUpdateMasterFx(mFx.copy(limiterEnabled = it)) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = PlayGreen)
                                )
                            }
                        }
                    }

                    item {
                        EffectToggleCard(
                            title = "MASTERING CHAIN (EQ / WIDTH / LIMITER)",
                            enabled = mSet.enabled,
                            accent = PlayGreen,
                            onToggle = { onUpdateMastering(mSet.copy(enabled = it)) }
                        ) {
                            EffectSliderRow("Low", mSet.eqLowDb, -6f..6f, "${"%.1f".format(mSet.eqLowDb)} dB", StudioTeal) {
                                onUpdateMastering(mSet.copy(eqLowDb = it))
                            }
                            EffectSliderRow("Width", mSet.stereoWidth, 0.5f..1.6f, "${(mSet.stereoWidth * 100).toInt()}%", Color(0xFF38BDF8)) {
                                onUpdateMastering(mSet.copy(stereoWidth = it))
                            }
                            EffectSliderRow("Drive", mSet.limiterDriveDb, 0f..10f, "+${"%.1f".format(mSet.limiterDriveDb)} dB", ElectricAmber) {
                                onUpdateMastering(mSet.copy(limiterDriveDb = it))
                            }
                            EffectSliderRow("Ceiling", mSet.limiterCeilingDb, -3f..0f, "${"%.1f".format(mSet.limiterCeilingDb)} dB", PlayGreen) {
                                onUpdateMastering(mSet.copy(limiterCeilingDb = it))
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = onOpenMasteringSuite,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricAmber, contentColor = StudioObsidian),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("fx_open_full_mastering")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Full Mastering & Loudness Analysis", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EffectModuleCard(title: String, accent: Color, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioPanel)
            .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold))
        content()
    }
}

@Composable
private fun EffectToggleCard(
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
            .padding(horizontal = 12.dp, vertical = 8.dp)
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
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun EffectSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary), modifier = Modifier.width(62.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
        )
        Text(readout, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.width(58.dp))
    }
}
