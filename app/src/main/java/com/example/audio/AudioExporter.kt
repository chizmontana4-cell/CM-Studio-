package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import com.example.data.model.BusSettings
import com.example.data.model.DawJsonCodec
import com.example.data.model.DawProject
import com.example.data.model.MixBusType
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
    WAV("WAV 16-bit", "wav", "audio/wav", "44.1 kHz • 16-bit Stereo PCM"),
    WAV_24("WAV 24-bit Master", "wav", "audio/wav", "44.1 kHz • 24-bit Studio Master PCM"),
    M4A("M4A Audio", "m4a", "audio/mp4", "AAC 192 kbps • Compact shareable audio"),
    MIDI("MIDI (.mid)", "mid", "audio/midi", "SMF Type 1 • Notes & drums for FL Studio Mobile"),
    JSON("Project Backup", "json", "application/json", "Full editable CM Studio project snapshot")
}

enum class ExportScope(val label: String, val subtitle: String) {
    MASTERED("Mastered Song", "Full mix through Mastering Engine"),
    FULL_MIX("Full Unmastered Mix", "Instrumental + Vocals (headroom preserved)"),
    INSTRUMENTAL_ONLY("Instrumental Only", "Beat stems without vocal tracks"),
    VOCALS_ONLY("Vocals Only", "Processed lead, backing, harmony & ad-libs"),
    PATTERN_LOOP("Active Pattern Loop", "Single loop for beatmaking & sketching")
}

object AudioExporter {

    suspend fun renderToFloatStereo(
        project: DawProject,
        scope: ExportScope,
        onProgress: (Float) -> Unit = {}
    ): FloatArray = withContext(Dispatchers.Default) {
        val bpm = project.bpm.coerceIn(55, 200)
        val samplesPerStep = (SAMPLE_RATE * 60.0) / bpm / 4.0
        val samplesPerBar = samplesPerStep * 16.0
        val pat = project.activePattern
        val isSong = scope != ExportScope.PATTERN_LOOP
        val totalSteps = if (isSong) (project.totalBars * 16).coerceAtLeast(16) else (pat?.lengthSteps ?: 16).coerceAtLeast(16)
        val tailSamples = (SAMPLE_RATE * 1.5).toInt()
        val totalSamples = (totalSteps * samplesPerStep).toInt() + tailSamples
        val floatOut = FloatArray(totalSamples * 2)

        val includeInst = scope != ExportScope.VOCALS_ONLY
        val includeVocals = scope != ExportScope.INSTRUMENTAL_ONLY && scope != ExportScope.PATTERN_LOOP
        val applyMastering = scope == ExportScope.MASTERED

        val loadedWavs = if (includeVocals) {
            project.vocalTracks.flatMap { it.takes }.associate { tk ->
                tk.filePath to WavFileReader.readWav(tk.filePath)
            }
        } else emptyMap()

        val voices = mutableListOf<Voice>()
        val chFxStates = mutableMapOf<String, ChannelFxState>()
        val vFxStates = mutableMapOf<String, VocalFxState>()
        val busStates = mutableMapOf<MixBusType, BusProcessorState>()
        val masterBus = MasterFxBus()
        val masteringProc = MasteringProcessor()

        val channelPair = FloatArray(2)
        val instBus = FloatArray(2)
        val vocBus = FloatArray(2)
        val backBus = FloatArray(2)
        val revSend = FloatArray(2)
        val masterPair = FloatArray(2)
        val perChannelAccum = HashMap<String, Float>()

        val anyChSolo = project.channels.any { it.soloed }
        val anyTrSolo = project.playlistTracks.any { it.soloed }
        val anyVocSolo = project.vocalTracks.any { it.soloed }
        val anyBusSolo = project.busSettings.values.any { it.soloed }

        var lastStep = -1
        for (frame in 0 until totalSamples) {
            if (includeInst && frame < (totalSteps * samplesPerStep).toInt()) {
                val step = (frame / samplesPerStep).toInt()
                if (step != lastStep) {
                    lastStep = step
                    val secPerStep = (samplesPerStep / SAMPLE_RATE).toFloat()
                    if (isSong) {
                        val bar = step / 16
                        val stepInBar = step % 16
                        val activeClips = project.playlistClips.filter { clip ->
                            val tr = project.playlistTracks.find { it.id == clip.trackId }
                            val audible = tr != null && if (anyTrSolo) tr.soloed else !tr.muted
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
                    if (step % 4 == 0) onProgress((frame.toFloat() / totalSamples).coerceIn(0f, 0.96f))
                }
            }

            perChannelAccum.clear()
            if (includeInst) {
                val it = voices.iterator()
                while (it.hasNext()) {
                    val v = it.next()
                    val s = v.nextSample()
                    if (v.done) it.remove()
                    else perChannelAccum[v.channelId] = (perChannelAccum[v.channelId] ?: 0f) + s
                }
            }

            instBus[0] = 0f; instBus[1] = 0f
            vocBus[0] = 0f; vocBus[1] = 0f
            backBus[0] = 0f; backBus[1] = 0f
            revSend[0] = 0f; revSend[1] = 0f

            if (includeInst) {
                for (ch in project.channels) {
                    val raw = perChannelAccum[ch.id] ?: continue
                    val audible = if (anyChSolo) ch.soloed else !ch.muted
                    if (!audible) continue
                    val st = chFxStates.getOrPut(ch.id) { ChannelFxState() }
                    channelPair[0] = 0f; channelPair[1] = 0f
                    st.processSample(raw, ch.fx, channelPair)
                    instBus[0] += channelPair[0]
                    instBus[1] += channelPair[1]
                    if (ch.fx.reverbEnabled && ch.fx.reverbMix > 0.01f) {
                        revSend[0] += channelPair[0] * ch.fx.reverbMix
                        revSend[1] += channelPair[1] * ch.fx.reverbMix
                    }
                }
            }

            if (includeVocals) {
                val playPosMs = (frame * 1000.0 / SAMPLE_RATE) + project.inputLatencyMs
                for (vt in project.vocalTracks) {
                    val audible = if (anyVocSolo) vt.soloed else !vt.muted
                    if (!audible) continue
                    var rawL = 0f; var rawR = 0f
                    for (clip in vt.clips) {
                        val take = vt.takes.find { it.id == clip.takeId } ?: continue
                        val pcm = loadedWavs[take.filePath] ?: continue
                        val clipStartMs = (clip.startBar * samplesPerBar * 1000.0 / SAMPLE_RATE) + clip.offsetMs
                        val relMs = playPosMs - clipStartMs
                        val effEndMs = if (clip.trimEndMs > clip.trimStartMs) clip.trimEndMs else take.durationMs
                        val effDurMs = (effEndMs - clip.trimStartMs).coerceAtLeast(0L)
                        if (relMs >= 0.0 && relMs < effDurMs) {
                            val idx = (((relMs + clip.trimStartMs) / 1000.0) * pcm.sampleRate).toInt()
                            if (idx in pcm.samplesMonoOrL.indices) {
                                var fade = 1f
                                if (clip.fadeInMs > 0 && relMs < clip.fadeInMs) fade *= (relMs / clip.fadeInMs).toFloat().coerceIn(0f, 1f)
                                val rem = effDurMs - relMs
                                if (clip.fadeOutMs > 0 && rem < clip.fadeOutMs) fade *= (rem / clip.fadeOutMs).toFloat().coerceIn(0f, 1f)
                                val g = clip.gain * fade
                                rawL += pcm.samplesMonoOrL[idx] * g
                                rawR += pcm.samplesR[idx] * g
                            }
                        }
                    }
                    if (rawL != 0f || rawR != 0f) {
                        val vfx = vFxStates.getOrPut(vt.id) { VocalFxState() }
                        val target = when (vt.bus) {
                            MixBusType.INSTRUMENTAL -> instBus
                            MixBusType.VOCAL -> vocBus
                            MixBusType.BACKING -> backBus
                        }
                        vfx.processStereoSample(rawL, rawR, vt.fx, vt.volume, vt.pan, target, revSend)
                    }
                }
            }

            val instSet = project.busSettings[MixBusType.INSTRUMENTAL] ?: BusSettings()
            val vocSet = project.busSettings[MixBusType.VOCAL] ?: BusSettings()
            val backSet = project.busSettings[MixBusType.BACKING] ?: BusSettings()
            if (!anyBusSolo || instSet.soloed) busStates.getOrPut(MixBusType.INSTRUMENTAL) { BusProcessorState() }.processInPlace(instBus, instSet)
            else { instBus[0] = 0f; instBus[1] = 0f }
            if (!anyBusSolo || vocSet.soloed) busStates.getOrPut(MixBusType.VOCAL) { BusProcessorState() }.processInPlace(vocBus, vocSet)
            else { vocBus[0] = 0f; vocBus[1] = 0f }
            if (!anyBusSolo || backSet.soloed) busStates.getOrPut(MixBusType.BACKING) { BusProcessorState() }.processInPlace(backBus, backSet)
            else { backBus[0] = 0f; backBus[1] = 0f }

            masterBus.processMaster(
                instBus[0] + vocBus[0] + backBus[0],
                instBus[1] + vocBus[1] + backBus[1],
                revSend[0],
                revSend[1],
                project.masterFx,
                masterPair
            )
            if (applyMastering) {
                masteringProc.process(masterPair, project.mastering.copy(enabled = true, bypassedForAB = false))
            }
            floatOut[frame * 2] = masterPair[0].coerceIn(-1f, 1f)
            floatOut[frame * 2 + 1] = masterPair[1].coerceIn(-1f, 1f)
        }
        onProgress(1f)
        floatOut
    }

    suspend fun renderToPcm16(
        project: DawProject,
        exportSongArrangement: Boolean,
        onProgress: (Float) -> Unit = {}
    ): ShortArray {
        val scope = if (exportSongArrangement) ExportScope.FULL_MIX else ExportScope.PATTERN_LOOP
        val floats = renderToFloatStereo(project, scope, onProgress)
        return ShortArray(floats.size) { (floats[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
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
        header.putShort(1)
        header.putShort(2)
        header.putInt(SAMPLE_RATE)
        header.putInt(SAMPLE_RATE * 4)
        header.putShort(4)
        header.putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(byteLen)
        out.write(header.array())

        val buf = ByteBuffer.allocate(minOf(byteLen, 16384)).order(ByteOrder.LITTLE_ENDIAN)
        var i = 0
        while (i < pcm16Stereo.size) {
            buf.clear()
            while (i < pcm16Stereo.size && buf.remaining() >= 2) buf.putShort(pcm16Stereo[i++])
            out.write(buf.array(), 0, buf.position())
        }
        out.flush()
    }

    /**
     * Studio-grade 24-bit Stereo PCM WAV writer (3-byte little-endian samples).
     */
    fun writeWav24(floatStereo: FloatArray, out: OutputStream) {
        val byteLen = floatStereo.size * 3
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + byteLen)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(2) // Stereo
        header.putInt(SAMPLE_RATE)
        header.putInt(SAMPLE_RATE * 2 * 3) // byteRate
        header.putShort(6) // blockAlign
        header.putShort(24) // bitsPerSample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(byteLen)
        out.write(header.array())

        val chunk = ByteArray(12288)
        var pos = 0
        for (sample in floatStereo) {
            val v = (sample.coerceIn(-1f, 1f) * 8_388_607f).toInt()
            chunk[pos++] = (v and 0xFF).toByte()
            chunk[pos++] = ((v shr 8) and 0xFF).toByte()
            chunk[pos++] = ((v shr 16) and 0xFF).toByte()
            if (pos >= chunk.size - 3) {
                out.write(chunk, 0, pos)
                pos = 0
            }
        }
        if (pos > 0) out.write(chunk, 0, pos)
        out.flush()
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        project: DawProject,
        format: ExportFormat,
        scope: ExportScope,
        onProgress: (Float) -> Unit
    ): Long = withContext(Dispatchers.IO) {
        val tempFile = File.createTempFile("cm_export_", ".${format.ext}", context.cacheDir)
        try {
            when (format) {
                ExportFormat.WAV -> {
                    val floats = renderToFloatStereo(project, scope, onProgress)
                    val pcm = ShortArray(floats.size) { (floats[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
                    FileOutputStream(tempFile).use { writeWav(pcm, it) }
                }
                ExportFormat.WAV_24 -> {
                    val floats = renderToFloatStereo(project, scope, onProgress)
                    FileOutputStream(tempFile).use { writeWav24(floats, it) }
                }
                ExportFormat.M4A -> {
                    val floats = renderToFloatStereo(project, scope) { onProgress(it * 0.7f) }
                    val pcm = ShortArray(floats.size) { (floats[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
                    encodeAacM4a(pcm, tempFile)
                    onProgress(1f)
                }
                ExportFormat.MIDI -> {
                    val bytes = encodeStandardMidi(project, scope != ExportScope.PATTERN_LOOP)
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
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) bufferInfo.size = 0
                        if (bufferInfo.size > 0 && muxerStarted) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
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

    fun encodeStandardMidi(project: DawProject, exportSongArrangement: Boolean): ByteArray {
        val ppq = 480
        val ticksPerStep = ppq / 4
        val tracks = mutableListOf<ByteArray>()

        val tempoTrack = ByteArrayOutputStream()
        val td = DataOutputStream(tempoTrack)
        val mpqn = (60_000_000.0 / project.bpm.coerceIn(55, 200)).roundToInt()
        writeVarLen(td, 0)
        td.writeByte(0xFF); td.writeByte(0x51); td.writeByte(0x03)
        td.writeByte((mpqn shr 16) and 0xFF); td.writeByte((mpqn shr 8) and 0xFF); td.writeByte(mpqn and 0xFF)
        writeVarLen(td, 0)
        td.writeByte(0xFF); td.writeByte(0x58); td.writeByte(0x04)
        td.writeByte(project.timeSignatureNum); td.writeByte(2); td.writeByte(24); td.writeByte(8)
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
            } else listOfNotNull(project.activePattern?.let { 0 to it })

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
                val nameBytes = ch.name.take(32).toByteArray(Charsets.US_ASCII)
                writeVarLen(dos, 0); dos.writeByte(0xFF); dos.writeByte(0x03)
                writeVarLen(dos, nameBytes.size); dos.write(nameBytes)
                var lastTick = 0
                events.forEach { ev ->
                    writeVarLen(dos, (ev.tick - lastTick).coerceAtLeast(0))
                    dos.writeByte(ev.status); dos.writeByte(ev.d1); dos.writeByte(ev.d2)
                    lastTick = ev.tick
                }
                writeVarLen(dos, 0); dos.write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
                tracks.add(bs.toByteArray())
            }
        }

        val out = ByteArrayOutputStream()
        val header = DataOutputStream(out)
        header.write("MThd".toByteArray(Charsets.US_ASCII))
        header.writeInt(6); header.writeShort(1); header.writeShort(tracks.size); header.writeShort(ppq)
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
