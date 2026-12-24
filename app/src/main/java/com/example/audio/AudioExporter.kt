package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import com.example.data.model.DawJsonCodec
import com.example.data.model.DawProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

enum class ExportFormat(val label: String, val ext: String, val mimeType: String, val note: String) {
    WAV("WAV Lossless", "wav", "audio/wav", "44.1 kHz • 16-bit Stereo PCM (Studio Master)"),
    M4A("M4A Audio", "m4a", "audio/mp4", "AAC 192 kbps • Compact shareable audio render"),
    MIDI("MIDI (.mid)", "mid", "audio/midi", "SMF Type 1 • Notes, tempo & drums for FL Studio Mobile"),
    JSON("Project Backup", "json", "application/json", "Full editable CM Studio project snapshot")
}

object AudioExporter {

    suspend fun renderToPcm16(
        project: DawProject,
        exportSongArrangement: Boolean,
        onProgress: (Float) -> Unit = {}
    ): ShortArray = withContext(Dispatchers.Default) {
        val bpm = project.bpm.coerceIn(55, 200)
        val samplesPerStep = (SAMPLE_RATE * 60.0) / bpm / 4.0
        val pat = project.activePattern
        val totalSteps = if (exportSongArrangement) {
            (project.totalBars * 16).coerceAtLeast(16)
        } else {
            (pat?.lengthSteps ?: 16).coerceAtLeast(16)
        }
        // Extra tail seconds for reverb & release decay
        val tailSamples = (SAMPLE_RATE * 1.4).toInt()
        val totalSamples = (totalSteps * samplesPerStep).toInt() + tailSamples
        val pcm = ShortArray(totalSamples * 2)

        val voices = mutableListOf<Voice>()
        val fxStates = mutableMapOf<String, ChannelFxState>()
        val masterBus = MasterFxBus()
        val channelPair = FloatArray(2)
        val masterPair = FloatArray(2)
        val perChannelAccum = HashMap<String, Float>()
        val anySolo = project.channels.any { it.soloed }
        val anyTrackSolo = project.playlistTracks.any { it.soloed }

        var lastStep = -1
        for (frame in 0 until totalSamples) {
            if (frame < (totalSteps * samplesPerStep).toInt()) {
                val step = (frame / samplesPerStep).toInt()
                if (step != lastStep) {
                    lastStep = step
                    val secPerStep = (samplesPerStep / SAMPLE_RATE).toFloat()
                    if (exportSongArrangement) {
                        val bar = step / 16
                        val stepInBar = step % 16
                        val activeClips = project.playlistClips.filter { clip ->
                            val tr = project.playlistTracks.find { it.id == clip.trackId }
                            val audible = tr != null && if (anyTrackSolo) tr.soloed else !tr.muted
                            audible && bar >= clip.startBar && bar < clip.startBar + clip.lengthBars
                        }
                        val seenPat = mutableSetOf<String>()
                        activeClips.forEach { clip ->
                            if (seenPat.add(clip.patternId)) {
                                val cp = project.patterns.find { it.id == clip.patternId } ?: return@forEach
                                val ps = ((bar - clip.startBar) * 16 + stepInBar) % cp.lengthSteps.coerceAtLeast(1)
                                enqueueStepVoices(project, cp, ps, secPerStep, voices)
                            }
                        }
                    } else if (pat != null) {
                        enqueueStepVoices(project, pat, step % pat.lengthSteps.coerceAtLeast(1), secPerStep, voices)
                    }
                    if (step % 4 == 0) {
                        onProgress((frame.toFloat() / totalSamples).coerceIn(0f, 0.98f))
                    }
                }
            }

            perChannelAccum.clear()
            val it = voices.iterator()
            while (it.hasNext()) {
                val v = it.next()
                val s = v.nextSample()
                if (v.done) it.remove()
                else perChannelAccum[v.channelId] = (perChannelAccum[v.channelId] ?: 0f) + s
            }

            var dryL = 0f
            var dryR = 0f
            var sendL = 0f
            var sendR = 0f
            for (ch in project.channels) {
                val raw = perChannelAccum[ch.id] ?: continue
                val audible = if (anySolo) ch.soloed else !ch.muted
                if (!audible) continue
                val st = fxStates.getOrPut(ch.id) { ChannelFxState() }
                channelPair[0] = 0f
                channelPair[1] = 0f
                st.processSample(raw, ch.fx, channelPair)
                dryL += channelPair[0]
                dryR += channelPair[1]
                if (ch.fx.reverbEnabled && ch.fx.reverbMix > 0.01f) {
                    sendL += channelPair[0] * ch.fx.reverbMix
                    sendR += channelPair[1] * ch.fx.reverbMix
                }
            }
            masterBus.processMaster(dryL, dryR, sendL, sendR, project.masterFx, masterPair)
            pcm[frame * 2] = (masterPair[0].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            pcm[frame * 2 + 1] = (masterPair[1].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        onProgress(1f)
        pcm
    }

    private fun enqueueStepVoices(
        project: DawProject,
        pattern: com.example.data.model.Pattern,
        stepIdx: Int,
        secPerStep: Float,
        voices: MutableList<Voice>
    ) {
        project.channels.forEach { ch ->
            pattern.stepsByChannel[ch.id]?.forEach { st ->
                if (st.stepIndex == stepIdx) {
                    voices.add(
                        VoiceFactory.create(
                            channelId = ch.id,
                            type = ch.instrumentType,
                            midiPitch = ch.instrumentType.defaultPitch + st.pitchOffset,
                            velocity = st.velocity,
                            durationSeconds = if (ch.instrumentType.isDrum) 0.55f else secPerStep * 1.4f,
                            pitchOffset = ch.pitchSemitones,
                            attackScale = ch.attackScale,
                            decayScale = ch.decayScale
                        )
                    )
                }
            }
            pattern.notesByChannel[ch.id]?.forEach { note ->
                if (note.startStep >= stepIdx && note.startStep < stepIdx + 1f) {
                    voices.add(
                        VoiceFactory.create(
                            channelId = ch.id,
                            type = ch.instrumentType,
                            midiPitch = note.pitch,
                            velocity = note.velocity,
                            durationSeconds = (note.durationSteps * secPerStep).coerceAtLeast(0.18f),
                            pitchOffset = ch.pitchSemitones,
                            attackScale = ch.attackScale,
                            decayScale = ch.decayScale
                        )
                    )
                }
            }
        }
    }

    fun writeWav(pcm16Stereo: ShortArray, out: OutputStream) {
        val byteLen = pcm16Stereo.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + byteLen)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(2) // Stereo
        header.putInt(SAMPLE_RATE)
        header.putInt(SAMPLE_RATE * 2 * 2) // byteRate
        header.putShort(4) // blockAlign
        header.putShort(16) // bitsPerSample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(byteLen)
        out.write(header.array())

        val buf = ByteBuffer.allocate(minOf(byteLen, 16384)).order(ByteOrder.LITTLE_ENDIAN)
        var i = 0
        while (i < pcm16Stereo.size) {
            buf.clear()
            while (i < pcm16Stereo.size && buf.remaining() >= 2) {
                buf.putShort(pcm16Stereo[i++])
            }
            out.write(buf.array(), 0, buf.position())
        }
        out.flush()
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        project: DawProject,
        format: ExportFormat,
        exportSongArrangement: Boolean,
        onProgress: (Float) -> Unit
    ): Long = withContext(Dispatchers.IO) {
        val tempFile = File.createTempFile("cm_export_", ".${format.ext}", context.cacheDir)
        try {
            when (format) {
                ExportFormat.WAV -> {
                    val pcm = renderToPcm16(project, exportSongArrangement, onProgress)
                    FileOutputStream(tempFile).use { writeWav(pcm, it) }
                }
                ExportFormat.M4A -> {
                    val pcm = renderToPcm16(project, exportSongArrangement) { onProgress(it * 0.7f) }
                    encodeAacM4a(pcm, tempFile)
                    onProgress(1f)
                }
                ExportFormat.MIDI -> {
                    val bytes = encodeStandardMidi(project, exportSongArrangement)
                    tempFile.writeBytes(bytes)
                    onProgress(1f)
                }
                ExportFormat.JSON -> {
                    tempFile.writeText(DawJsonCodec.encode(project))
                    onProgress(1f)
                }
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                tempFile.inputStream().use { inp -> inp.copyTo(out) }
            } ?: error("Could not open destination URI for writing")
            tempFile.length()
        } finally {
            tempFile.delete()
        }
    }

    private fun encodeAacM4a(pcm: ShortArray, destFile: File) {
        val mime = MediaFormat.MIMETYPE_AUDIO_AAC
        val format = MediaFormat.createAudioFormat(mime, SAMPLE_RATE, 2).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val codec = MediaCodec.createEncoderByType(mime)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()

        val muxer = MediaMuxer(destFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        val bufferInfo = MediaCodec.BufferInfo()
        val totalBytes = ByteArray(pcm.size * 2)
        ByteBuffer.wrap(totalBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm)

        var offset = 0
        var inputDone = false
        var outputDone = false
        val frameDurationUs = 1_000_000.0 / SAMPLE_RATE

        try {
            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        inBuf.clear()
                        val remaining = totalBytes.size - offset
                        if (remaining <= 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val chunk = minOf(inBuf.remaining(), remaining)
                            inBuf.put(totalBytes, offset, chunk)
                            val ptsUs = ((offset / 4) * frameDurationUs).toLong()
                            codec.queueInputBuffer(inIdx, 0, chunk, ptsUs, 0)
                            offset += chunk
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)!!
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size > 0 && muxerStarted) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    /**
     * Spec-compliant Standard MIDI File (SMF Type 1) exporter compatible with FL Studio Mobile.
     */
    fun encodeStandardMidi(project: DawProject, exportSongArrangement: Boolean): ByteArray {
        val ppq = 480
        val ticksPerStep = ppq / 4
        val tracks = mutableListOf<ByteArray>()

        // Track 0: Tempo & Time Signature Meta Track
        val tempoTrack = ByteArrayOutputStream()
        val td = DataOutputStream(tempoTrack)
        // Tempo meta event (microseconds per quarter note)
        val mpqn = (60_000_000.0 / project.bpm.coerceIn(55, 200)).roundToInt()
        writeVarLen(td, 0)
        td.writeByte(0xFF)
        td.writeByte(0x51)
        td.writeByte(0x03)
        td.writeByte((mpqn shr 16) and 0xFF)
        td.writeByte((mpqn shr 8) and 0xFF)
        td.writeByte(mpqn and 0xFF)
        // Time signature
        writeVarLen(td, 0)
        td.writeByte(0xFF)
        td.writeByte(0x58)
        td.writeByte(0x04)
        td.writeByte(project.timeSignatureNum)
        td.writeByte(2) // denominator 4 = 2^2
        td.writeByte(24)
        td.writeByte(8)
        // End of track
        writeVarLen(td, 0)
        td.write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
        tracks.add(tempoTrack.toByteArray())

        data class MidiEvent(val tick: Int, val status: Int, val d1: Int, val d2: Int)

        project.channels.forEachIndexed { chIdx, ch ->
            val midiCh = if (ch.instrumentType.isDrum) 9 else (chIdx % 9)
            val events = mutableListOf<MidiEvent>()
            val patternList = if (exportSongArrangement && project.playlistClips.isNotEmpty()) {
                val maxBar = project.totalBars
                (0 until maxBar).mapNotNull { bar ->
                    val clip = project.playlistClips.find { bar >= it.startBar && bar < it.startBar + it.lengthBars }
                    val pat = clip?.let { c -> project.patterns.find { it.id == c.patternId } }
                    pat?.let { bar * 16 to it }
                }
            } else {
                listOfNotNull(project.activePattern?.let { 0 to it })
            }

            patternList.forEach { (stepOffset, pat) ->
                pat.stepsByChannel[ch.id]?.forEach { st ->
                    val startTick = (stepOffset + st.stepIndex) * ticksPerStep
                    val note = (ch.instrumentType.defaultPitch + st.pitchOffset + ch.pitchSemitones).coerceIn(0, 127)
                    val vel = (st.velocity * 127f).roundToInt().coerceIn(1, 127)
                    events.add(MidiEvent(startTick, 0x90 or midiCh, note, vel))
                    events.add(MidiEvent(startTick + ticksPerStep - 10, 0x80 or midiCh, note, 0))
                }
                pat.notesByChannel[ch.id]?.forEach { n ->
                    val startTick = ((stepOffset + n.startStep) * ticksPerStep).roundToInt()
                    val endTick = (startTick + (n.durationSteps * ticksPerStep).roundToInt()).coerceAtLeast(startTick + 30)
                    val note = (n.pitch + ch.pitchSemitones).coerceIn(0, 127)
                    val vel = (n.velocity * 127f).roundToInt().coerceIn(1, 127)
                    events.add(MidiEvent(startTick, 0x90 or midiCh, note, vel))
                    events.add(MidiEvent(endTick, 0x80 or midiCh, note, 0))
                }
            }

            if (events.isNotEmpty()) {
                events.sortBy { it.tick }
                val bs = ByteArrayOutputStream()
                val dos = DataOutputStream(bs)
                // Track name meta event
                val nameBytes = ch.name.take(32).toByteArray(Charsets.US_ASCII)
                writeVarLen(dos, 0)
                dos.writeByte(0xFF)
                dos.writeByte(0x03)
                writeVarLen(dos, nameBytes.size)
                dos.write(nameBytes)

                var lastTick = 0
                events.forEach { ev ->
                    val delta = (ev.tick - lastTick).coerceAtLeast(0)
                    writeVarLen(dos, delta)
                    dos.writeByte(ev.status)
                    dos.writeByte(ev.d1)
                    dos.writeByte(ev.d2)
                    lastTick = ev.tick
                }
                writeVarLen(dos, 0)
                dos.write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
                tracks.add(bs.toByteArray())
            }
        }

        val out = ByteArrayOutputStream()
        val header = DataOutputStream(out)
        header.write("MThd".toByteArray(Charsets.US_ASCII))
        header.writeInt(6)
        header.writeShort(1) // SMF Type 1
        header.writeShort(tracks.size)
        header.writeShort(ppq)

        tracks.forEach { tr ->
            header.write("MTrk".toByteArray(Charsets.US_ASCII))
            header.writeInt(tr.size)
            header.write(tr)
        }
        return out.toByteArray()
    }

    private fun writeVarLen(out: DataOutputStream, value: Int) {
        var v = value.coerceAtLeast(0)
        var buffer = v and 0x7F
        while ((v shr 7) > 0) {
            v = v shr 7
            buffer = (buffer shl 8) or ((v and 0x7F) or 0x80)
        }
        while (true) {
            out.writeByte(buffer and 0xFF)
            if (buffer and 0x80 != 0) buffer = buffer shr 8 else break
        }
    }
}
