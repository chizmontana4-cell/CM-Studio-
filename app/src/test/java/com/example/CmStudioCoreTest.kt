package com.example

import com.example.audio.AudioExporter
import com.example.audio.MixAnalysisEngine
import com.example.data.model.BuiltInVocalPresets
import com.example.data.model.BusSettings
import com.example.data.model.DawJsonCodec
import com.example.data.model.GenrePreset
import com.example.data.model.GenrePresets
import com.example.data.model.MasteringSettings
import com.example.data.model.MixBusType
import com.example.data.model.SavedVocalPreset
import com.example.data.model.VocalClip
import com.example.data.model.VocalRole
import com.example.data.model.VocalTake
import com.example.data.model.VocalTrack
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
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
}
