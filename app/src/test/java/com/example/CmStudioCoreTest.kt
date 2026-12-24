package com.example

import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import com.example.ai.ChizAiService
import org.robolectric.RuntimeEnvironment
import com.example.audio.AudioExporter
import com.example.audio.ChannelFxState
import com.example.audio.MixAnalysisEngine
import com.example.audio.RealTimeAudioEngine
import com.example.audio.VocalClipSampler
import com.example.audio.VoiceFactory
import com.example.audio.WavFileReader
import com.example.data.model.BuiltInVocalPresets
import com.example.data.model.BusSettings
import com.example.data.model.ChannelFx
import com.example.data.model.DawJsonCodec
import com.example.data.model.GenrePreset
import com.example.data.model.GenrePresets
import com.example.data.model.InstrumentType
import com.example.data.model.MasteringSettings
import com.example.data.model.MidiNote
import com.example.data.model.MixBusType
import com.example.data.model.PlaylistClip
import com.example.data.model.PlaylistTrack
import com.example.data.model.SavedVocalPreset
import com.example.data.model.SongSection
import com.example.data.model.VocalClip
import com.example.data.model.VocalRole
import com.example.data.model.VocalTake
import com.example.data.model.VocalTrack
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
class CmStudioCoreTest {

    @Test
    fun starterProjectRoundTripsThroughJson() {
        val original = GenrePresets.createProject(GenrePreset.SOULFUL_AMAPIANO, "Test Log Drum")
        val json = DawJsonCodec.encode(original)
        val restored = DawJsonCodec.decode(json)

        assertEquals(original.id, restored.id)
        assertEquals(original.name, restored.name)
        assertEquals(original.bpm, restored.bpm)
        assertEquals(original.channels.size, restored.channels.size)
        assertEquals(original.patterns.size, restored.patterns.size)
        assertEquals(original.playlistClips.size, restored.playlistClips.size)
    }

    @Test
    fun wavRenderProducesRealNonSilentMusic() = runTest {
        val project = GenrePresets.createProject(GenrePreset.SOULFUL_AMAPIANO, "Audio Verify")
        val pcm = AudioExporter.renderToPcm16(project, exportSongArrangement = false)
        assertTrue("PCM buffer should contain audio frames", pcm.size > 44100)
        val peak = pcm.maxOfOrNull { abs(it.toInt()) } ?: 0
        assertTrue("Rendered WAV must not be silence (peak=$peak)", peak > 3000)

        val baos = ByteArrayOutputStream()
        AudioExporter.writeWav(pcm, baos)
        val wav = baos.toByteArray()
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
    }

    @Test
    fun midiExportContainsHeaderAndTracks() {
        val project = GenrePresets.createProject(GenrePreset.MELODIC_DRILL, "Drill Verify")
        val midi = AudioExporter.encodeStandardMidi(project, exportSongArrangement = false)
        assertTrue("MIDI output should be substantial", midi.size > 60)
        assertEquals("MThd", String(midi, 0, 4, Charsets.US_ASCII))
    }

    @Test
    fun vocalBusAndMasteringRoundTripThroughJson() {
        val preset = BuiltInVocalPresets.ALL.first { it.name == "Soulful Amapiano" }
        val take = VocalTake(
            id = "tk1",
            name = "Lead Take 1",
            filePath = "/tmp/test.wav",
            durationMs = 4200L,
            peakDb = -3.5f,
            rmsDb = -16.2f,
            clippedSamples = 0,
            noiseFloorDb = -46f,
            waveformPeaks = listOf(0.1f, 0.5f, 0.9f, 0.3f)
        )
        val clip = VocalClip(id = "cl1", takeId = "tk1", label = "Verse 1", startBar = 2f, trimStartMs = 100L, trimEndMs = 4000L, fadeInMs = 25L, fadeOutMs = 40L, gain = 1.1f, offsetMs = -15L)
        val vt = VocalTrack(id = "vt1", name = "Lead Vocal 1", role = VocalRole.LEAD, fx = preset.fx, takes = listOf(take), activeTakeId = "tk1", clips = listOf(clip), activePresetName = preset.name)
        val original = GenrePresets.createProject(GenrePreset.SOULFUL_AMAPIANO, "Vocal Master Test").copy(
            vocalTracks = listOf(vt),
            busSettings = mapOf(
                MixBusType.INSTRUMENTAL to BusSettings(volume = 0.82f),
                MixBusType.VOCAL to BusSettings(volume = 0.98f, compEnabled = true, compRatio = 2.6f),
                MixBusType.BACKING to BusSettings(volume = 0.74f, eqLowDb = -2f)
            ),
            mastering = MasteringSettings(enabled = true, eqLowDb = 0.8f, multibandEnabled = true, stereoWidth = 1.15f, limiterDriveDb = 2.5f, limiterCeilingDb = -0.5f, targetLufs = -12f),
            savedVocalPresets = listOf(SavedVocalPreset(name = "My Hook", genreTag = "Amapiano", fx = preset.fx)),
            inputLatencyMs = -35
        )
        val restored = DawJsonCodec.decode(DawJsonCodec.encode(original))
        assertEquals(1, restored.vocalTracks.size)
        assertEquals("Lead Vocal 1", restored.vocalTracks.first().name)
        assertEquals(1, restored.vocalTracks.first().takes.size)
        assertEquals(4, restored.vocalTracks.first().takes.first().waveformPeaks.size)
        assertEquals(-15L, restored.vocalTracks.first().clips.first().offsetMs)
        assertFalse("Pitch correction must stay OFF by default", restored.vocalTracks.first().fx.pitchCorrectionEnabled)
        assertEquals(0.82f, restored.busSettings[MixBusType.INSTRUMENTAL]!!.volume, 0.01f)
        assertEquals(-12f, restored.mastering.targetLufs, 0.01f)
        assertEquals(1, restored.savedVocalPresets.size)
        assertEquals(-35, restored.inputLatencyMs)
    }

    @Test
    fun writeWav24ProducesValid24BitStereoHeader() {
        val frames = 1024
        val floats = FloatArray(frames * 2) { i -> (sin(i * 0.05) * 0.5).toFloat() }
        val baos = ByteArrayOutputStream()
        AudioExporter.writeWav24(floats, baos)
        val bytes = baos.toByteArray()
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        val bitsPerSample = ByteBuffer.wrap(bytes, 34, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()
        assertEquals(24, bitsPerSample)
        assertEquals(44 + frames * 2 * 3, bytes.size)
    }

    @Test
    fun mixAnalysisAndAutoMasterProduceSaneMetrics() {
        val project = GenrePresets.createProject(GenrePreset.SOULFUL_AMAPIANO, "Analysis Test")
        val frames = 44100
        val pcm = ShortArray(frames * 2) { i ->
            val t = (i / 2).toDouble() / 44100.0
            (sin(2.0 * PI * 440.0 * t) * 16000.0).toInt().toShort()
        }
        val report = MixAnalysisEngine.analyzePcm(pcm, project)
        assertTrue("LUFS should be finite and realistic (${report.integratedLufs})", report.integratedLufs in -30f..0f)
        assertTrue("True peak should be realistic (${report.truePeakDb})", report.truePeakDb in -15f..0f)
        assertTrue("Recommendations should not be empty", report.recommendations.isNotEmpty())

        val mastered = MixAnalysisEngine.computeAutoMixAndMaster(project, report, -14f)
        assertTrue(mastered.mastering.enabled)
        assertEquals(-14f, mastered.mastering.targetLufs, 0.01f)
    }

    @Test
    fun loopRegionAndTrackVolumeRoundTripThroughJson() {
        val base = GenrePresets.createProject(GenrePreset.SOULFUL_AMAPIANO, "Loop Test")
        val updatedTracks = base.playlistTracks.mapIndexed { idx, track ->
            if (idx == 0) track.copy(volume = 0.65f, name = "Drums Bus") else track
        }
        val project = base.copy(
            loopEnabled = true,
            loopStartBar = 4,
            loopEndBar = 12,
            playlistTracks = updatedTracks
        )
        val restored = DawJsonCodec.decode(DawJsonCodec.encode(project))
        assertTrue(restored.loopEnabled)
        assertEquals(4, restored.loopStartBar)
        assertEquals(12, restored.loopEndBar)
        assertEquals("Drums Bus", restored.playlistTracks.first().name)
        assertEquals(0.65f, restored.playlistTracks.first().volume, 0.01f)
    }

    @Test
    fun emptyProjectHasNoDemoContentAndSerializesCleanly() {
        val empty = GenrePresets.createEmptyProject("Blank Session", bpm = 124, rootKey = "C")
        assertTrue("New project must have zero channels", empty.channels.isEmpty())
        assertTrue("New project must have zero playlist clips", empty.playlistClips.isEmpty())
        assertTrue("New project must have zero vocal tracks", empty.vocalTracks.isEmpty())
        assertEquals(124, empty.bpm)
        assertEquals("C", empty.rootKey)
        assertEquals(1, empty.patterns.size)
        assertTrue(empty.patterns.first().stepsByChannel.isEmpty())
        assertTrue(empty.patterns.first().notesByChannel.isEmpty())

        val restored = DawJsonCodec.decode(DawJsonCodec.encode(empty))
        assertEquals("Blank Session", restored.name)
        assertTrue(restored.channels.isEmpty())
        assertTrue(restored.playlistClips.isEmpty())
        assertEquals(124, restored.bpm)
    }

    @Test
    fun audioEngineSustainsLongSongPlaybackWithBpmChangeAndNoGlitches() {
        val engine = RealTimeAudioEngine()
        val project = GenrePresets.createProject(GenrePreset.SOULFUL_AMAPIANO, "Long Play")
        engine.updateProject(project)
        engine.setLoopSongMode(true)
        engine.playForTest()

        val pcm = ShortArray(512 * 2)
        var lastExact = -1f
        var nonSilentBlocks = 0
        var maxSample = 0

        for (block in 0 until 600) {
            if (block == 250) {
                engine.updateProject(project.copy(bpm = 132))
            }
            val snap = engine.renderBlockForTest(pcm, 512)
            assertTrue("Playhead must not jump backwards on BPM change (block=$block, prev=$lastExact, now=${snap.exactStep})", snap.exactStep >= lastExact - 0.01f)
            lastExact = snap.exactStep
            var blockMax = 0
            for (s in pcm) {
                val a = abs(s.toInt())
                if (a > blockMax) blockMax = a
            }
            if (blockMax > 200) nonSilentBlocks++
            if (blockMax > maxSample) maxSample = blockMax
        }
        assertTrue("Long playback must produce sustained non-silent audio (blocks=$nonSilentBlocks)", nonSilentBlocks > 120)
        assertTrue("Output peak must stay valid (max=$maxSample)", maxSample in 1000..32767)
        engine.release()
    }

    @Test
    fun audioEngineLoopBoundariesAndProjectSwitchReset() {
        val engine = RealTimeAudioEngine()
        val song = GenrePresets.createProject(GenrePreset.SOULFUL_AMAPIANO, "Loop Test").copy(
            loopEnabled = true,
            loopStartBar = 2,
            loopEndBar = 4
        )
        engine.updateProject(song)
        engine.setLoopSongMode(true)
        engine.seekToBar(2)
        engine.playForTest()

        val pcm = ShortArray(1024 * 2)
        var sawBar3 = false
        for (i in 0 until 450) {
            val snap = engine.renderBlockForTest(pcm, 1024)
            assertTrue("Loop playhead bar must stay within [2, 3] (was ${snap.currentBar})", snap.currentBar in 2..3)
            if (snap.currentBar == 3) sawBar3 = true
        }
        assertTrue("Playhead must advance across loop region", sawBar3)

        // Switching to a blank empty project must purge old audio immediately
        val empty = GenrePresets.createEmptyProject("Fresh Blank")
        engine.resetForNewProject(empty)
        var tailPeak = 0
        for (i in 0 until 10) {
            engine.renderBlockForTest(pcm, 1024)
            if (i >= 2) {
                for (s in pcm) tailPeak = maxOf(tailPeak, abs(s.toInt()))
            }
        }
        assertEquals("Empty project after reset must be completely silent", 0, tailPeak)
        engine.release()
    }

    @Test
    fun fullSongExportRendersOverlappingTracksAndLongArrangements() = runTest {
        val base = GenrePresets.createProject(GenrePreset.SOULFUL_AMAPIANO, "Overlap Export")
        val patId = base.patterns.first().id
        val trackA = PlaylistTrack(id = "trA", name = "Track A", colorHex = 0xFF00D1B2, volume = 0.8f, muted = false)
        val trackB = PlaylistTrack(id = "trB", name = "Track B", colorHex = 0xFFF59E0B, volume = 0.8f, muted = false)
        val both = base.copy(
            playlistTracks = listOf(trackA, trackB),
            playlistClips = listOf(
                PlaylistClip(id = "cA", trackId = "trA", patternId = patId, label = "A", startBar = 0, lengthBars = 2, sectionType = SongSection.CHORUS),
                PlaylistClip(id = "cB", trackId = "trB", patternId = patId, label = "B", startBar = 0, lengthBars = 2, sectionType = SongSection.CHORUS)
            )
        )
        val mutedB = both.copy(playlistTracks = listOf(trackA, trackB.copy(muted = true)))
        val pcmBoth = AudioExporter.renderToPcm16(both, exportSongArrangement = true)
        val pcmMuted = AudioExporter.renderToPcm16(mutedB, exportSongArrangement = true)

        fun rms(buf: ShortArray): Double {
            var sum = 0.0
            for (s in buf) {
                val v = s.toDouble() / 32768.0
                sum += v * v
            }
            return sqrt(sum / buf.size.coerceAtLeast(1))
        }
        assertTrue("Overlapping unmuted track should be louder than muted track (both=${rms(pcmBoth)}, muted=${rms(pcmMuted)})", rms(pcmBoth) > rms(pcmMuted) * 1.1)

        // Verify long song export duration (24 bars @ 120 BPM = 48 seconds -> > 40s of stereo frames)
        val longSong = both.copy(
            bpm = 120,
            playlistClips = listOf(
                PlaylistClip(id = "longC", trackId = "trA", patternId = patId, label = "Long", startBar = 0, lengthBars = 24, sectionType = SongSection.CHORUS)
            )
        )
        val longPcm = AudioExporter.renderToPcm16(longSong, exportSongArrangement = true)
        val seconds = (longPcm.size / 2.0) / 44100.0
        assertTrue("24-bar export @ 120 BPM should be >= 45s (was ${seconds}s)", seconds >= 45.0)
    }

    @Test
    fun newInstrumentsAndChorusWidthDspProduceValidStereoAudio() {
        val bell = VoiceFactory.create("ch_bell", InstrumentType.BELL_SOFT, 72, 0.9f, 0.5f)
        val pluck = VoiceFactory.create("ch_pluck", InstrumentType.PLUCK_SYNTH, 64, 0.9f, 0.5f)
        val fx = ChannelFx(volume = 0.9f, pan = 0f, chorusEnabled = true, chorusMix = 0.6f, stereoWidth = 1.6f)
        val fxState = ChannelFxState()
        val out = FloatArray(2)

        var maxSide = 0f
        var energy = 0f
        for (i in 0 until 12000) {
            val s = (if (!bell.done) bell.nextSample() else 0f) + (if (!pluck.done) pluck.nextSample() else 0f)
            out[0] = 0f; out[1] = 0f
            fxState.processSample(s, fx, out)
            assertTrue("DSP output must be finite", out[0].isFinite() && out[1].isFinite())
            val side = abs(out[0] - out[1])
            if (side > maxSide) maxSide = side
            energy += abs(out[0]) + abs(out[1])
        }
        assertTrue("New instruments must emit non-silent audio (energy=$energy)", energy > 50f)
        assertTrue("Chorus + Stereo Width must create real stereo spread (maxSide=$maxSide)", maxSide > 0.01f)
    }

    @Test
    fun chizAiLocalProducerHandlesAllCoreCommands() {
        val ai = ChizAiService()
        val prompts = listOf(
            "Create a soulful Amapiano beat",
            "Make me a melodic drill melody",
            "Add a powerful log drum pattern",
            "Give me emotional piano chords",
            "Add a bassline",
            "Add a second melody",
            "Make the beat darker",
            "Make the drums hit harder",
            "Create a bridge",
            "Arrange this beat into a complete song",
            "Change the tempo to 118 BPM",
            "Improve the mixing"
        )
        var project = GenrePresets.createEmptyProject("AI Test")
        for (prompt in prompts) {
            val proposal = ai.runLocalProducerPrompt(project, prompt, null)
            assertTrue("Prompt '$prompt' should emit at least one concrete change", proposal.changeBullets.isNotEmpty())
            project = proposal.proposedProject
        }
        assertEquals(118, project.bpm)
        assertTrue("After full AI session, project should have multiple channels", project.channels.size >= 4)
        assertTrue("After full arrangement, project should span at least 16 bars", project.totalBars >= 16)
    }

    @Test
    fun mainActivityDefaultsToLandscapeAndHandlesRotationWithoutRestart() {
        val app = RuntimeEnvironment.getApplication()
        val info = app.packageManager.getActivityInfo(
            android.content.ComponentName(app, MainActivity::class.java),
            PackageManager.GET_META_DATA
        )
        assertEquals(
            "MainActivity must default to sensorLandscape",
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            info.screenOrientation
        )
        assertTrue(
            "MainActivity must handle orientation changes without recreating",
            (info.configChanges and ActivityInfo.CONFIG_ORIENTATION) != 0
        )
        assertTrue(
            "MainActivity must handle screenSize changes without recreating",
            (info.configChanges and ActivityInfo.CONFIG_SCREEN_SIZE) != 0
        )
    }

    @Test
    fun vocalClipReversePitchAndRateRoundTripAndRender() {
        val clip = VocalClip(
            id = "rev1",
            takeId = "tk1",
            label = "Hook Rev",
            startBar = 1f,
            trimStartMs = 0L,
            trimEndMs = 1000L,
            fadeInMs = 0L,
            fadeOutMs = 0L,
            gain = 1.0f,
            reversed = true,
            pitchSemitones = 5,
            playbackRate = 0.75f
        )
        val take = VocalTake(id = "tk1", name = "Take 1", filePath = "/tmp/rev.wav", durationMs = 1000L)
        val vt = VocalTrack(id = "vt1", name = "Lead", role = VocalRole.LEAD, takes = listOf(take), activeTakeId = "tk1", clips = listOf(clip))
        val proj = GenrePresets.createEmptyProject("Rev Test").copy(vocalTracks = listOf(vt))
        val restored = DawJsonCodec.decode(DawJsonCodec.encode(proj)).vocalTracks.first().clips.first()
        assertTrue(restored.reversed)
        assertEquals(5, restored.pitchSemitones)
        assertEquals(0.75f, restored.playbackRate, 0.001f)

        // Verify DSP sampler genuinely reverses a linear ramp 0.0 -> 1.0
        val n = 44100
        val ramp = FloatArray(n) { i -> i.toFloat() / (n - 1) }
        val pcm = WavFileReader.PcmData(ramp, ramp, 44100, 1)
        val fwd = FloatArray(2)
        val rev = FloatArray(2)
        VocalClipSampler.accumulateClipSample(pcm, 100.0, 0L, 1000L, 0L, 0L, 1f, false, 0, 1f, fwd)
        VocalClipSampler.accumulateClipSample(pcm, 100.0, 0L, 1000L, 0L, 0L, 1f, true, 0, 1f, rev)
        assertTrue("Forward at 100ms should be near 0.1 (was ${fwd[0]})", fwd[0] in 0.09f..0.11f)
        assertTrue("Reversed at 100ms should be near 0.9 (was ${rev[0]})", rev[0] in 0.89f..0.91f)

        // Verify 2.0x rate ends at 500ms and 0.5x rate is still active at 1500ms
        val fast = FloatArray(2)
        val slow = FloatArray(2)
        assertFalse(VocalClipSampler.accumulateClipSample(pcm, 600.0, 0L, 1000L, 0L, 0L, 1f, false, 0, 2.0f, fast))
        assertTrue(VocalClipSampler.accumulateClipSample(pcm, 1500.0, 0L, 1000L, 0L, 0L, 1f, false, 0, 0.5f, slow))

        // Verify granular pitch shift emits valid finite non-silent sample
        val pitched = FloatArray(2)
        assertTrue(VocalClipSampler.accumulateClipSample(pcm, 300.0, 0L, 1000L, 0L, 0L, 1f, false, 5, 1.0f, pitched))
        assertTrue("Pitched output must be finite and non-zero", pitched[0].isFinite() && pitched[0] > 0.1f)
    }

    @Test
    fun playlistRemoveTrackAndMoveClipBetweenTracks() {
        val t1 = PlaylistTrack(id = "t1", name = "Track 1", colorHex = 0xFFFF8A2B)
        val t2 = PlaylistTrack(id = "t2", name = "Track 2", colorHex = 0xFF2EE6D6)
        val c1 = PlaylistClip(id = "c1", trackId = "t1", patternId = "p1", startBar = 0, lengthBars = 4, label = "Verse", sectionType = SongSection.VERSE)
        val base = GenrePresets.createEmptyProject("Track Ops").copy(playlistTracks = listOf(t1, t2), playlistClips = listOf(c1))

        val moved = StudioViewModel.applyMoveClipToTrack(base, "c1", "t2")
        assertEquals("t2", moved.playlistClips.first().trackId)

        val removed = StudioViewModel.applyRemovePlaylistTrack(moved, "t2")
        assertEquals(1, removed.playlistTracks.size)
        assertTrue("Clips on removed track should be removed", removed.playlistClips.isEmpty())

        // Guard: cannot delete the last remaining track
        val guarded = StudioViewModel.applyRemovePlaylistTrack(removed, "t1")
        assertEquals(1, guarded.playlistTracks.size)
    }

    @Test
    fun rewindFastForwardAndMidiNoteDuplicate() {
        assertEquals(0, StudioViewModel.computeRewindBar(1, 2))
        assertEquals(4, StudioViewModel.computeRewindBar(6, 2))
        assertEquals(6, StudioViewModel.computeFastForwardBar(4, 2, 16))
        assertEquals(16, StudioViewModel.computeFastForwardBar(15, 2, 16))

        val base = GenrePresets.createEmptyProject("Note Dup")
        val pat = base.activePattern!!
        val origNote = MidiNote(id = "n1", pitch = 60, startStep = 2f, durationSteps = 2f, velocity = 0.8f)
        val withNote = base.copy(
            patterns = listOf(pat.copy(notesByChannel = mapOf("ch1" to listOf(origNote))))
        )
        val duplicated = StudioViewModel.applyDuplicateMidiNote(withNote, "ch1", "n1")
        val notes = duplicated.activePattern!!.notesByChannel["ch1"].orEmpty()
        assertEquals(2, notes.size)
        assertEquals(60, notes[1].pitch)
        assertEquals(4f, notes[1].startStep, 0.01f)
        assertEquals(2f, notes[1].durationSteps, 0.01f)
    }
}

