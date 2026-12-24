package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiProposal
import com.example.ai.ChizAiService
import com.example.ai.ChizAiUiState
import com.example.ai.OfflineAction
import com.example.audio.AudioExporter
import com.example.audio.ExportFormat
import com.example.audio.RealTimeAudioEngine
import com.example.audio.ReferenceAnalysisResult
import com.example.audio.ReferenceAudioAnalyzer
import com.example.audio.TransportSnapshot
import com.example.data.db.CmStudioDatabase
import com.example.data.db.ProjectRepository
import com.example.data.db.ProjectSummary
import com.example.data.model.Channel
import com.example.data.model.ChannelFx
import com.example.data.model.DawJsonCodec
import com.example.data.model.DawProject
import com.example.data.model.GenrePreset
import com.example.data.model.GenrePresets
import com.example.data.model.InstrumentType
import com.example.data.model.LocalCompositionEngine
import com.example.data.model.MasterFx
import com.example.data.model.MidiNote
import com.example.data.model.MusicTheory
import com.example.data.model.Pattern
import com.example.data.model.PlaylistClip
import com.example.data.model.PlaylistTrack
import com.example.data.model.ScaleType
import com.example.data.model.SongSection
import com.example.data.model.StepEvent
import com.example.data.model.StudioTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

private const val TAG = "StudioViewModel"

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Rendering(val progress: Float, val format: ExportFormat) : ExportUiState
    data class Done(val format: ExportFormat, val bytesWritten: Long) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

sealed interface ReferenceUiState {
    data object Idle : ReferenceUiState
    data object Analyzing : ReferenceUiState
    data class Ready(val result: ReferenceAnalysisResult) : ReferenceUiState
    data class Error(val message: String) : ReferenceUiState
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProjectRepository(CmStudioDatabase.getInstance(application).projectDao())
    private val audioEngine = RealTimeAudioEngine()
    private val chizAiService = ChizAiService()

    val savedProjects: StateFlow<List<ProjectSummary>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transport: StateFlow<TransportSnapshot> = audioEngine.transportState

    private val _project = MutableStateFlow(GenrePresets.createProject(GenrePreset.SOULFUL_AMAPIANO, "Midnight Log Drum"))
    val project: StateFlow<DawProject> = _project.asStateFlow()

    private val _activeTab = MutableStateFlow(StudioTab.RACK)
    val activeTab: StateFlow<StudioTab> = _activeTab.asStateFlow()

    private val _selectedChannelId = MutableStateFlow<String?>(null)
    val selectedChannelId: StateFlow<String?> = _selectedChannelId.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _loopSongMode = MutableStateFlow(false)
    val loopSongMode: StateFlow<Boolean> = _loopSongMode.asStateFlow()

    private val _metronomeEnabled = MutableStateFlow(false)
    val metronomeEnabled: StateFlow<Boolean> = _metronomeEnabled.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _chizAiState = MutableStateFlow<ChizAiUiState>(ChizAiUiState.Idle)
    val chizAiState: StateFlow<ChizAiUiState> = _chizAiState.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _referenceState = MutableStateFlow<ReferenceUiState>(ReferenceUiState.Idle)
    val referenceState: StateFlow<ReferenceUiState> = _referenceState.asStateFlow()

    private val undoStack = ArrayDeque<DawProject>()
    private val redoStack = ArrayDeque<DawProject>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private var autosaveJob: Job? = null
    private var prePreviewProject: DawProject? = null

    init {
        viewModelScope.launch {
            val loaded = repository.loadLatestOrCreateStarter()
            setProjectDirect(loaded)
        }
    }

    private fun setProjectDirect(p: DawProject) {
        _project.value = p
        audioEngine.updateProject(p)
        if (_selectedChannelId.value == null || p.channels.none { it.id == _selectedChannelId.value }) {
            _selectedChannelId.value = p.channels.firstOrNull { !it.instrumentType.isDrum }?.id
                ?: p.channels.firstOrNull()?.id
        }
    }

    private fun commitEdit(transform: (DawProject) -> DawProject, recordUndo: Boolean = true) {
        val current = _project.value
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        if (updated == current) return
        if (recordUndo) {
            if (undoStack.size >= 40) undoStack.removeFirst()
            undoStack.addLast(current)
            redoStack.clear()
            updateUndoFlags()
        }
        _project.value = updated
        audioEngine.updateProject(updated)
        scheduleAutosave()
    }

    private fun updateUndoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(1800)
            repository.saveProject(_project.value, isAutosave = true)
        }
    }

    fun showToast(msg: String) {
        _statusBanner.value = msg
        viewModelScope.launch {
            delay(2600)
            if (_statusBanner.value == msg) _statusBanner.value = null
        }
    }

    // --- Navigation & Selection ---
    fun selectTab(tab: StudioTab) {
        _activeTab.value = tab
    }

    fun selectChannel(channelId: String) {
        _selectedChannelId.value = channelId
    }

    // --- Transport ---
    fun togglePlayPause() {
        if (transport.value.isPlaying) {
            audioEngine.pause()
        } else {
            audioEngine.updateProject(_project.value)
            audioEngine.play()
        }
    }

    fun stopPlayback() {
        audioEngine.stop()
        _isRecording.value = false
    }

    fun toggleRecord() {
        _isRecording.value = !_isRecording.value
        if (_isRecording.value && !transport.value.isPlaying) {
            audioEngine.play()
        }
    }

    fun toggleLoopMode() {
        _loopSongMode.value = !_loopSongMode.value
        audioEngine.setLoopSongMode(_loopSongMode.value)
        showToast(if (_loopSongMode.value) "Song Arrangement Loop" else "Pattern Loop")
    }

    fun toggleMetronome() {
        _metronomeEnabled.value = !_metronomeEnabled.value
        audioEngine.setMetronome(_metronomeEnabled.value)
    }

    fun setBpm(bpm: Int) {
        commitEdit({ it.copy(bpm = bpm.coerceIn(55, 200)) })
    }

    fun cycleTimeSignature() {
        commitEdit({
            val nextNum = when (it.timeSignatureNum) {
                4 -> 3
                3 -> 6
                else -> 4
            }
            it.copy(timeSignatureNum = nextNum)
        })
    }

    fun setKeyAndScale(rootKey: String, scale: ScaleType) {
        commitEdit({ it.copy(rootKey = rootKey, scale = scale) })
    }

    fun detectProjectScale() {
        val pat = _project.value.activePattern ?: return
        val allNotes = pat.notesByChannel.values.flatten()
        val (root, scale) = MusicTheory.detectScale(allNotes)
        setKeyAndScale(root, scale)
        showToast("Detected key: $root ${scale.label}")
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        redoStack.addLast(_project.value)
        updateUndoFlags()
        _project.value = prev
        audioEngine.updateProject(prev)
        scheduleAutosave()
        showToast("Undid last edit")
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(_project.value)
        updateUndoFlags()
        _project.value = next
        audioEngine.updateProject(next)
        scheduleAutosave()
        showToast("Redid edit")
    }

    // --- Live Audition & Recording ---
    fun previewChannel(channel: Channel, pitch: Int? = null, velocity: Float = 0.88f) {
        audioEngine.triggerPreview(channel, pitch, velocity)
        // Record quantized step/note if Record is armed & playing
        if (_isRecording.value && transport.value.isPlaying) {
            val step = transport.value.currentStep
            if (channel.instrumentType.isDrum) {
                setStep(channel.id, step, active = true, velocity = velocity)
            } else {
                addOrToggleNote(channel.id, pitch ?: channel.instrumentType.defaultPitch, step.toFloat(), 1f, velocity)
            }
        }
    }

    fun auditionInstrument(type: InstrumentType) {
        audioEngine.triggerInstrumentAudition(type)
    }

    // --- Channel Rack & Pattern Editing ---
    fun addChannel(type: InstrumentType, customName: String? = null) {
        val newCh = Channel(
            name = customName?.takeIf { it.isNotBlank() } ?: type.displayName,
            instrumentType = type
        )
        commitEdit({ it.copy(channels = it.channels + newCh) })
        _selectedChannelId.value = newCh.id
        audioEngine.triggerPreview(newCh)
        showToast("Added ${newCh.name}")
    }

    fun replaceSelectedChannelInstrument(type: InstrumentType) {
        val chId = _selectedChannelId.value ?: return
        commitEdit({ p ->
            p.copy(channels = p.channels.map {
                if (it.id == chId) it.copy(instrumentType = type, name = type.displayName, colorHex = type.defaultColor) else it
            })
        })
        audioEngine.triggerInstrumentAudition(type)
        showToast("Loaded ${type.displayName}")
    }

    fun removeChannel(channelId: String) {
        if (_project.value.channels.size <= 1) return
        commitEdit({ p ->
            p.copy(
                channels = p.channels.filterNot { it.id == channelId },
                patterns = p.patterns.map { pat ->
                    pat.copy(
                        stepsByChannel = pat.stepsByChannel - channelId,
                        notesByChannel = pat.notesByChannel - channelId
                    )
                }
            )
        })
        if (_selectedChannelId.value == channelId) {
            _selectedChannelId.value = _project.value.channels.firstOrNull()?.id
        }
    }

    fun toggleChannelMute(channelId: String) {
        commitEdit({ p ->
            p.copy(channels = p.channels.map { if (it.id == channelId) it.copy(muted = !it.muted) else it })
        }, recordUndo = false)
    }

    fun toggleChannelSolo(channelId: String) {
        commitEdit({ p ->
            p.copy(channels = p.channels.map { if (it.id == channelId) it.copy(soloed = !it.soloed) else it })
        }, recordUndo = false)
    }

    fun updateChannelFx(channelId: String, fx: ChannelFx) {
        commitEdit({ p ->
            p.copy(channels = p.channels.map { if (it.id == channelId) it.copy(fx = fx) else it })
        }, recordUndo = false)
    }

    fun updateChannelSynthParams(channelId: String, attack: Float, decay: Float, pitchSemi: Int) {
        commitEdit({ p ->
            p.copy(channels = p.channels.map {
                if (it.id == channelId) it.copy(attackScale = attack, decayScale = decay, pitchSemitones = pitchSemi) else it
            })
        }, recordUndo = false)
    }

    fun updateMasterFx(fx: MasterFx) {
        commitEdit({ it.copy(masterFx = fx) }, recordUndo = false)
    }

    fun toggleStep(channelId: String, stepIndex: Int) {
        val pat = _project.value.activePattern ?: return
        val existing = pat.stepsByChannel[channelId].orEmpty()
        val has = existing.any { it.stepIndex == stepIndex }
        setStep(channelId, stepIndex, active = !has, velocity = 0.85f)
        if (!has) {
            _project.value.channels.find { it.id == channelId }?.let { audioEngine.triggerPreview(it) }
        }
    }

    fun setStep(channelId: String, stepIndex: Int, active: Boolean, velocity: Float = 0.85f) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val current = pat.stepsByChannel[channelId].orEmpty().toMutableList()
            current.removeAll { it.stepIndex == stepIndex }
            if (active) current.add(StepEvent(stepIndex, velocity.coerceIn(0.15f, 1f)))
            val updatedPat = pat.copy(stepsByChannel = pat.stepsByChannel + (channelId to current.sortedBy { it.stepIndex }))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) updatedPat else it })
        })
    }

    fun setPatternSwing(swing: Float) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val updatedPat = pat.copy(swing = swing.coerceIn(0f, 0.45f))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) updatedPat else it })
        }, recordUndo = false)
    }

    fun variatePattern() {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val newSteps = pat.stepsByChannel.mapValues { (_, list) ->
                LocalCompositionEngine.variateSteps(list, pat.lengthSteps)
            }
            val updatedPat = pat.copy(stepsByChannel = newSteps)
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) updatedPat else it })
        })
        showToast("Generated groove variation")
    }

    fun selectPattern(patternId: String) {
        commitEdit({ it.copy(activePatternId = patternId) }, recordUndo = false)
    }

    fun addPattern() {
        val nextNum = _project.value.patterns.size + 1
        val pat = Pattern(name = "Pattern $nextNum", lengthSteps = 16)
        commitEdit({ it.copy(patterns = it.patterns + pat, activePatternId = pat.id) })
        showToast("Created ${pat.name}")
    }

    fun duplicateActivePattern() {
        val pat = _project.value.activePattern ?: return
        val copy = pat.copy(id = UUID.randomUUID().toString(), name = "${pat.name} B")
        commitEdit({ it.copy(patterns = it.patterns + copy, activePatternId = copy.id) })
        showToast("Duplicated pattern")
    }

    fun clearActiveChannelPattern(channelId: String) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val updatedPat = pat.copy(
                stepsByChannel = pat.stepsByChannel - channelId,
                notesByChannel = pat.notesByChannel - channelId
            )
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) updatedPat else it })
        })
    }

    // --- Piano Roll Editing ---
    fun addOrToggleNote(channelId: String, pitch: Int, startStep: Float, durationSteps: Float = 1f, velocity: Float = 0.85f) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val existing = pat.notesByChannel[channelId].orEmpty().toMutableList()
            val matchIdx = existing.indexOfFirst {
                it.pitch == pitch && startStep >= it.startStep && startStep < it.startStep + it.durationSteps
            }
            if (matchIdx >= 0) {
                existing.removeAt(matchIdx)
            } else {
                existing.add(MidiNote(pitch = pitch.coerceIn(28, 88), startStep = startStep, durationSteps = durationSteps, velocity = velocity))
            }
            val updatedPat = pat.copy(notesByChannel = pat.notesByChannel + (channelId to existing))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) updatedPat else it })
        })
    }

    fun updateNoteVelocity(channelId: String, noteId: String, velocity: Float) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val updated = pat.notesByChannel[channelId].orEmpty().map {
                if (it.id == noteId) it.copy(velocity = velocity.coerceIn(0.15f, 1f)) else it
            }
            val updatedPat = pat.copy(notesByChannel = pat.notesByChannel + (channelId to updated))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) updatedPat else it })
        }, recordUndo = false)
    }

    fun stampChord(channelId: String, rootPitch: Int, startStep: Float, voicing: MusicTheory.ChordVoicing) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val existing = pat.notesByChannel[channelId].orEmpty().toMutableList()
            voicing.offsets.forEach { off ->
                existing.add(MidiNote(pitch = (rootPitch + off).coerceIn(30, 86), startStep = startStep, durationSteps = 3.75f, velocity = 0.78f))
            }
            val updatedPat = pat.copy(notesByChannel = pat.notesByChannel + (channelId to existing))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) updatedPat else it })
        })
        _project.value.channels.find { it.id == channelId }?.let { audioEngine.triggerPreview(it, rootPitch) }
    }

    fun quantizeChannelNotes(channelId: String) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val quantized = pat.notesByChannel[channelId].orEmpty().map {
                it.copy(
                    startStep = it.startStep.roundToInt().toFloat(),
                    durationSteps = (it.durationSteps * 2f).roundToInt().coerceAtLeast(1) / 2f
                )
            }
            val updatedPat = pat.copy(notesByChannel = pat.notesByChannel + (channelId to quantized))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) updatedPat else it })
        })
        showToast("Quantized to 1/16 grid")
    }

    fun resizeLastNote(channelId: String, noteId: String, deltaSteps: Float) {
        commitEdit({ p ->
            val pat = p.activePattern ?: return@commitEdit p
            val updated = pat.notesByChannel[channelId].orEmpty().map {
                if (it.id == noteId) it.copy(durationSteps = (it.durationSteps + deltaSteps).coerceIn(0.5f, 8f)) else it
            }
            val updatedPat = pat.copy(notesByChannel = pat.notesByChannel + (channelId to updated))
            p.copy(patterns = p.patterns.map { if (it.id == pat.id) updatedPat else it })
        })
    }

    // --- Playlist Arrangement ---
    fun addPlaylistClip(trackId: String, startBar: Int, section: SongSection) {
        val pat = _project.value.activePattern ?: return
        val clip = PlaylistClip(
            trackId = trackId,
            patternId = pat.id,
            startBar = startBar.coerceIn(0, 60),
            lengthBars = 4,
            label = "${pat.name} (${section.label})",
            sectionType = section
        )
        commitEdit({ it.copy(playlistClips = it.playlistClips + clip) })
    }

    fun moveOrResizeClip(clipId: String, startBarDelta: Int = 0, lengthDelta: Int = 0) {
        commitEdit({ p ->
            p.copy(playlistClips = p.playlistClips.map { c ->
                if (c.id == clipId) {
                    c.copy(
                        startBar = (c.startBar + startBarDelta).coerceIn(0, 60),
                        lengthBars = (c.lengthBars + lengthDelta).coerceIn(1, 16)
                    )
                } else c
            })
        })
    }

    fun duplicateClip(clipId: String) {
        commitEdit({ p ->
            val src = p.playlistClips.find { it.id == clipId } ?: return@commitEdit p
            val dup = src.copy(id = UUID.randomUUID().toString(), startBar = src.startBar + src.lengthBars)
            p.copy(playlistClips = p.playlistClips + dup)
        })
    }

    fun removeClip(clipId: String) {
        commitEdit({ p -> p.copy(playlistClips = p.playlistClips.filterNot { it.id == clipId }) })
    }

    fun toggleTrackMute(trackId: String) {
        commitEdit({ p ->
            p.copy(playlistTracks = p.playlistTracks.map { if (it.id == trackId) it.copy(muted = !it.muted) else it })
        }, recordUndo = false)
    }

    fun toggleTrackSolo(trackId: String) {
        commitEdit({ p ->
            p.copy(playlistTracks = p.playlistTracks.map { if (it.id == trackId) it.copy(soloed = !it.soloed) else it })
        }, recordUndo = false)
    }

    fun addPlaylistTrack() {
        val next = _project.value.playlistTracks.size + 1
        val track = PlaylistTrack(name = "Track $next", colorHex = 0xFF38BDF8)
        commitEdit({ it.copy(playlistTracks = it.playlistTracks + track) })
    }

    fun autoArrangeSong() {
        val pat = _project.value.activePattern ?: return
        val tracks = _project.value.playlistTracks.ifEmpty {
            listOf(PlaylistTrack(name = "Main", colorHex = 0xFFFF8A2B))
        }
        val t0 = tracks.first().id
        val t1 = tracks.getOrNull(1)?.id ?: t0
        val newClips = listOf(
            PlaylistClip(trackId = t0, patternId = pat.id, startBar = 0, lengthBars = 4, label = "Intro", sectionType = SongSection.INTRO),
            PlaylistClip(trackId = t0, patternId = pat.id, startBar = 4, lengthBars = 8, label = "Verse 1", sectionType = SongSection.VERSE),
            PlaylistClip(trackId = t1, patternId = pat.id, startBar = 12, lengthBars = 8, label = "Chorus Drop", sectionType = SongSection.CHORUS),
            PlaylistClip(trackId = t0, patternId = pat.id, startBar = 20, lengthBars = 4, label = "Bridge", sectionType = SongSection.BRIDGE),
            PlaylistClip(trackId = t1, patternId = pat.id, startBar = 24, lengthBars = 8, label = "Final Chorus", sectionType = SongSection.CHORUS),
            PlaylistClip(trackId = t0, patternId = pat.id, startBar = 32, lengthBars = 4, label = "Outro", sectionType = SongSection.OUTRO)
        )
        commitEdit({ it.copy(playlistTracks = tracks, playlistClips = newClips) })
        showToast("Built 36-bar song structure")
    }

    // --- Favorites ---
    fun toggleFavoriteSound(type: InstrumentType) {
        commitEdit({ p ->
            val next = if (type in p.favoriteSounds) p.favoriteSounds - type else p.favoriteSounds + type
            p.copy(favoriteSounds = next)
        }, recordUndo = false)
    }

    // --- CHIZ AI Producer ---
    fun askChizAi(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _chizAiState.value = ChizAiUiState.Thinking
            try {
                val proposal = chizAiService.proposeProjectEdit(_project.value, prompt.trim())
                prePreviewProject = _project.value
                _chizAiState.value = ChizAiUiState.ProposalReady(proposal)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "CHIZ AI timed out", e)
                _chizAiState.value = ChizAiUiState.Error("CHIZ AI timed out. Try a shorter request or use Offline Theory tools below.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "CHIZ AI failed", e)
                _chizAiState.value = ChizAiUiState.Error(e.localizedMessage ?: "CHIZ AI could not generate edits right now.")
            }
        }
    }

    fun runOfflineAction(action: OfflineAction) {
        val proposal = chizAiService.applyOfflineProducerAction(_project.value, action)
        prePreviewProject = _project.value
        _chizAiState.value = ChizAiUiState.ProposalReady(proposal)
    }

    fun previewProposedAiProject(proposal: AiProposal) {
        audioEngine.updateProject(proposal.proposedProject)
        audioEngine.play()
        showToast("Previewing CHIZ AI edit")
    }

    fun acceptAiProposal(proposal: AiProposal) {
        val baseline = prePreviewProject ?: _project.value
        undoStack.addLast(baseline)
        redoStack.clear()
        updateUndoFlags()
        setProjectDirect(proposal.proposedProject)
        prePreviewProject = null
        _chizAiState.value = ChizAiUiState.Idle
        scheduleAutosave()
        showToast("Applied: ${proposal.summary}")
    }

    fun rejectAiProposal() {
        prePreviewProject?.let { audioEngine.updateProject(it) }
        prePreviewProject = null
        _chizAiState.value = ChizAiUiState.Idle
        showToast("Discarded proposal")
    }

    fun clearChizAiError() {
        _chizAiState.value = ChizAiUiState.Idle
    }

    // --- Projects Management (Room Private Local Storage) ---
    fun saveProjectNow() {
        viewModelScope.launch {
            repository.saveProject(_project.value, isAutosave = false)
            showToast("Saved \"${_project.value.name}\"")
        }
    }

    fun createNewProject(preset: GenrePreset, name: String) {
        viewModelScope.launch {
            audioEngine.stop()
            val proj = GenrePresets.createProject(preset, name)
            repository.saveProject(proj, isAutosave = false)
            undoStack.clear()
            redoStack.clear()
            updateUndoFlags()
            setProjectDirect(proj)
            showToast("Created ${proj.name}")
        }
    }

    fun openProject(id: String) {
        viewModelScope.launch {
            audioEngine.stop()
            val loaded = repository.loadProject(id) ?: return@launch
            undoStack.clear()
            redoStack.clear()
            updateUndoFlags()
            setProjectDirect(loaded)
            showToast("Opened ${loaded.name}")
        }
    }

    fun duplicateProject(id: String) {
        viewModelScope.launch {
            repository.duplicateProject(id)
            showToast("Duplicated project")
        }
    }

    fun renameCurrentProject(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        commitEdit({ it.copy(name = trimmed) })
        saveProjectNow()
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            repository.deleteProject(id)
            if (_project.value.id == id) {
                val next = repository.loadLatestOrCreateStarter()
                setProjectDirect(next)
            }
            showToast("Deleted project")
        }
    }

    fun importProjectJson(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val text = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.readText() ?: error("Empty file")
                val imported = repository.importJson(text) ?: error("Invalid CM Studio JSON file")
                setProjectDirect(imported)
                showToast("Imported \"${imported.name}\"")
            }.onFailure {
                showToast("Import failed: ${it.localizedMessage}")
            }
        }
    }

    fun currentProjectJson(): String = DawJsonCodec.encode(_project.value)

    // --- Export ---
    fun exportProjectToUri(uri: Uri, format: ExportFormat, exportSongArrangement: Boolean) {
        viewModelScope.launch {
            _exportState.value = ExportUiState.Rendering(0f, format)
            try {
                val bytes = AudioExporter.exportToUri(
                    context = getApplication(),
                    uri = uri,
                    project = _project.value,
                    format = format,
                    exportSongArrangement = exportSongArrangement
                ) { prog ->
                    _exportState.value = ExportUiState.Rendering(prog, format)
                }
                _exportState.value = ExportUiState.Done(format, bytes)
            } catch (e: Exception) {
                Log.e(TAG, "Export failed", e)
                _exportState.value = ExportUiState.Error(e.localizedMessage ?: "Export failed")
            }
        }
    }

    fun resetExportState() {
        _exportState.value = ExportUiState.Idle
    }

    // --- Reference Audio Analyzer ---
    fun analyzeReferenceAudio(uri: Uri, name: String) {
        viewModelScope.launch {
            _referenceState.value = ReferenceUiState.Analyzing
            try {
                val res = ReferenceAudioAnalyzer.analyze(getApplication(), uri, name)
                _referenceState.value = ReferenceUiState.Ready(res)
            } catch (e: Exception) {
                Log.e(TAG, "Reference analysis failed", e)
                _referenceState.value = ReferenceUiState.Error(e.localizedMessage ?: "Could not analyze audio file.")
            }
        }
    }

    fun applyReferenceTempo(bpm: Int) {
        setBpm(bpm)
        showToast("Set tempo to $bpm BPM from reference")
    }

    fun resetReferenceState() {
        _referenceState.value = ReferenceUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }
}
