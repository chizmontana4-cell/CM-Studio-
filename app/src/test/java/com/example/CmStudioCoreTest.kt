package com.example

import com.example.audio.AudioExporter
import com.example.data.model.DawJsonCodec
import com.example.data.model.GenrePreset
import com.example.data.model.GenrePresets
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import kotlin.math.abs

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
}
