package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Channel
import com.example.data.model.ChannelFx
import com.example.data.model.DawProject
import com.example.data.model.InstrumentType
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
fun InstrumentsScreen(
    project: DawProject,
    selectedChannelId: String?,
    onSelectChannel: (String) -> Unit,
    onPreviewChannel: (Channel, Int?, Float) -> Unit,
    onTriggerDrumPad: (InstrumentType, Float) -> Unit = { _, _ -> },
    onUpdateSynthParams: (String, Float, Float, Int) -> Unit,
    onUpdateChannelFx: (String, ChannelFx) -> Unit,
    onReplaceInstrument: (InstrumentType) -> Unit,
    onAddChannel: (InstrumentType) -> Unit,
    onOpenPianoRoll: () -> Unit,
    onOpenEffectsRack: () -> Unit
) {
    val selectedChannel = project.channels.find { it.id == selectedChannelId }
        ?: project.channels.firstOrNull()
    var keyboardOctave by remember(selectedChannel?.id) {
        val base = selectedChannel?.instrumentType?.defaultPitch ?: 60
        mutableIntStateOf((base / 12 - 1).coerceIn(1, 6))
    }
    var showDrumPads by remember { mutableStateOf(false) }
    var touchVelocity by remember { mutableFloatStateOf(0.88f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        val isWideSynth = maxWidth >= 560.dp

        if (isWideSynth) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left/Center: Synth controls + wide playable touch keyboard
                Column(
                    modifier = Modifier
                        .weight(0.64f)
                        .fillMaxHeight()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact channel selector + audition row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            project.channels.forEach { ch ->
                                val isSel = ch.id == selectedChannel?.id
                                val accent = Color(ch.colorHex)
                                Surface(
                                    onClick = {
                                        onSelectChannel(ch.id)
                                        onPreviewChannel(ch, null, touchVelocity)
                                    },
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
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                        PerformanceModeToggle(
                            showDrumPads = showDrumPads,
                            onSelectMode = { showDrumPads = it }
                        )
                        if (selectedChannel != null) {
                            Surface(
                                onClick = { onPreviewChannel(selectedChannel, null, touchVelocity) },
                                shape = RoundedCornerShape(8.dp),
                                color = PlayGreen.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .border(1.dp, PlayGreen.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                    .testTag("instrument_audition_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Audition Instrument", tint = PlayGreen, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Test", style = MaterialTheme.typography.labelSmall.copy(color = PlayGreen, fontWeight = FontWeight.Bold))
                                }
                            }
                        }
                    }

                    if (selectedChannel != null) {
                        val chColor = Color(selectedChannel.colorHex)
                        val fx = selectedChannel.fx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Envelope & Tuning
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioPanel)
                                    .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("ENVELOPE & TUNE", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold, fontSize = 10.sp))
                                    Text(selectedChannel.instrumentType.shortCode, style = MaterialTheme.typography.labelSmall.copy(color = chColor, fontWeight = FontWeight.Bold, fontSize = 9.sp))
                                }
                                SynthSliderRow("Attack", selectedChannel.attackScale, 0.4f..2.5f, "${"%.2f".format(selectedChannel.attackScale)}x", chColor) {
                                    onUpdateSynthParams(selectedChannel.id, it, selectedChannel.decayScale, selectedChannel.pitchSemitones)
                                }
                                SynthSliderRow("Decay", selectedChannel.decayScale, 0.4f..2.4f, "${"%.2f".format(selectedChannel.decayScale)}x", chColor) {
                                    onUpdateSynthParams(selectedChannel.id, selectedChannel.attackScale, it, selectedChannel.pitchSemitones)
                                }
                                SynthSliderRow("Pitch", selectedChannel.pitchSemitones.toFloat(), -12f..12f, "${selectedChannel.pitchSemitones}st", StudioTeal) {
                                    onUpdateSynthParams(selectedChannel.id, selectedChannel.attackScale, selectedChannel.decayScale, it.toInt())
                                }
                            }
                            // Tone Filter & Drive
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioPanel)
                                    .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("FILTER & DRIVE", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal, fontWeight = FontWeight.Bold, fontSize = 10.sp))
                                SynthSliderRow("Cutoff", fx.filterCutoff, 0.08f..1f, "${(fx.filterCutoff * 100).toInt()}%", StudioTeal) {
                                    onUpdateChannelFx(selectedChannel.id, fx.copy(filterEnabled = true, filterCutoff = it))
                                }
                                SynthSliderRow("Drive", fx.distortionDrive, 0f..1f, "${(fx.distortionDrive * 100).toInt()}%", RecordRed) {
                                    onUpdateChannelFx(selectedChannel.id, fx.copy(distortionEnabled = true, distortionDrive = it))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = onOpenPianoRoll,
                                        colors = ButtonDefaults.buttonColors(containerColor = chColor, contentColor = StudioObsidian),
                                        shape = RoundedCornerShape(7.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("instrument_open_piano_roll")
                                    ) { Text("Keys", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    OutlinedButton(
                                        onClick = onOpenEffectsRack,
                                        shape = RoundedCornerShape(7.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("instrument_open_fx_rack")
                                    ) { Text("FX Rack", fontSize = 11.sp, color = ElectricAmber) }
                                }
                            }
                        }

                        // Full-width live multi-touch keyboard OR 8-pad velocity drum grid
                        if (showDrumPads) {
                            DrumPadGrid(
                                baseVelocity = touchVelocity,
                                onVelocityChange = { touchVelocity = it },
                                onHitPad = onTriggerDrumPad
                            )
                        } else {
                            LivePlayKeyboard(
                                channel = selectedChannel,
                                octave = keyboardOctave,
                                baseVelocity = touchVelocity,
                                onVelocityChange = { touchVelocity = it },
                                onOctaveDown = { keyboardOctave = (keyboardOctave - 1).coerceAtLeast(1) },
                                onOctaveUp = { keyboardOctave = (keyboardOctave + 1).coerceAtMost(6) },
                                onPlayNote = { pitch, vel -> onPreviewChannel(selectedChannel, pitch, vel) }
                            )
                        }
                    } else if (showDrumPads) {
                        DrumPadGrid(
                            baseVelocity = touchVelocity,
                            onVelocityChange = { touchVelocity = it },
                            onHitPad = onTriggerDrumPad
                        )
                    } else {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Tap any instrument on the right to add your first synth, or switch to Pads to drum live.", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                        }
                    }
                }

                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(StudioBorder))

                // Right column: Quick Swap / Add Instrument Library
                LazyColumn(
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Text(
                            text = "SWAP / ADD SOUND",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold)
                        )
                    }
                    items(InstrumentType.entries, key = { "land_${it.name}" }) { inst ->
                        val isCurrent = selectedChannel?.instrumentType == inst
                        val accent = Color(inst.defaultColor)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isCurrent) ElectricAmberSoft else StudioPanel)
                                .border(0.75.dp, if (isCurrent) ElectricAmber else StudioBorder, RoundedCornerShape(9.dp))
                                .clickable { if (selectedChannel != null) onReplaceInstrument(inst) else onAddChannel(inst) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(accent.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(inst.shortCode, style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold, fontSize = 8.sp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inst.displayName, style = MaterialTheme.typography.labelMedium.copy(color = if (isCurrent) ElectricAmber else TextPrimary, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(inst.category.label, style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                            }
                            IconButton(onClick = { onAddChannel(inst) }) {
                                Icon(Icons.Default.Add, contentDescription = "Add channel", tint = ElectricAmber, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        } else {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Memory, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(20.dp))
                    Column {
                        Text(
                            text = "INSTRUMENTS & SYNTH",
                            style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Shape envelopes, tone, tuning & play live",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                        )
                    }
                }
                if (selectedChannel != null) {
                    Surface(
                        onClick = { onPreviewChannel(selectedChannel, null, touchVelocity) },
                        shape = RoundedCornerShape(8.dp),
                        color = PlayGreen.copy(alpha = 0.2f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, PlayGreen.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .testTag("instrument_audition_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Audition Instrument", tint = PlayGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Test", style = MaterialTheme.typography.labelSmall.copy(color = PlayGreen, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        // Channel selector strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PerformanceModeToggle(
                    showDrumPads = showDrumPads,
                    onSelectMode = { showDrumPads = it }
                )
                project.channels.forEach { ch ->
                    val isSel = ch.id == selectedChannel?.id
                    val accent = Color(ch.colorHex)
                    Surface(
                        onClick = {
                            onSelectChannel(ch.id)
                            onPreviewChannel(ch, null, touchVelocity)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSel) accent.copy(alpha = 0.22f) else StudioPanel,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(if (isSel) 1.5.dp else 0.75.dp, if (isSel) accent else StudioBorder, RoundedCornerShape(8.dp))
                            .testTag("instr_ch_${ch.name.lowercase().replace(' ', '_')}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accent)
                            )
                            Text(
                                text = ch.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isSel) TextPrimary else TextSecondary,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (selectedChannel != null) {
            val chColor = Color(selectedChannel.colorHex)
            val fx = selectedChannel.fx

            // Active instrument identity card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioPanel)
                        .border(1.dp, chColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(chColor.copy(alpha = 0.2f))
                                    .border(1.dp, chColor, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = selectedChannel.instrumentType.shortCode,
                                    style = MaterialTheme.typography.labelMedium.copy(color = chColor, fontWeight = FontWeight.Bold)
                                )
                            }
                            Column {
                                Text(
                                    text = selectedChannel.name,
                                    style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${selectedChannel.instrumentType.category.label} • ${selectedChannel.instrumentType.description}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenPianoRoll,
                            colors = ButtonDefaults.buttonColors(containerColor = chColor, contentColor = StudioObsidian),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("instrument_open_piano_roll")
                        ) {
                            Icon(Icons.Default.Piano, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Piano Roll", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                        }
                        OutlinedButton(
                            onClick = onOpenEffectsRack,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("instrument_open_fx_rack")
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Channel FX", style = MaterialTheme.typography.labelMedium.copy(color = ElectricAmber))
                        }
                    }
                }
            }

            // Envelope & Tuning Synth Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioPanel)
                        .border(0.75.dp, StudioBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ENVELOPE & TUNING",
                        style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold)
                    )
                    SynthSliderRow(
                        label = "Attack",
                        value = selectedChannel.attackScale,
                        range = 0.4f..2.5f,
                        readout = "${"%.2f".format(selectedChannel.attackScale)}x",
                        accent = chColor
                    ) {
                        onUpdateSynthParams(selectedChannel.id, it, selectedChannel.decayScale, selectedChannel.pitchSemitones)
                    }
                    SynthSliderRow(
                        label = "Decay",
                        value = selectedChannel.decayScale,
                        range = 0.4f..2.4f,
                        readout = "${"%.2f".format(selectedChannel.decayScale)}x",
                        accent = chColor
                    ) {
                        onUpdateSynthParams(selectedChannel.id, selectedChannel.attackScale, it, selectedChannel.pitchSemitones)
                    }
                    SynthSliderRow(
                        label = "Pitch",
                        value = selectedChannel.pitchSemitones.toFloat(),
                        range = -12f..12f,
                        readout = if (selectedChannel.pitchSemitones > 0) "+${selectedChannel.pitchSemitones} st" else "${selectedChannel.pitchSemitones} st",
                        accent = StudioTeal
                    ) {
                        onUpdateSynthParams(selectedChannel.id, selectedChannel.attackScale, selectedChannel.decayScale, it.toInt())
                    }
                }
            }

            // Tone Filter & Saturation Drive
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioPanel)
                        .border(0.75.dp, StudioBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "FILTER & DRIVE TONE",
                            style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal, fontWeight = FontWeight.Bold)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Filter", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                            Switch(
                                checked = fx.filterEnabled,
                                onCheckedChange = { onUpdateChannelFx(selectedChannel.id, fx.copy(filterEnabled = it)) },
                                colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = StudioTeal)
                            )
                        }
                    }
                    SynthSliderRow(
                        label = "Cutoff",
                        value = fx.filterCutoff,
                        range = 0.08f..1f,
                        readout = "${(fx.filterCutoff * 100).toInt()}%",
                        accent = StudioTeal
                    ) {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(filterEnabled = true, filterCutoff = it))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Drive Saturation", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                        Switch(
                            checked = fx.distortionEnabled,
                            onCheckedChange = { onUpdateChannelFx(selectedChannel.id, fx.copy(distortionEnabled = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = RecordRed)
                        )
                    }
                    SynthSliderRow(
                        label = "Drive",
                        value = fx.distortionDrive,
                        range = 0f..1f,
                        readout = "${(fx.distortionDrive * 100).toInt()}%",
                        accent = RecordRed
                    ) {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(distortionEnabled = true, distortionDrive = it))
                    }
                }
            }

            // Playable Live Keyboard or Velocity Drum Pads
            item {
                if (showDrumPads) {
                    DrumPadGrid(
                        baseVelocity = touchVelocity,
                        onVelocityChange = { touchVelocity = it },
                        onHitPad = onTriggerDrumPad
                    )
                } else {
                    LivePlayKeyboard(
                        channel = selectedChannel,
                        octave = keyboardOctave,
                        baseVelocity = touchVelocity,
                        onVelocityChange = { touchVelocity = it },
                        onOctaveDown = { keyboardOctave = (keyboardOctave - 1).coerceAtLeast(1) },
                        onOctaveUp = { keyboardOctave = (keyboardOctave + 1).coerceAtMost(6) },
                        onPlayNote = { pitch, vel -> onPreviewChannel(selectedChannel, pitch, vel) }
                    )
                }
            }
        }

        // Quick Instrument Swap / Load List
        item {
            Text(
                text = "QUICK SWAP OR ADD INSTRUMENT",
                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(InstrumentType.entries, key = { it.name }) { inst ->
            val isCurrent = selectedChannel?.instrumentType == inst
            val accent = Color(inst.defaultColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isCurrent) ElectricAmberSoft else StudioPanel)
                    .border(0.75.dp, if (isCurrent) ElectricAmber else StudioBorder, RoundedCornerShape(10.dp))
                    .clickable { onReplaceInstrument(inst) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = inst.shortCode,
                        style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold, fontSize = 9.sp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = inst.displayName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (isCurrent) ElectricAmber else TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = inst.category.label,
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
                    )
                }
                IconButton(onClick = { onReplaceInstrument(inst) }) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = "Swap into selected channel", tint = StudioTeal)
                }
                IconButton(onClick = { onAddChannel(inst) }) {
                    Icon(Icons.Default.Add, contentDescription = "Add as new channel", tint = ElectricAmber)
                }
            }
            }
        }
        }
    }
}

@Composable
private fun PerformanceModeToggle(
    showDrumPads: Boolean,
    onSelectMode: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StudioObsidian)
            .border(0.75.dp, StudioBorder, RoundedCornerShape(8.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Surface(
            onClick = { onSelectMode(false) },
            shape = RoundedCornerShape(6.dp),
            color = if (!showDrumPads) ElectricAmberSoft else Color.Transparent,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("mode_keys_toggle")
        ) {
            Text(
                "Keys",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (!showDrumPads) ElectricAmber else TextSecondary,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
            )
        }
        Surface(
            onClick = { onSelectMode(true) },
            shape = RoundedCornerShape(6.dp),
            color = if (showDrumPads) StudioTeal.copy(alpha = 0.24f) else Color.Transparent,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("mode_pads_toggle")
        ) {
            Text(
                "Pads",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (showDrumPads) StudioTeal else TextSecondary,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun DrumPadGrid(
    baseVelocity: Float,
    onVelocityChange: (Float) -> Unit,
    onHitPad: (InstrumentType, Float) -> Unit
) {
    val pads = remember {
        listOf(
            InstrumentType.KICK_AMAPIANO,
            InstrumentType.SNARE_CRISP,
            InstrumentType.CLAP_WIDE,
            InstrumentType.HIHAT_CLOSED,
            InstrumentType.HIHAT_OPEN,
            InstrumentType.SHAKER_AMAPIANO,
            InstrumentType.CONGA_PERC,
            InstrumentType.LOG_DRUM_DEEP
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioPanel)
            .border(0.75.dp, StudioBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "VELOCITY DRUM PADS • LIVE OVERDUB",
                style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal, fontWeight = FontWeight.Bold)
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(150.dp)) {
                Text("Vel", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                Slider(
                    value = baseVelocity,
                    onValueChange = onVelocityChange,
                    valueRange = 0.35f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = StudioTeal, activeTrackColor = StudioTeal),
                    modifier = Modifier.weight(1f).height(20.dp)
                )
                Text("${(baseVelocity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 9.sp))
            }
        }

        // 2 rows x 4 pads with touch-position velocity sensitivity
        listOf(pads.take(4), pads.drop(4)).forEach { rowPads ->
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowPads.forEach { inst ->
                    val accent = Color(inst.defaultColor)
                    var pressed by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (pressed) accent.copy(alpha = 0.45f) else accent.copy(alpha = 0.16f))
                            .border(if (pressed) 2.dp else 1.dp, accent, RoundedCornerShape(9.dp))
                            .pointerInput(inst, baseVelocity) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val anyDown = ev.changes.any { it.pressed }
                                        pressed = anyDown
                                        if (ev.type == PointerEventType.Press) {
                                            ev.changes.forEach { ch ->
                                                if (ch.pressed && !ch.previousPressed) {
                                                    val yRatio = (ch.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    val scaledVel = (baseVelocity * (0.62f + 0.38f * yRatio)).coerceIn(0.25f, 1f)
                                                    onHitPad(inst, scaledVel)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            .testTag("drum_pad_${inst.shortCode.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(inst.shortCode, style = MaterialTheme.typography.labelMedium.copy(color = accent, fontWeight = FontWeight.Bold))
                            Text(
                                text = inst.displayName.substringBefore(' '),
                                style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 9.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePlayKeyboard(
    channel: Channel,
    octave: Int,
    baseVelocity: Float,
    onVelocityChange: (Float) -> Unit,
    onOctaveDown: () -> Unit,
    onOctaveUp: () -> Unit,
    onPlayNote: (Int, Float) -> Unit
) {
    val accent = Color(channel.colorHex)
    val baseMidi = ((octave + 1) * 12).coerceIn(24, 72)
    val whiteOffsets = listOf(0 to "C", 2 to "D", 4 to "E", 5 to "F", 7 to "G", 9 to "A", 11 to "B", 12 to "C+")
    val blackOffsets = listOf(1 to "C#", 3 to "D#", 6 to "F#", 8 to "G#", 10 to "A#")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioPanel)
            .border(0.75.dp, StudioBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "MULTI-TOUCH KEYS • C$octave",
                style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold)
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(120.dp)) {
                Text("Vel", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                Slider(
                    value = baseVelocity,
                    onValueChange = onVelocityChange,
                    valueRange = 0.35f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    modifier = Modifier.weight(1f).height(20.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOctaveDown, modifier = Modifier.testTag("kb_oct_down")) {
                    Icon(Icons.Default.Remove, contentDescription = "Octave down", tint = TextSecondary)
                }
                Text("Oct $octave", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                IconButton(onClick = onOctaveUp, modifier = Modifier.testTag("kb_oct_up")) {
                    Icon(Icons.Default.Add, contentDescription = "Octave up", tint = TextSecondary)
                }
            }
        }

        // Sharp / Black keys row (supports multi-touch simultaneous chords + touch-Y velocity)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pointerInput(baseMidi, baseVelocity) {
                    awaitPointerEventScope {
                        val activeKeys = HashMap<Long, Int>()
                        while (true) {
                            val ev = awaitPointerEvent()
                            val keyW = (size.width / blackOffsets.size.coerceAtLeast(1).toFloat()).coerceAtLeast(1f)
                            ev.changes.forEach { ch ->
                                if (ch.pressed && !ch.previousPressed) {
                                    val idx = (ch.position.x / keyW).toInt().coerceIn(0, blackOffsets.lastIndex)
                                    val midi = (baseMidi + blackOffsets[idx].first).coerceIn(24, 96)
                                    val yRatio = (ch.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val vel = (baseVelocity * (0.65f + 0.35f * yRatio)).coerceIn(0.25f, 1f)
                                    activeKeys[ch.id.value] = midi
                                    onPlayNote(midi, vel)
                                } else if (!ch.pressed) {
                                    activeKeys.remove(ch.id.value)
                                }
                            }
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            blackOffsets.forEach { (_, name) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(StudioObsidian)
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                        .testTag("kb_key_$name"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(name, style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold))
                }
            }
        }

        // Natural / White keys row (supports multi-touch simultaneous chords + touch-Y velocity)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .pointerInput(baseMidi, baseVelocity) {
                    awaitPointerEventScope {
                        val activeKeys = HashMap<Long, Int>()
                        while (true) {
                            val ev = awaitPointerEvent()
                            val keyW = (size.width / whiteOffsets.size.coerceAtLeast(1).toFloat()).coerceAtLeast(1f)
                            ev.changes.forEach { ch ->
                                if (ch.pressed && !ch.previousPressed) {
                                    val idx = (ch.position.x / keyW).toInt().coerceIn(0, whiteOffsets.lastIndex)
                                    val midi = (baseMidi + whiteOffsets[idx].first).coerceIn(24, 96)
                                    val yRatio = (ch.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    val vel = (baseVelocity * (0.6f + 0.4f * yRatio)).coerceIn(0.25f, 1f)
                                    activeKeys[ch.id.value] = midi
                                    onPlayNote(midi, vel)
                                } else if (!ch.pressed) {
                                    activeKeys.remove(ch.id.value)
                                }
                            }
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            whiteOffsets.forEach { (_, name) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(StudioElevated)
                        .border(1.dp, StudioBorder, RoundedCornerShape(7.dp))
                        .testTag("kb_key_$name"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SynthSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary), modifier = Modifier.width(56.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier
                .weight(1f)
                .height(28.dp)
        )
        Text(
            text = readout,
            style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
            modifier = Modifier.width(58.dp)
        )
    }
}
