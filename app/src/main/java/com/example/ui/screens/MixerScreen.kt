package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.TransportSnapshot
import com.example.data.model.BusSettings
import com.example.data.model.Channel
import com.example.data.model.ChannelFx
import com.example.data.model.DawProject
import com.example.data.model.MasterFx
import com.example.data.model.MixBusType
import com.example.data.model.VocalTrack
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.ElectricAmberSoft
import com.example.ui.theme.MeterYellow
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
fun MixerScreen(
    project: DawProject,
    transport: TransportSnapshot,
    selectedChannelId: String?,
    onSelectChannel: (String) -> Unit,
    onUpdateChannelFx: (String, ChannelFx) -> Unit,
    onUpdateSynthParams: (String, Float, Float, Int) -> Unit,
    onToggleMute: (String) -> Unit,
    onToggleSolo: (String) -> Unit,
    onUpdateMasterFx: (MasterFx) -> Unit,
    onUpdateBus: (MixBusType, BusSettings) -> Unit = { _, _ -> },
    onUpdateVocalVolume: (String, Float) -> Unit = { _, _ -> },
    onToggleVocalMute: (String) -> Unit = {},
    onToggleVocalSolo: (String) -> Unit = {},
    onOpenVocalStudio: () -> Unit = {},
    onOpenEffectsRack: () -> Unit = {},
    onAnalyzeMix: () -> Unit = {},
    onOpenChizAi: () -> Unit = {}
) {
    val selectedChannel = project.channels.find { it.id == selectedChannelId } ?: project.channels.firstOrNull()
    var selectedBus by remember { mutableStateOf<MixBusType?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        val useSplitConsole = maxWidth >= 560.dp

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Compact Mixing Console Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioPanel)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "CONSOLE • MASTER + 3 BUSES + ${project.channels.size + project.vocalTracks.size} CH",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontWeight = FontWeight.Bold)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = onAnalyzeMix,
                        shape = RoundedCornerShape(8.dp),
                        color = StudioObsidian,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(0.75.dp, StudioTeal.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .testTag("mixer_analyze_button")
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Analytics, contentDescription = "Analyze Mix", tint = StudioTeal, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Scan", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal))
                        }
                    }
                    Surface(
                        onClick = onOpenChizAi,
                        shape = RoundedCornerShape(8.dp),
                        color = ElectricAmberSoft,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(0.75.dp, ElectricAmber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .testTag("mixer_ai_button")
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "AI Mix Assistant", tint = ElectricAmber, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AI Mix", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            if (useSplitConsole) {
                // True side-by-side landscape console: tall fader desk left + live FX rack right
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .weight(0.6f)
                            .fillMaxHeight()
                            .background(StudioPanel)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MasterStrip(
                            masterFx = project.masterFx,
                            peakL = transport.masterPeakL,
                            peakR = transport.masterPeakR,
                            isClipping = transport.masterClipping,
                            onUpdate = onUpdateMasterFx
                        )
                        MixBusType.entries.forEach { bus ->
                            val busSet = project.busSettings[bus] ?: BusSettings()
                            BusStrip(
                                bus = bus,
                                settings = busSet,
                                peak = transport.busPeaks[bus] ?: 0f,
                                isSelected = selectedBus == bus,
                                onSelect = { selectedBus = if (selectedBus == bus) null else bus },
                                onUpdate = { onUpdateBus(bus, it) }
                            )
                        }
                        project.vocalTracks.forEach { vt ->
                            VocalChannelStrip(
                                track = vt,
                                peak = transport.vocalTrackPeaks[vt.id] ?: 0f,
                                onSelect = onOpenVocalStudio,
                                onVolumeChange = { onUpdateVocalVolume(vt.id, it) },
                                onToggleMute = { onToggleVocalMute(vt.id) },
                                onToggleSolo = { onToggleVocalSolo(vt.id) }
                            )
                        }
                        project.channels.forEach { ch ->
                            ChannelStrip(
                                channel = ch,
                                peak = transport.channelPeaks[ch.id] ?: 0f,
                                isSelected = selectedBus == null && ch.id == selectedChannel?.id,
                                onSelect = {
                                    selectedBus = null
                                    onSelectChannel(ch.id)
                                },
                                onVolumeChange = { onUpdateChannelFx(ch.id, ch.fx.copy(volume = it)) },
                                onToggleMute = { onToggleMute(ch.id) },
                                onToggleSolo = { onToggleSolo(ch.id) }
                            )
                        }
                    }

                    // Divider
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(StudioBorder))

                    // Right-hand scrollable Insert FX Inspector
                    Column(
                        modifier = Modifier
                            .weight(0.4f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 12.dp)
                    ) {
                        val activeBus = selectedBus
                        if (activeBus != null) {
                            val bs = project.busSettings[activeBus] ?: BusSettings()
                            val accent = Color(activeBus.colorHex)
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Tune, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                    Text("${activeBus.label.uppercase()} • BUS FX", style = MaterialTheme.typography.labelMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                                }
                                FxCard(title = "BUS PAN & TONE", accent = accent) {
                                    FxSliderRow("Pan", bs.pan, -1f..1f, if (bs.pan < -0.05f) "L${(-bs.pan * 100).toInt()}" else if (bs.pan > 0.05f) "R${(bs.pan * 100).toInt()}" else "C") {
                                        onUpdateBus(activeBus, bs.copy(pan = it))
                                    }
                                    FxSliderRow("Low EQ", bs.eqLowDb, -12f..12f, "${bs.eqLowDb.toInt()} dB") {
                                        onUpdateBus(activeBus, bs.copy(eqLowDb = it))
                                    }
                                    FxSliderRow("High EQ", bs.eqHighDb, -12f..12f, "${bs.eqHighDb.toInt()} dB") {
                                        onUpdateBus(activeBus, bs.copy(eqHighDb = it))
                                    }
                                }
                                FxToggleCard("BUS GLUE COMP", bs.compEnabled, PlayGreen, {
                                    onUpdateBus(activeBus, bs.copy(compEnabled = it))
                                }) {
                                    FxSliderRow("Ratio", bs.compRatio, 1.2f..8f, "${"%.1f".format(bs.compRatio)}:1") {
                                        onUpdateBus(activeBus, bs.copy(compRatio = it))
                                    }
                                }
                            }
                        } else if (selectedChannel != null) {
                            val fx = selectedChannel.fx
                            val chColor = Color(selectedChannel.colorHex)
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${selectedChannel.name.uppercase()} FX",
                                        style = MaterialTheme.typography.labelMedium.copy(color = chColor, fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        onClick = onOpenEffectsRack,
                                        shape = RoundedCornerShape(6.dp),
                                        color = StudioPanel,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .border(0.75.dp, ElectricAmber.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                    ) {
                                        Text(
                                            text = "Full FX",
                                            style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                FxCard(title = "PAN & 3-BAND EQ", accent = chColor) {
                                    FxSliderRow("Pan", fx.pan, -1f..1f, if (fx.pan < -0.05f) "L${(-fx.pan * 100).toInt()}" else if (fx.pan > 0.05f) "R${(fx.pan * 100).toInt()}" else "C") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(pan = it))
                                    }
                                    FxSliderRow("Low", fx.eqLow, -12f..12f, "${fx.eqLow.toInt()}dB") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(eqLow = it))
                                    }
                                    FxSliderRow("Mid", fx.eqMid, -12f..12f, "${fx.eqMid.toInt()}dB") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(eqMid = it))
                                    }
                                    FxSliderRow("High", fx.eqHigh, -12f..12f, "${fx.eqHigh.toInt()}dB") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(eqHigh = it))
                                    }
                                }
                                FxToggleCard("LOW-PASS FILTER", fx.filterEnabled, StudioTeal, {
                                    onUpdateChannelFx(selectedChannel.id, fx.copy(filterEnabled = it))
                                }) {
                                    FxSliderRow("Cutoff", fx.filterCutoff, 0.08f..1f, "${(fx.filterCutoff * 100).toInt()}%") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(filterCutoff = it))
                                    }
                                }
                                FxToggleCard("REVERB SEND", fx.reverbEnabled, Color(0xFF818CF8), {
                                    onUpdateChannelFx(selectedChannel.id, fx.copy(reverbEnabled = it))
                                }) {
                                    FxSliderRow("Mix", fx.reverbMix, 0f..1f, "${(fx.reverbMix * 100).toInt()}%") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(reverbMix = it))
                                    }
                                }
                                FxToggleCard("SYNC DELAY", fx.delayEnabled, ElectricAmber, {
                                    onUpdateChannelFx(selectedChannel.id, fx.copy(delayEnabled = it))
                                }) {
                                    FxSliderRow("Mix", fx.delayMix, 0f..0.85f, "${(fx.delayMix * 100).toInt()}%") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(delayMix = it))
                                    }
                                    FxSliderRow("Time", fx.delayTimeMs.toFloat(), 90f..550f, "${fx.delayTimeMs}ms") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(delayTimeMs = it.toInt()))
                                    }
                                }
                                FxToggleCard("STEREO CHORUS", fx.chorusEnabled, StudioTeal, {
                                    onUpdateChannelFx(selectedChannel.id, fx.copy(chorusEnabled = it))
                                }) {
                                    FxSliderRow("Mix", fx.chorusMix, 0f..1f, "${(fx.chorusMix * 100).toInt()}%") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(chorusMix = it))
                                    }
                                }
                                FxCard(title = "M/S STEREO WIDTH", accent = Color(0xFF38BDF8)) {
                                    FxSliderRow("Width", fx.stereoWidth, 0f..2f, "${(fx.stereoWidth * 100).toInt()}%") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(stereoWidth = it))
                                    }
                                }
                                FxToggleCard("DRIVE / DISTORT", fx.distortionEnabled, RecordRed, {
                                    onUpdateChannelFx(selectedChannel.id, fx.copy(distortionEnabled = it))
                                }) {
                                    FxSliderRow("Drive", fx.distortionDrive, 0f..1f, "${(fx.distortionDrive * 100).toInt()}%") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(distortionDrive = it))
                                    }
                                }
                                FxToggleCard("COMPRESSOR", fx.compressorEnabled, PlayGreen, {
                                    onUpdateChannelFx(selectedChannel.id, fx.copy(compressorEnabled = it))
                                }) {
                                    FxSliderRow("Ratio", fx.compressorRatio, 0f..1f, "${(1 + fx.compressorRatio * 8).toInt()}:1") {
                                        onUpdateChannelFx(selectedChannel.id, fx.copy(compressorRatio = it))
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                Text("Add an instrument to edit channel inserts.", style = MaterialTheme.typography.bodySmall.copy(color = TextMuted))
                            }
                        }
                    }
                }
            } else {
                // Portrait fallback stacked console
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(242.dp)
                            .background(StudioPanel)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MasterStrip(
                            masterFx = project.masterFx,
                            peakL = transport.masterPeakL,
                            peakR = transport.masterPeakR,
                            isClipping = transport.masterClipping,
                            onUpdate = onUpdateMasterFx
                        )
                        MixBusType.entries.forEach { bus ->
                            val busSet = project.busSettings[bus] ?: BusSettings()
                            BusStrip(
                                bus = bus,
                                settings = busSet,
                                peak = transport.busPeaks[bus] ?: 0f,
                                isSelected = selectedBus == bus,
                                onSelect = { selectedBus = if (selectedBus == bus) null else bus },
                                onUpdate = { onUpdateBus(bus, it) }
                            )
                        }
                        project.vocalTracks.forEach { vt ->
                            VocalChannelStrip(
                                track = vt,
                                peak = transport.vocalTrackPeaks[vt.id] ?: 0f,
                                onSelect = onOpenVocalStudio,
                                onVolumeChange = { onUpdateVocalVolume(vt.id, it) },
                                onToggleMute = { onToggleVocalMute(vt.id) },
                                onToggleSolo = { onToggleVocalSolo(vt.id) }
                            )
                        }
                        project.channels.forEach { ch ->
                            ChannelStrip(
                                channel = ch,
                                peak = transport.channelPeaks[ch.id] ?: 0f,
                                isSelected = selectedBus == null && ch.id == selectedChannel?.id,
                                onSelect = {
                                    selectedBus = null
                                    onSelectChannel(ch.id)
                                },
                                onVolumeChange = { onUpdateChannelFx(ch.id, ch.fx.copy(volume = it)) },
                                onToggleMute = { onToggleMute(ch.id) },
                                onToggleSolo = { onToggleSolo(ch.id) }
                            )
                        }
                    }

        // Selected Sub-Bus Inspector
        val activeBus = selectedBus
        if (activeBus != null) {
            val bs = project.busSettings[activeBus] ?: BusSettings()
            val accent = Color(activeBus.colorHex)
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Text("${activeBus.label.uppercase()} • SUB-BUS PROCESSING", style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary))
                }
                FxCard(title = "BUS PAN & TONE", accent = accent) {
                    FxSliderRow("Pan", bs.pan, -1f..1f, if (bs.pan < -0.05f) "L${(-bs.pan * 100).toInt()}" else if (bs.pan > 0.05f) "R${(bs.pan * 100).toInt()}" else "C") {
                        onUpdateBus(activeBus, bs.copy(pan = it))
                    }
                    FxSliderRow("Low EQ", bs.eqLowDb, -12f..12f, "${bs.eqLowDb.toInt()} dB") {
                        onUpdateBus(activeBus, bs.copy(eqLowDb = it))
                    }
                    FxSliderRow("High EQ", bs.eqHighDb, -12f..12f, "${bs.eqHighDb.toInt()} dB") {
                        onUpdateBus(activeBus, bs.copy(eqHighDb = it))
                    }
                }
                FxToggleCard("BUS GLUE COMPRESSOR", bs.compEnabled, PlayGreen, {
                    onUpdateBus(activeBus, bs.copy(compEnabled = it))
                }) {
                    FxSliderRow("Ratio", bs.compRatio, 1.2f..8f, "${"%.1f".format(bs.compRatio)}:1") {
                        onUpdateBus(activeBus, bs.copy(compRatio = it))
                    }
                }
            }
        } else if (selectedChannel != null) {
            val fx = selectedChannel.fx
            val chColor = Color(selectedChannel.colorHex)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = chColor, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${selectedChannel.name.uppercase()} • INSERTS",
                            style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary)
                        )
                    }
                    Surface(
                        onClick = onOpenEffectsRack,
                        shape = RoundedCornerShape(8.dp),
                        color = StudioObsidian,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(0.75.dp, ElectricAmber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = "Open FX Rack",
                            style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Pan & 3-Band EQ
                FxCard(title = "PAN & 3-BAND EQ", accent = chColor) {
                    FxSliderRow("Pan", fx.pan, -1f..1f, if (fx.pan < -0.05f) "L${(-fx.pan * 100).toInt()}" else if (fx.pan > 0.05f) "R${(fx.pan * 100).toInt()}" else "C") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(pan = it))
                    }
                    FxSliderRow("Low EQ", fx.eqLow, -12f..12f, "${fx.eqLow.toInt()} dB") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(eqLow = it))
                    }
                    FxSliderRow("Mid EQ", fx.eqMid, -12f..12f, "${fx.eqMid.toInt()} dB") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(eqMid = it))
                    }
                    FxSliderRow("High EQ", fx.eqHigh, -12f..12f, "${fx.eqHigh.toInt()} dB") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(eqHigh = it))
                    }
                }

                // Filter, Reverb, Delay, Distortion, Compressor
                FxToggleCard("LOW-PASS FILTER", fx.filterEnabled, StudioTeal, {
                    onUpdateChannelFx(selectedChannel.id, fx.copy(filterEnabled = it))
                }) {
                    FxSliderRow("Cutoff", fx.filterCutoff, 0.08f..1f, "${(fx.filterCutoff * 100).toInt()}%") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(filterCutoff = it))
                    }
                }

                FxToggleCard("STEREO REVERB SEND", fx.reverbEnabled, Color(0xFF818CF8), {
                    onUpdateChannelFx(selectedChannel.id, fx.copy(reverbEnabled = it))
                }) {
                    FxSliderRow("Mix", fx.reverbMix, 0f..1f, "${(fx.reverbMix * 100).toInt()}%") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(reverbMix = it))
                    }
                }

                FxToggleCard("SYNC DELAY", fx.delayEnabled, ElectricAmber, {
                    onUpdateChannelFx(selectedChannel.id, fx.copy(delayEnabled = it))
                }) {
                    FxSliderRow("Mix", fx.delayMix, 0f..0.85f, "${(fx.delayMix * 100).toInt()}%") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(delayMix = it))
                    }
                    FxSliderRow("Time", fx.delayTimeMs.toFloat(), 90f..550f, "${fx.delayTimeMs} ms") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(delayTimeMs = it.toInt()))
                    }
                }

                FxToggleCard("DRIVE / DISTORTION", fx.distortionEnabled, RecordRed, {
                    onUpdateChannelFx(selectedChannel.id, fx.copy(distortionEnabled = it))
                }) {
                    FxSliderRow("Drive", fx.distortionDrive, 0f..1f, "${(fx.distortionDrive * 100).toInt()}%") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(distortionDrive = it))
                    }
                }

                FxToggleCard("STEREO CHORUS", fx.chorusEnabled, StudioTeal, {
                    onUpdateChannelFx(selectedChannel.id, fx.copy(chorusEnabled = it))
                }) {
                    FxSliderRow("Mix", fx.chorusMix, 0f..1f, "${(fx.chorusMix * 100).toInt()}%") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(chorusMix = it))
                    }
                }

                FxCard(title = "M/S STEREO WIDTH", accent = Color(0xFF38BDF8)) {
                    FxSliderRow("Width", fx.stereoWidth, 0f..2f, "${(fx.stereoWidth * 100).toInt()}%") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(stereoWidth = it))
                    }
                }

                FxToggleCard("DYNAMICS COMPRESSOR", fx.compressorEnabled, PlayGreen, {
                    onUpdateChannelFx(selectedChannel.id, fx.copy(compressorEnabled = it))
                }) {
                    FxSliderRow("Ratio", fx.compressorRatio, 0f..1f, "${(1 + fx.compressorRatio * 8).toInt()}:1") {
                        onUpdateChannelFx(selectedChannel.id, fx.copy(compressorRatio = it))
                    }
                }

                // Instrument Envelope & Tuning
                FxCard(title = "INSTRUMENT SETTINGS", accent = ElectricAmber) {
                    FxSliderRow("Attack", selectedChannel.attackScale, 0.4f..2.5f, "${"%.1f".format(selectedChannel.attackScale)}x") {
                        onUpdateSynthParams(selectedChannel.id, it, selectedChannel.decayScale, selectedChannel.pitchSemitones)
                    }
                    FxSliderRow("Decay", selectedChannel.decayScale, 0.4f..2.4f, "${"%.1f".format(selectedChannel.decayScale)}x") {
                        onUpdateSynthParams(selectedChannel.id, selectedChannel.attackScale, it, selectedChannel.pitchSemitones)
                    }
                    FxSliderRow("Tune", selectedChannel.pitchSemitones.toFloat(), -12f..12f, "${selectedChannel.pitchSemitones} st") {
                        onUpdateSynthParams(selectedChannel.id, selectedChannel.attackScale, selectedChannel.decayScale, it.toInt())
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
private fun MasterStrip(
    masterFx: MasterFx,
    peakL: Float,
    peakR: Float,
    isClipping: Boolean,
    onUpdate: (MasterFx) -> Unit
) {
    Column(
        modifier = Modifier
            .width(86.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioObsidian)
            .border(1.5.dp, if (isClipping) RecordRed else ElectricAmber.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            if (isClipping) "CLIP!" else "MASTER",
            style = MaterialTheme.typography.labelSmall.copy(color = if (isClipping) RecordRed else ElectricAmber, fontWeight = FontWeight.Bold)
        )
        Row(
            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            VuBar(peak = peakL, modifier = Modifier.width(8.dp).fillMaxHeight())
            VuBar(peak = peakR, modifier = Modifier.width(8.dp).fillMaxHeight())
        }
        Text("${(masterFx.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
        Slider(
            value = masterFx.volume,
            onValueChange = { onUpdate(masterFx.copy(volume = it)) },
            valueRange = 0f..1.3f,
            colors = SliderDefaults.colors(thumbColor = ElectricAmber, activeTrackColor = ElectricAmber),
            modifier = Modifier.height(24.dp).testTag("master_volume_slider")
        )
        Surface(
            onClick = { onUpdate(masterFx.copy(limiterEnabled = !masterFx.limiterEnabled)) },
            shape = RoundedCornerShape(5.dp),
            color = if (masterFx.limiterEnabled) PlayGreen.copy(alpha = 0.25f) else StudioElevated,
            modifier = Modifier.minimumInteractiveComponentSize().fillMaxWidth()
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 4.dp)) {
                Text(
                    if (masterFx.limiterEnabled) "LIM ON" else "LIM OFF",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (masterFx.limiterEnabled) PlayGreen else TextMuted,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

@Composable
private fun BusStrip(
    bus: MixBusType,
    settings: BusSettings,
    peak: Float,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onUpdate: (BusSettings) -> Unit
) {
    val accent = Color(bus.colorHex)
    Column(
        modifier = Modifier
            .width(80.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) StudioElevated else Color(0xFF141821))
            .border(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accent else accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = when (bus) {
                MixBusType.INSTRUMENTAL -> "INST BUS"
                MixBusType.VOCAL -> "VOX BUS"
                MixBusType.BACKING -> "BGV BUS"
            },
            style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold, fontSize = 9.sp),
            maxLines = 1
        )
        Box(modifier = Modifier.weight(1f).padding(vertical = 6.dp), contentAlignment = Alignment.BottomCenter) {
            VuBar(peak = peak, modifier = Modifier.width(12.dp).fillMaxHeight())
        }
        Text("${(settings.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 9.sp))
        Slider(
            value = settings.volume,
            onValueChange = { onUpdate(settings.copy(volume = it)) },
            valueRange = 0f..1.3f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.height(22.dp)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (settings.muted) RecordRed.copy(alpha = 0.3f) else StudioPanel)
                    .clickable { onUpdate(settings.copy(muted = !settings.muted)) },
                contentAlignment = Alignment.Center
            ) {
                Text("M", style = MaterialTheme.typography.labelSmall.copy(color = if (settings.muted) RecordRed else TextMuted, fontSize = 9.sp))
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (settings.soloed) ElectricAmber.copy(alpha = 0.3f) else StudioPanel)
                    .clickable { onUpdate(settings.copy(soloed = !settings.soloed)) },
                contentAlignment = Alignment.Center
            ) {
                Text("S", style = MaterialTheme.typography.labelSmall.copy(color = if (settings.soloed) ElectricAmber else TextMuted, fontSize = 9.sp))
            }
        }
    }
}

@Composable
private fun VocalChannelStrip(
    track: VocalTrack,
    peak: Float,
    onSelect: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit
) {
    val accent = Color(track.colorHex)
    Column(
        modifier = Modifier
            .width(78.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioObsidian)
            .border(0.75.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = track.name,
            style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold, fontSize = 9.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(modifier = Modifier.weight(1f).padding(vertical = 6.dp), contentAlignment = Alignment.BottomCenter) {
            VuBar(peak = peak, modifier = Modifier.width(12.dp).fillMaxHeight())
        }
        Text("${(track.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 9.sp))
        Slider(
            value = track.volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1.4f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.height(22.dp)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (track.muted) RecordRed.copy(alpha = 0.3f) else StudioPanel)
                    .clickable(onClick = onToggleMute),
                contentAlignment = Alignment.Center
            ) {
                Text("M", style = MaterialTheme.typography.labelSmall.copy(color = if (track.muted) RecordRed else TextMuted, fontSize = 9.sp))
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (track.soloed) ElectricAmber.copy(alpha = 0.3f) else StudioPanel)
                    .clickable(onClick = onToggleSolo),
                contentAlignment = Alignment.Center
            ) {
                Text("S", style = MaterialTheme.typography.labelSmall.copy(color = if (track.soloed) ElectricAmber else TextMuted, fontSize = 9.sp))
            }
        }
    }
}

@Composable
private fun ChannelStrip(
    channel: Channel,
    peak: Float,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit
) {
    val chColor = Color(channel.colorHex)
    Column(
        modifier = Modifier
            .width(78.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) StudioElevated else StudioObsidian)
            .border(if (isSelected) 1.5.dp else 0.75.dp, if (isSelected) chColor else StudioBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = channel.name,
            style = MaterialTheme.typography.labelSmall.copy(color = chColor, fontWeight = FontWeight.Bold, fontSize = 9.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        // Compact insert FX slot indicators
        val fx = channel.fx
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            InsertBadge("F", fx.filterEnabled, StudioTeal)
            InsertBadge("R", fx.reverbEnabled, Color(0xFF818CF8))
            InsertBadge("D", fx.delayEnabled, ElectricAmber)
            InsertBadge("C", fx.compressorEnabled, PlayGreen)
        }
        Box(
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            VuBar(peak = peak, modifier = Modifier.width(12.dp).fillMaxHeight())
        }
        val panTag = if (fx.pan < -0.05f) "L${(-fx.pan * 100).toInt()}" else if (fx.pan > 0.05f) "R${(fx.pan * 100).toInt()}" else "C"
        Text("${(fx.volume * 100).toInt()}% • $panTag", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 8.sp))
        Slider(
            value = channel.fx.volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1.2f,
            colors = SliderDefaults.colors(thumbColor = chColor, activeTrackColor = chColor),
            modifier = Modifier.height(22.dp).testTag("mixer_vol_${channel.name}")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (channel.muted) RecordRed.copy(alpha = 0.3f) else StudioPanel)
                    .clickable(onClick = onToggleMute),
                contentAlignment = Alignment.Center
            ) {
                Text("M", style = MaterialTheme.typography.labelSmall.copy(color = if (channel.muted) RecordRed else TextMuted, fontSize = 9.sp))
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (channel.soloed) ElectricAmber.copy(alpha = 0.3f) else StudioPanel)
                    .clickable(onClick = onToggleSolo),
                contentAlignment = Alignment.Center
            ) {
                Text("S", style = MaterialTheme.typography.labelSmall.copy(color = if (channel.soloed) ElectricAmber else TextMuted, fontSize = 9.sp))
            }
        }
    }
}

@Composable
private fun VuBar(peak: Float, modifier: Modifier = Modifier) {
    val p = peak.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0xFF0A0C10))
            .border(0.5.dp, StudioBorder, RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(p)
                .background(
                    Brush.verticalGradient(listOf(RecordRed, MeterYellow, PlayGreen))
                )
        )
    }
}

@Composable
private fun FxCard(title: String, accent: Color, content: @Composable () -> Unit) {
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
private fun FxToggleCard(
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
            Text(title, style = MaterialTheme.typography.labelSmall.copy(color = if (enabled) accent else TextMuted, fontWeight = FontWeight.Bold))
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = accent)
            )
        }
        if (enabled) {
            Spacer(Modifier.height(4.dp))
            content()
        }
    }
}

@Composable
private fun FxSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary), modifier = Modifier.width(58.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f).height(26.dp)
        )
        Text(readout, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.width(54.dp))
    }
}

@Composable
private fun InsertBadge(letter: String, active: Boolean, color: Color) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (active) color.copy(alpha = 0.25f) else Color(0xFF0E1117))
            .border(
                width = 0.75.dp,
                color = if (active) color else StudioBorder,
                shape = RoundedCornerShape(3.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (active) color else TextMuted,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

