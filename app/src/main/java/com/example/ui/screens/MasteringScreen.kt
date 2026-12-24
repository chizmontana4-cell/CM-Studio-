package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.MixAnalysisReport
import com.example.audio.TransportSnapshot
import com.example.data.model.DawProject
import com.example.data.model.LoudnessTarget
import com.example.data.model.MasteringSettings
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
fun MasteringScreen(
    project: DawProject,
    transport: TransportSnapshot,
    analysis: MixAnalysisReport?,
    isAnalyzing: Boolean,
    onUpdateMastering: (MasteringSettings) -> Unit,
    onToggleAB: () -> Unit,
    onAnalyzeSong: () -> Unit,
    onAiMixAndMaster: () -> Unit,
    onExportMaster: () -> Unit
) {
    val m = project.mastering
    val isMasterActive = m.enabled && !m.bypassedForAB

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + A/B Comparison Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(22.dp))
                Column {
                    Text("MASTERING ENGINE", style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary))
                    Text(
                        if (isMasterActive) "Processing Live • Target ${m.targetLufs.toInt()} LUFS" else "Bypassed (Raw Unmastered Mix)",
                        style = MaterialTheme.typography.labelSmall.copy(color = if (isMasterActive) PlayGreen else MeterYellow, fontSize = 10.sp)
                    )
                }
            }
            Surface(
                onClick = onToggleAB,
                shape = RoundedCornerShape(8.dp),
                color = if (m.bypassedForAB) MeterYellow.copy(alpha = 0.22f) else PlayGreen.copy(alpha = 0.18f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .border(1.dp, if (m.bypassedForAB) MeterYellow else PlayGreen, RoundedCornerShape(8.dp))
                    .testTag("master_ab_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.CompareArrows,
                        contentDescription = "A/B Compare Master",
                        tint = if (m.bypassedForAB) MeterYellow else PlayGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (m.bypassedForAB) "RAW" else "MASTER",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (m.bypassedForAB) MeterYellow else PlayGreen,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        // Live Stereo Peak Meter + Loudness / Diagnostics Dashboard
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(StudioPanel)
                .border(0.75.dp, if (transport.masterClipping) RecordRed else StudioBorder, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("OUTPUT METERS & LOUDNESS", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold))
                if (transport.masterClipping) {
                    Surface(color = RecordRed.copy(alpha = 0.25f), shape = RoundedCornerShape(4.dp)) {
                        Text("CLIP", style = MaterialTheme.typography.labelSmall.copy(color = RecordRed, fontWeight = FontWeight.Bold), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            MeterBarRow("L", transport.masterPeakL)
            MeterBarRow("R", transport.masterPeakR)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = "LUFS",
                    value = analysis?.let { "${"%.1f".format(it.integratedLufs)}" } ?: "--",
                    sub = "Target ${m.targetLufs.toInt()}",
                    accent = ElectricAmber,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "TRUE PEAK",
                    value = analysis?.let { "${"%.1f".format(it.truePeakDb)}" } ?: "--",
                    sub = "dBFS",
                    accent = if ((analysis?.clippedSamples ?: 0) > 0) RecordRed else PlayGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "WIDTH",
                    value = analysis?.let { "${(it.stereoWidthRatio * 100).toInt()}%" } ?: "--",
                    sub = "M/S ratio",
                    accent = StudioTeal,
                    modifier = Modifier.weight(1f)
                )
            }

            if (analysis != null) {
                Text("SPECTRAL BALANCE (LOW / MID / HIGH)", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                Row(modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
                    val lowW = analysis.lowEnergyRatio.coerceAtLeast(0.05f)
                    val midW = analysis.midEnergyRatio.coerceAtLeast(0.05f)
                    val highW = analysis.highEnergyRatio.coerceAtLeast(0.05f)
                    Box(modifier = Modifier.weight(lowW).fillMaxSize().background(ElectricAmber))
                    Box(modifier = Modifier.weight(midW).fillMaxSize().background(StudioTeal))
                    Box(modifier = Modifier.weight(highW).fillMaxSize().background(Color(0xFFA855F7)))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Low ${(analysis.lowEnergyRatio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontSize = 10.sp))
                    Text("Mid ${(analysis.midEnergyRatio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal, fontSize = 10.sp))
                    Text("High ${(analysis.highEnergyRatio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFA855F7), fontSize = 10.sp))
                }
                if (project.vocalTracks.isNotEmpty()) {
                    Text(
                        "Vocal-to-Beat Balance: ${"%+.1f".format(analysis.vocalToBeatBalanceDb)} dB • Clips: ${analysis.clippedSamples}",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                    )
                }
            }

            // Analyze & AI Mix & Master action buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onAnalyzeSong,
                    enabled = !isAnalyzing,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("analyze_song_button")
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(color = StudioTeal, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Default.Analytics, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(if (isAnalyzing) "Scanning..." else "Analyze Song", color = StudioTeal, maxLines = 1)
                }
                Button(
                    onClick = onAiMixAndMaster,
                    enabled = !isAnalyzing,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricAmber, contentColor = StudioObsidian),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("ai_mix_master_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("AI Mix & Master", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        // Issues & Recommendations (when scanned)
        if (analysis != null && analysis.issues.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioPanel)
                    .border(0.75.dp, StudioTeal.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("ACOUSTIC DIAGNOSTICS", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal, fontWeight = FontWeight.Bold))
                analysis.issues.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary)) }
                if (analysis.recommendations.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("RECOMMENDED ACTIONS", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold))
                    analysis.recommendations.forEach { Text("→ $it", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)) }
                }
            }
        }

        // Loudness Target Chips
        Text("LOUDNESS TARGET", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LoudnessTarget.entries.forEach { target ->
                val selected = m.targetLufs == target.targetLufs
                Surface(
                    onClick = {
                        onUpdateMastering(
                            m.copy(
                                targetLufs = target.targetLufs,
                                limiterCeilingDb = target.ceilingDb
                            )
                        )
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) ElectricAmberSoft else StudioPanel,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(if (selected) 1.5.dp else 0.75.dp, if (selected) ElectricAmber else StudioBorder, RoundedCornerShape(8.dp))
                        .testTag("loudness_target_${target.name.lowercase()}")
                ) {
                    Text(
                        text = target.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (selected) ElectricAmber else TextPrimary,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Master Chain Enable + 3-Band Mastering EQ
        MasterCard(title = "3-BAND MASTERING EQ", accent = StudioTeal, enabled = m.enabled, onToggle = { onUpdateMastering(m.copy(enabled = it)) }) {
            MasterSliderRow("Low", m.eqLowDb, -6f..6f, formatMasterDb(m.eqLowDb), StudioTeal) { onUpdateMastering(m.copy(eqLowDb = it)) }
            MasterSliderRow("Mid", m.eqMidDb, -6f..6f, formatMasterDb(m.eqMidDb), StudioTeal) { onUpdateMastering(m.copy(eqMidDb = it)) }
            MasterSliderRow("High", m.eqHighDb, -6f..6f, formatMasterDb(m.eqHighDb), StudioTeal) { onUpdateMastering(m.copy(eqHighDb = it)) }
        }

        // 3-Band Multiband Compression
        MasterCard(
            title = "3-BAND MULTIBAND COMPRESSION",
            accent = Color(0xFFA855F7),
            enabled = m.multibandEnabled,
            onToggle = { onUpdateMastering(m.copy(multibandEnabled = it)) }
        ) {
            MasterSliderRow("Low", m.mbLowGainDb, -6f..6f, formatMasterDb(m.mbLowGainDb), Color(0xFFA855F7)) { onUpdateMastering(m.copy(mbLowGainDb = it)) }
            MasterSliderRow("Mid", m.mbMidGainDb, -6f..6f, formatMasterDb(m.mbMidGainDb), Color(0xFFA855F7)) { onUpdateMastering(m.copy(mbMidGainDb = it)) }
            MasterSliderRow("High", m.mbHighGainDb, -6f..6f, formatMasterDb(m.mbHighGainDb), Color(0xFFA855F7)) { onUpdateMastering(m.copy(mbHighGainDb = it)) }
        }

        // M/S Stereo Width & True-Peak Limiter
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(StudioPanel)
                .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("M/S STEREO IMAGING & LIMITER", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold))
            MasterSliderRow("Width", m.stereoWidth, 0.5f..1.6f, "${(m.stereoWidth * 100).toInt()}%", StudioTeal) { onUpdateMastering(m.copy(stereoWidth = it)) }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("True-Peak Limiter", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                Switch(
                    checked = m.limiterEnabled,
                    onCheckedChange = { onUpdateMastering(m.copy(limiterEnabled = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = StudioObsidian, checkedTrackColor = PlayGreen)
                )
            }
            if (m.limiterEnabled) {
                MasterSliderRow("Drive", m.limiterDriveDb, 0f..10f, "+${"%.1f".format(m.limiterDriveDb)} dB", ElectricAmber) { onUpdateMastering(m.copy(limiterDriveDb = it)) }
                MasterSliderRow("Ceiling", m.limiterCeilingDb, -3f..0f, "${"%.1f".format(m.limiterCeilingDb)} dB", PlayGreen) { onUpdateMastering(m.copy(limiterCeilingDb = it)) }
            }
        }

        // Export Master CTA
        Button(
            onClick = onExportMaster,
            colors = ButtonDefaults.buttonColors(containerColor = StudioTeal, contentColor = StudioObsidian),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_master_button")
        ) {
            Icon(Icons.Default.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Export 24-bit Master / WAV / M4A", fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MeterBarRow(label: String, peak: Float) {
    val p = peak.coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontWeight = FontWeight.Bold), modifier = Modifier.width(14.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF0A0C10))
                .border(0.5.dp, StudioBorder, RoundedCornerShape(4.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(p)
                    .height(8.dp)
                    .background(Brush.horizontalGradient(listOf(PlayGreen, MeterYellow, RecordRed)))
            )
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, sub: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StudioObsidian)
            .border(0.75.dp, StudioBorder, RoundedCornerShape(8.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
        Text(value, style = MaterialTheme.typography.titleMedium.copy(color = accent, fontWeight = FontWeight.Bold))
        Text(sub, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.sp))
    }
}

@Composable
private fun MasterCard(
    title: String,
    accent: Color,
    enabled: Boolean,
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
            Text(title, style = MaterialTheme.typography.labelSmall.copy(color = if (enabled) accent else TextMuted, fontWeight = FontWeight.Bold))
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
private fun MasterSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary), modifier = Modifier.width(50.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.weight(1f).height(26.dp)
        )
        Text(readout, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.width(56.dp))
    }
}

private fun formatMasterDb(db: Float): String = if (db > 0.05f) "+${"%.1f".format(db)} dB" else "${"%.1f".format(db)} dB"
