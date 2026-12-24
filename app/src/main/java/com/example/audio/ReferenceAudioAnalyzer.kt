package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sqrt

data class ReferenceAnalysisResult(
    val fileName: String,
    val durationSeconds: Float,
    val estimatedBpm: Int,
    val energyLevel: String,
    val moodEstimate: String,
    val brightnessEstimate: String,
    val arrangementTip: String,
    val rmsEnergy: Float
)

object ReferenceAudioAnalyzer {

    suspend fun analyze(context: Context, uri: Uri, displayName: String): ReferenceAnalysisResult =
        withContext(Dispatchers.Default) {
            val extractor = MediaExtractor()
            var sampleRate = 44100
            var channelCount = 2
            var durationUs = 0L
            val envelope = mutableListOf<Float>()
            var zeroCrossings = 0L
            var totalSamples = 0L

            try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    extractor.setDataSource(pfd.fileDescriptor)
                } ?: error("Cannot open audio file")

                var audioTrack = -1
                var mime = ""
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val m = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                    if (m.startsWith("audio/")) {
                        audioTrack = i
                        mime = m
                        sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channelCount = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                            durationUs = fmt.getLong(MediaFormat.KEY_DURATION)
                        }
                        break
                    }
                }
                if (audioTrack < 0) error("No audio track found in selected file")
                extractor.selectTrack(audioTrack)

                val codec = MediaCodec.createDecoderByType(mime)
                codec.configure(extractor.getTrackFormat(audioTrack), null, null, 0)
                codec.start()

                val info = MediaCodec.BufferInfo()
                var eosIn = false
                var eosOut = false
                var winEnergy = 0.0
                var winCount = 0
                val winSize = (sampleRate * 0.04f).toInt().coerceAtLeast(512) // 40ms envelope frames
                var prevSign = 0
                val maxAnalyzeFrames = sampleRate * 35L // Analyze first 35 seconds for fast mobile speed

                try {
                    while (!eosOut && totalSamples < maxAnalyzeFrames) {
                        if (!eosIn) {
                            val inIdx = codec.dequeueInputBuffer(10_000)
                            if (inIdx >= 0) {
                                val buf = codec.getInputBuffer(inIdx)!!
                                val read = extractor.readSampleData(buf, 0)
                                if (read < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    eosIn = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                        }
                        val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                        if (outIdx >= 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)!!
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val shortBuf = outBuf.order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            while (shortBuf.hasRemaining()) {
                                val s = shortBuf.get() / 32768f
                                if (channelCount > 1 && shortBuf.hasRemaining()) {
                                    shortBuf.get() // skip right channel for fast mono envelope
                                }
                                winEnergy += (s * s).toDouble()
                                winCount++
                                totalSamples++
                                val sign = if (s >= 0f) 1 else -1
                                if (prevSign != 0 && sign != prevSign) zeroCrossings++
                                prevSign = sign
                                if (winCount >= winSize) {
                                    envelope.add(sqrt(winEnergy / winCount).toFloat())
                                    winEnergy = 0.0
                                    winCount = 0
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) eosOut = true
                        }
                    }
                } finally {
                    runCatching { codec.stop() }
                    runCatching { codec.release() }
                }
            } finally {
                runCatching { extractor.release() }
            }

            val durationSec = if (durationUs > 0L) durationUs / 1_000_000f else (totalSamples.toFloat() / sampleRate)
            val avgRms = if (envelope.isNotEmpty()) envelope.average().toFloat() else 0.1f
            val zcr = if (totalSamples > 0) zeroCrossings.toFloat() / totalSamples else 0.05f

            // Estimate tempo via onset-strength autocorrelation across 75..160 BPM
            val onsets = FloatArray(envelope.size)
            for (i in 1 until envelope.size) {
                onsets[i] = (envelope[i] - envelope[i - 1]).coerceAtLeast(0f)
            }
            var bestBpm = 112
            var bestScore = -1f
            val framesPerSec = 1f / 0.04f
            for (bpm in 76..158) {
                val lag = ((60f / bpm) * framesPerSec).toInt().coerceIn(5, onsets.size / 2 + 1)
                if (lag >= onsets.size) continue
                var corr = 0f
                for (i in 0 until onsets.size - lag) {
                    corr += onsets[i] * onsets[i + lag]
                }
                if (corr > bestScore) {
                    bestScore = corr
                    bestBpm = bpm
                }
            }

            val energy = when {
                avgRms > 0.24f -> "High / Club-Ready"
                avgRms > 0.13f -> "Balanced / Grooving"
                else -> "Intimate / Atmospheric"
            }
            val brightness = when {
                zcr > 0.14f -> "Bright / Percussion-Forward"
                zcr > 0.07f -> "Warm / Mid-Focused"
                else -> "Dark / Sub-Heavy"
            }
            val mood = when {
                bestBpm in 108..116 && avgRms > 0.1f -> "Soulful Amapiano Groove"
                bestBpm >= 134 -> "Energetic Drill / Trap Bounce"
                bestBpm <= 96 && zcr < 0.09f -> "Emotional / Moody Rap"
                else -> "Melodic / Modern Vibe"
            }
            val tip = "Original suggestion: Start near $bestBpm BPM with a ${if (zcr < 0.09f) "warm filtered piano & deep sub" else "crisp shaker & soulful keys"}. Build an 8-bar intro before dropping drums at bar 9."

            ReferenceAnalysisResult(
                fileName = displayName,
                durationSeconds = durationSec,
                estimatedBpm = bestBpm,
                energyLevel = energy,
                moodEstimate = mood,
                brightnessEstimate = brightness,
                arrangementTip = tip,
                rmsEnergy = avgRms
            )
        }
}
