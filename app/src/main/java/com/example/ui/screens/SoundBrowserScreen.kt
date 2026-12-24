package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DawProject
import com.example.data.model.GenrePreset
import com.example.data.model.InstrumentType
import com.example.data.model.SoundCategory
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.ElectricAmberSoft
import com.example.ui.theme.RecordRed
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ReferenceUiState

private val BROWSER_CHIPS = listOf(
    "All", "Favorites", "Drums", "Amapiano", "Log Drums", "Piano", "Bass",
    "Percussion", "Synths", "Pads", "Vocals", "Effects", "User Samples"
)

@Composable
fun SoundBrowserScreen(
    project: DawProject,
    referenceState: ReferenceUiState,
    onAudition: (InstrumentType) -> Unit,
    onAddChannel: (InstrumentType) -> Unit,
    onReplaceSelected: (InstrumentType) -> Unit,
    onToggleFavorite: (InstrumentType) -> Unit,
    onLoadPreset: (GenrePreset) -> Unit,
    onAnalyzeReference: (Uri, String) -> Unit,
    onApplyReferenceBpm: (Int) -> Unit,
    onImportSample: (Uri, String) -> Unit = { _, _ -> },
    onOpenVocalStudio: () -> Unit = {},
    onOpenEffects: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedChip by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            } ?: "Reference Audio"
            onAnalyzeReference(uri, name)
        }
    }

    val sampleImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            } ?: "Imported Sample.wav"
            onImportSample(uri, name)
        }
    }

    val q = searchQuery.trim().lowercase()
    val filtered = InstrumentType.entries.filter { type ->
        val matchesQuery = q.isEmpty() ||
            type.displayName.lowercase().contains(q) ||
            type.description.lowercase().contains(q) ||
            type.shortCode.lowercase().contains(q) ||
            type.category.label.lowercase().contains(q)
        val matchesChip = when (selectedChip) {
            "All" -> true
            "Favorites" -> type in project.favoriteSounds
            "Drums" -> type.category == SoundCategory.DRUMS || type.name.contains("DRILL_HAT")
            "Amapiano" -> type.category == SoundCategory.AMAPIANO || type.name.contains("AMAPIANO")
            "Log Drums" -> type.name.contains("LOG_DRUM")
            "Piano" -> type.category == SoundCategory.KEYS
            "Bass" -> type.category == SoundCategory.BASS || type.name.contains("808")
            "Percussion" -> type.name.contains("SHAKER") || type.name.contains("CONGA") || type.name.contains("HAT") || type.name.contains("CLAP")
            "Synths" -> type.name.contains("SYNTH") || type.name.contains("GUITAR")
            "Pads" -> type.name.contains("PAD") || type.name.contains("STRINGS")
            "Vocals", "Effects", "User Samples" -> false
            else -> true
        }
        matchesQuery && matchesChip
    }

    val allUserTakes = remember(project.vocalTracks) {
        project.vocalTracks.flatMap { vt -> vt.takes.map { tk -> vt.name to tk } }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        val isWideBrowser = maxWidth >= 560.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideBrowser) {
                // Left sidebar: Search, Import WAV, Vertical Category List
                Column(
                    modifier = Modifier
                        .width(208.dp)
                        .fillMaxHeight()
                        .background(StudioPanel)
                        .border(0.5.dp, StudioBorder)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search sounds...", color = TextMuted) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(16.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear Search", tint = TextMuted, modifier = Modifier.size(15.dp))
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricAmber,
                            unfocusedBorderColor = StudioBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedContainerColor = StudioObsidian,
                            unfocusedContainerColor = StudioObsidian
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("sound_browser_search")
                    )
                    Surface(
                        onClick = { sampleImportLauncher.launch(arrayOf("audio/wav", "audio/x-wav", "audio/*")) },
                        shape = RoundedCornerShape(8.dp),
                        color = ElectricAmberSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .border(1.dp, ElectricAmber.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                            .testTag("import_sample_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = "Import WAV Sample", tint = ElectricAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import WAV", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold))
                        }
                    }
                    Text("CATEGORIES", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(BROWSER_CHIPS) { chip ->
                            val sel = selectedChip == chip
                            val accent = if (chip == "Favorites") RecordRed else StudioTeal
                            Surface(
                                onClick = { selectedChip = chip },
                                shape = RoundedCornerShape(8.dp),
                                color = if (sel) accent.copy(alpha = 0.2f) else StudioObsidian,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .border(0.75.dp, if (sel) accent else StudioBorder.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            ) {
                                Text(
                                    text = chip,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (sel) accent else TextSecondary,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(StudioObsidian),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isWideBrowser) {
                    // Portrait fallback: Search Bar & Horizontal Chips
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search drums, log drums, piano...", color = TextMuted) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear Search", tint = TextMuted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricAmber,
                                    unfocusedBorderColor = StudioBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    focusedContainerColor = StudioPanel,
                                    unfocusedContainerColor = StudioPanel
                                ),
                                modifier = Modifier.weight(1f).testTag("sound_browser_search")
                            )
                            Surface(
                                onClick = { sampleImportLauncher.launch(arrayOf("audio/wav", "audio/x-wav", "audio/*")) },
                                shape = RoundedCornerShape(10.dp),
                                color = ElectricAmberSoft,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(54.dp)
                                    .border(1.dp, ElectricAmber.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                                    .testTag("import_sample_button")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.UploadFile, contentDescription = "Import WAV Sample", tint = ElectricAmber, modifier = Modifier.size(18.dp))
                                    Text("Import", style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber, fontWeight = FontWeight.Bold))
                                }
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BROWSER_CHIPS.forEach { chip ->
                                FilterChipPill(chip, selectedChip == chip, if (chip == "Favorites") RecordRed else StudioTeal) {
                                    selectedChip = chip
                                }
                            }
                        }
                    }
                }

        // Special views for Vocals, Effects & User Samples
        if (selectedChip == "Vocals") {
            item {
                BrowserRedirectCard(
                    title = "VOCAL RECORDING & PRESETS",
                    description = "Record lead, backing, harmony & ad-lib vocals with Soulful Amapiano, Emotional Rap, Melodic Rap & Drill presets.",
                    cta = "Open Vocal Studio",
                    accent = RecordRed,
                    onClick = onOpenVocalStudio
                )
            }
        } else if (selectedChip == "Effects") {
            item {
                BrowserRedirectCard(
                    title = "STUDIO EFFECTS RACK",
                    description = "Open Parametric EQ, Filter, Stereo Reverb, Sync Delay, Saturation, Compressor, De-Esser & Mastering Chain.",
                    cta = "Open FX Rack",
                    accent = ElectricAmber,
                    onClick = onOpenEffects
                )
            }
        } else if (selectedChip == "User Samples") {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("IMPORTED & RECORDED SAMPLES (${allUserTakes.size})", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold))
                    OutlinedButton(onClick = { sampleImportLauncher.launch(arrayOf("audio/wav", "audio/x-wav", "audio/*")) }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import WAV")
                    }
                }
            }
            if (allUserTakes.isEmpty()) {
                item {
                    BrowserRedirectCard(
                        title = "NO USER SAMPLES YET",
                        description = "Import an uncompressed PCM WAV sample from your phone or record a vocal take to use it on the Playlist timeline.",
                        cta = "Record Vocal Take",
                        accent = StudioTeal,
                        onClick = onOpenVocalStudio
                    )
                }
            } else {
                items(allUserTakes, key = { it.second.id }) { (trackName, take) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioPanel)
                            .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenVocalStudio)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.AudioFile, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(take.name, style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary))
                            Text("$trackName • ${"%.1f".format(take.durationMs / 1000f)}s • ${take.sampleRate / 1000} kHz", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                        }
                        Icon(Icons.Default.Mic, contentDescription = null, tint = ElectricAmber, modifier = Modifier.size(18.dp))
                    }
                }
            }
        } else {
            // Matching Instruments & Synth Library Rows
            items(filtered, key = { it.name }) { type ->
                val col = Color(type.defaultColor)
                val isFav = type in project.favoriteSounds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioPanel)
                        .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
                        .clickable { onAudition(type) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(col.copy(alpha = 0.2f))
                            .border(1.dp, col.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Preview ${type.displayName}", tint = col, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(type.displayName, style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary))
                        Text(type.description, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary), maxLines = 1)
                    }
                    IconButton(onClick = { onToggleFavorite(type) }) {
                        Icon(
                            imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite ${type.displayName}",
                            tint = if (isFav) RecordRed else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { onReplaceSelected(type) }) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Load onto selected channel", tint = StudioTeal, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onAddChannel(type) }) {
                        Icon(Icons.Default.Add, contentDescription = "Add new channel", tint = ElectricAmber, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Genre Starter Presets Strip
        item {
            Spacer(Modifier.height(4.dp))
            Text("GENRE STARTER PRESETS", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GenrePreset.entries.forEach { preset ->
                    val col = Color(preset.accentHex)
                    Surface(
                        onClick = { onLoadPreset(preset) },
                        shape = RoundedCornerShape(10.dp),
                        color = StudioPanel,
                        modifier = Modifier
                            .width(156.dp)
                            .border(1.dp, col.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(preset.title, style = MaterialTheme.typography.titleSmall.copy(color = col))
                            Text("${preset.defaultBpm} BPM • ${preset.defaultKey} ${preset.defaultScale.label}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                            Spacer(Modifier.height(2.dp))
                            Text(preset.subtitle, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary), maxLines = 2)
                        }
                    }
                }
            }
        }

        // Reference Audio Analyzer Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioPanel)
                    .border(1.dp, StudioTeal.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(20.dp))
                    Text("REFERENCE AUDIO ANALYZER", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal, fontWeight = FontWeight.Bold))
                }
                Text(
                    "Analyze tempo, energy, mood, and brightness of an audio file you own to inspire original arrangements.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
                Button(
                    onClick = { audioPicker.launch(arrayOf("audio/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioTeal, contentColor = StudioObsidian),
                    modifier = Modifier.testTag("pick_reference_audio_button")
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Analyze Reference File")
                }

                when (referenceState) {
                    is ReferenceUiState.Analyzing -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = StudioTeal)
                        Spacer(Modifier.width(8.dp))
                        Text("Extracting tempo & energy profile...", style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary))
                    }
                    is ReferenceUiState.Ready -> {
                        val r = referenceState.result
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioObsidian)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(r.fileName, style = MaterialTheme.typography.titleSmall.copy(color = ElectricAmber))
                            Text("Tempo: ~${r.estimatedBpm} BPM • Duration: ${r.durationSeconds.toInt()}s", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                            Text("Mood: ${r.moodEstimate} • Energy: ${r.energyLevel}", style = MaterialTheme.typography.bodySmall.copy(color = StudioTeal))
                            Text("Tone: ${r.brightnessEstimate}", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                            Text(r.arrangementTip, style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary))
                            Button(
                                onClick = { onApplyReferenceBpm(r.estimatedBpm) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricAmber, contentColor = StudioObsidian),
                                modifier = Modifier.padding(top = 4.dp)
                            ) { Text("Use ${r.estimatedBpm} BPM") }
                        }
                    }
                    is ReferenceUiState.Error -> Text(referenceState.message, style = MaterialTheme.typography.bodySmall.copy(color = RecordRed))
                    ReferenceUiState.Idle -> {}
                }
            }
        }
        }
        }
    }
}

@Composable
private fun BrowserRedirectCard(
    title: String,
    description: String,
    cta: String,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioPanel)
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold))
        Text(description, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = StudioObsidian)
        ) {
            Text(cta, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) color.copy(alpha = 0.22f) else StudioElevated,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, if (selected) color else StudioBorder, RoundedCornerShape(8.dp))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) color else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}
