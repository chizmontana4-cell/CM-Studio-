package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.ExportFormat
import com.example.audio.ExportScope
import com.example.data.db.ProjectSummary
import com.example.data.model.DawProject
import com.example.data.model.GenrePreset
import com.example.ui.theme.ElectricAmber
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
import com.example.viewmodel.ExportUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsSheet(
    currentProject: DawProject,
    projects: List<ProjectSummary>,
    onCreateEmpty: (String, Int, String, com.example.data.model.ScaleType) -> Unit,
    onCreateNew: (GenrePreset, String) -> Unit,
    onOpenProject: (String) -> Unit,
    onDuplicateProject: (String) -> Unit,
    onRenameCurrent: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onImportJson: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showNewEmptyDialog by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProjectSummary?>(null) }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportJson(uri)
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioPanel
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Studio Hero Banner Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.studio_hero_banner_1798069405965),
                    contentDescription = "CM Studio Hardware Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(124.dp)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, StudioObsidian.copy(alpha = 0.88f))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("CM STUDIO", style = MaterialTheme.typography.headlineSmall.copy(color = TextPrimary))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(12.dp))
                            Text("Private Local Workspace • Autosave On", style = MaterialTheme.typography.labelSmall.copy(color = StudioTeal))
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                    }
                }
            }

            // Action row: New Empty Project (default) + Demo Templates + Rename + Import
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showNewEmptyDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricAmber, contentColor = StudioObsidian),
                    modifier = Modifier.weight(1.2f).testTag("new_project_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Project")
                }
                OutlinedButton(
                    onClick = { showTemplatesDialog = true },
                    modifier = Modifier.weight(1f).testTag("demo_templates_button")
                ) {
                    Text("Demos")
                }
                OutlinedButton(
                    onClick = { showRenameDialog = true }
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Rename Project", modifier = Modifier.size(16.dp))
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = "Import JSON Backup", modifier = Modifier.size(16.dp))
                }
            }

            Text("SAVED PROJECTS (${projects.size})", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold))

            if (projects.isEmpty()) {
                Text("No saved projects yet. Tap New Beat to start.", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
            } else {
                projects.forEach { p ->
                    val isCurrent = p.id == currentProject.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isCurrent) StudioElevated else StudioObsidian)
                            .border(
                                width = if (isCurrent) 1.5.dp else 0.75.dp,
                                color = if (isCurrent) ElectricAmber else StudioBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                onOpenProject(p.id)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = if (isCurrent) ElectricAmber else StudioTeal,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p.name,
                                style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary)
                            )
                            Text(
                                text = "${p.genre} • ${p.bpm} BPM • ${dateFmt.format(Date(p.updatedAt))}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                            )
                        }
                        IconButton(onClick = { onDuplicateProject(p.id) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { pendingDelete = p }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = RecordRed.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showNewEmptyDialog) {
        var name by remember { mutableStateOf("") }
        var bpm by remember { mutableStateOf(112) }
        var selectedKey by remember { mutableStateOf("F") }
        AlertDialog(
            onDismissRequest = { showNewEmptyDialog = false },
            containerColor = StudioPanel,
            title = { Text("New Empty Project", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Creates a completely blank workspace with no demo tracks, notes, or clips.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Project name") },
                        placeholder = { Text("e.g. Late Night Session") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricAmber,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("empty_project_name_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tempo: $bpm BPM", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(92, 112, 128, 142).forEach { presetBpm ->
                                Surface(
                                    onClick = { bpm = presetBpm },
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (bpm == presetBpm) ElectricAmber.copy(alpha = 0.25f) else StudioObsidian,
                                    modifier = Modifier.border(1.dp, if (bpm == presetBpm) ElectricAmber else StudioBorder, RoundedCornerShape(6.dp))
                                ) {
                                    Text("$presetBpm", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                                }
                            }
                        }
                    }
                    Text("Root Key:", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("C", "D", "E", "F", "G", "A", "B").forEach { key ->
                            Surface(
                                onClick = { selectedKey = key },
                                shape = RoundedCornerShape(6.dp),
                                color = if (selectedKey == key) StudioTeal.copy(alpha = 0.25f) else StudioObsidian,
                                modifier = Modifier.border(1.dp, if (selectedKey == key) StudioTeal else StudioBorder, RoundedCornerShape(6.dp))
                            ) {
                                Text(key, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateEmpty(name.ifBlank { "Untitled Project" }, bpm, selectedKey, com.example.data.model.ScaleType.MINOR)
                        showNewEmptyDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricAmber, contentColor = StudioObsidian),
                    modifier = Modifier.testTag("confirm_create_empty_project")
                ) { Text("Create Blank") }
            },
            dismissButton = {
                TextButton(onClick = { showNewEmptyDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showTemplatesDialog) {
        var name by remember { mutableStateOf("") }
        var selectedPreset by remember { mutableStateOf(GenrePreset.SOULFUL_AMAPIANO) }
        AlertDialog(
            onDismissRequest = { showTemplatesDialog = false },
            containerColor = StudioPanel,
            title = { Text("Load Demo Template", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Optional pre-arranged demo sessions to explore or remix.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Session name (optional)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricAmber,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GenrePreset.entries.forEach { preset ->
                            val sel = preset == selectedPreset
                            Surface(
                                onClick = { selectedPreset = preset },
                                shape = RoundedCornerShape(8.dp),
                                color = if (sel) Color(preset.accentHex).copy(alpha = 0.25f) else StudioObsidian,
                                modifier = Modifier.border(1.dp, if (sel) Color(preset.accentHex) else StudioBorder, RoundedCornerShape(8.dp))
                            ) {
                                Text(preset.title, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary), modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateNew(selectedPreset, name.ifBlank { "${selectedPreset.title} Demo" })
                    showTemplatesDialog = false
                    onDismiss()
                }) { Text("Load Demo") }
            },
            dismissButton = {
                TextButton(onClick = { showTemplatesDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRenameDialog) {
        var newName by remember { mutableStateOf(currentProject.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = StudioPanel,
            title = { Text("Rename Project", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricAmber,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameCurrent(newName)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = StudioPanel,
            title = { Text("Delete Project?", color = TextPrimary) },
            text = { Text("Delete \"${target.name}\" permanently from this device?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProject(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RecordRed, contentColor = TextPrimary)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    project: DawProject,
    exportState: ExportUiState,
    onExportToUri: (Uri, ExportFormat, ExportScope) -> Unit,
    onResetState: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedScope by remember { mutableStateOf(ExportScope.MASTERED) }
    var pendingFormat by remember { mutableStateOf(ExportFormat.WAV_24) }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            onExportToUri(uri, pendingFormat, selectedScope)
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            onResetState()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = StudioPanel
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("EXPORT MASTER, STEMS & MIDI", style = MaterialTheme.typography.titleMedium.copy(color = StudioTeal))
                    Text("${project.name} • ${project.bpm} BPM • ${project.totalBars} bars • ${project.vocalTracks.size} vocal tracks", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                }
                IconButton(onClick = {
                    onResetState()
                    onDismiss()
                }) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextMuted)
                }
            }

            Text("EXPORT SCOPE", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontWeight = FontWeight.Bold))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExportScope.entries.forEach { scope ->
                    val sel = scope == selectedScope
                    Surface(
                        onClick = { selectedScope = scope },
                        shape = RoundedCornerShape(8.dp),
                        color = if (sel) ElectricAmber.copy(alpha = 0.2f) else StudioObsidian,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(if (sel) 1.5.dp else 0.75.dp, if (sel) ElectricAmber else StudioBorder, RoundedCornerShape(8.dp))
                            .testTag("scope_${scope.name.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text(
                                text = scope.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (sel) ElectricAmber else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
            Text(
                text = selectedScope.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
            )

            ExportFormat.entries.forEach { fmt ->
                val isMaster24 = fmt == ExportFormat.WAV_24
                Surface(
                    onClick = {
                        pendingFormat = fmt
                        val scopeTag = selectedScope.name.lowercase()
                        val safeName = project.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "cm_song" }
                        saveFileLauncher.launch("${safeName}_${scopeTag}.${fmt.ext}")
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = StudioObsidian,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(if (isMaster24) 1.5.dp else 1.dp, if (isMaster24) ElectricAmber.copy(alpha = 0.8f) else StudioBorder, RoundedCornerShape(10.dp))
                        .testTag("export_${fmt.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.FileDownload,
                            contentDescription = null,
                            tint = if (isMaster24 || fmt == ExportFormat.WAV) ElectricAmber else StudioTeal,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fmt.label, style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary))
                            Text(fmt.note, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                        }
                    }
                }
            }

            Text(
                text = "Note: Android natively encodes M4A AAC (192 kbps) for compact sharing instead of MP3, alongside uncompressed 16-bit & 24-bit PCM WAV masters.",
                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
            )

            when (exportState) {
                is ExportUiState.Rendering -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Rendering ${exportState.format.label}... ${(exportState.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(color = ElectricAmber)
                        )
                        LinearProgressIndicator(
                            progress = { exportState.progress },
                            color = ElectricAmber,
                            trackColor = StudioBorder,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                is ExportUiState.Done -> {
                    val kb = (exportState.bytesWritten / 1024L).coerceAtLeast(1L)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(PlayGreen.copy(alpha = 0.16f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PlayGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Exported ${exportState.scope.label} as ${exportState.format.label} (${kb} KB).",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary)
                        )
                    }
                }
                is ExportUiState.Error -> {
                    Text(exportState.message, style = MaterialTheme.typography.bodySmall.copy(color = RecordRed))
                }
                ExportUiState.Idle -> {}
            }
        }
    }
}
