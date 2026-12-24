package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.example.data.model.VocalTake
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

private const val TAG = "VocalRecorder"

data class AudioInputDevice(
    val id: Int,
    val name: String,
    val typeLabel: String,
    val deviceInfo: AudioDeviceInfo?
)

data class RecordingMeterState(
    val isRecording: Boolean = false,
    val isMonitoring: Boolean = false,
    val countInBeatsLeft: Int = 0,
    val inputLevel: Float = 0f,
    val inputPeakDb: Float = -60f,
    val isClipping: Boolean = false,
    val elapsedMs: Long = 0L,
    val liveWaveform: List<Float> = emptyList()
)

class VocalRecorder(private val context: Context) {

    private val _meter = MutableStateFlow(RecordingMeterState())
    val meter: StateFlow<RecordingMeterState> = _meter.asStateFlow()

    @Volatile private var recordingFlag = false
    private var recordThread: Thread? = null
    private var activeFile: File? = null

    fun listInputDevices(): List<AudioInputDevice> {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val list = mutableListOf(
            AudioInputDevice(id = -1, name = "System Default Mic", typeLabel = "Auto", deviceInfo = null)
        )
        runCatching {
            val devices = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
            devices.forEach { d ->
                val typeName = when (d.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in"
                    AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Mic"
                    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Interface"
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Wireless BT"
                    else -> if (Build.VERSION.SDK_INT >= 31 && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET) "BLE Wireless" else "External"
                }
                val label = d.productName?.toString()?.takeIf { it.isNotBlank() } ?: "$typeName Mic"
                list.add(AudioInputDevice(id = d.id, name = label, typeLabel = typeName, deviceInfo = d))
            }
        }
        return list.distinctBy { it.name + it.typeLabel }
    }

    @SuppressLint("MissingPermission")
    fun startRecording(
        takeName: String,
        preferredDevice: AudioInputDevice?,
        stereo: Boolean = false,
        onTakeSaved: (VocalTake) -> Unit,
        onError: (String) -> Unit
    ) {
        if (recordingFlag) return
        val dir = File(context.filesDir, "recordings").apply { mkdirs() }
        val file = File(dir, "vocal_${UUID.randomUUID()}.wav")
        activeFile = file

        val channelConfig = if (stereo) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO
        val channelCount = if (stereo) 2 else 1
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, channelConfig, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(4096)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                channelConfig,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        } catch (e: Exception) {
            Log.e(TAG, "AudioRecord creation failed", e)
            onError("Microphone unavailable: ${e.localizedMessage}")
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            onError("Could not initialize microphone hardware.")
            return
        }

        if (preferredDevice?.deviceInfo != null) {
            runCatching { recorder.setPreferredDevice(preferredDevice.deviceInfo) }
        }

        recordingFlag = true
        val startMs = System.currentTimeMillis()
        recordThread = Thread({
            val raf = RandomAccessFile(file, "rw")
            val shortBuf = ShortArray(1024)
            val byteBuf = ByteBuffer.allocate(shortBuf.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            val liveWave = ArrayDeque<Float>()
            val allPeaks = mutableListOf<Float>()
            val frameRmsHistory = mutableListOf<Float>()
            var totalPcmBytes = 0L
            var maxAbsSample = 0f
            var clipped = 0
            var energySum = 0.0
            var sampleCount = 0L

            try {
                // Write placeholder 44-byte WAV header
                raf.write(ByteArray(44))
                recorder.startRecording()

                while (recordingFlag) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read <= 0) continue

                    byteBuf.clear()
                    var chunkPeak = 0f
                    var chunkSq = 0.0
                    for (i in 0 until read) {
                        val s = shortBuf[i]
                        byteBuf.putShort(s)
                        val norm = abs(s.toFloat() / 32768f)
                        if (norm > chunkPeak) chunkPeak = norm
                        if (norm > maxAbsSample) maxAbsSample = norm
                        if (norm >= 0.985f) clipped++
                        chunkSq += (norm * norm).toDouble()
                        energySum += (norm * norm).toDouble()
                        sampleCount++
                    }
                    raf.write(byteBuf.array(), 0, read * 2)
                    totalPcmBytes += read * 2L

                    val chunkRms = sqrt(chunkSq / read.coerceAtLeast(1)).toFloat()
                    frameRmsHistory.add(chunkRms)
                    allPeaks.add(chunkPeak)
                    if (liveWave.size >= 80) liveWave.removeFirst()
                    liveWave.addLast(chunkPeak)

                    val db = if (chunkPeak > 1e-5f) 20f * log10(chunkPeak) else -60f
                    _meter.value = RecordingMeterState(
                        isRecording = true,
                        inputLevel = chunkPeak.coerceIn(0f, 1f),
                        inputPeakDb = db.coerceIn(-60f, 0f),
                        isClipping = chunkPeak >= 0.985f,
                        elapsedMs = System.currentTimeMillis() - startMs,
                        liveWaveform = liveWave.toList()
                    )
                }

                // Finalize valid PCM WAV header
                writeWavHeaderInPlace(raf, totalPcmBytes, SAMPLE_RATE, channelCount, 16)
            } catch (e: Exception) {
                Log.e(TAG, "Recording failed", e)
                onError("Recording interrupted: ${e.localizedMessage}")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { raf.close() }
                recordingFlag = false
                _meter.value = RecordingMeterState(isRecording = false)
            }

            if (totalPcmBytes > 1000L) {
                val durationMs = ((totalPcmBytes / (2L * channelCount)) * 1000L) / SAMPLE_RATE
                val peakDb = if (maxAbsSample > 1e-5f) 20f * log10(maxAbsSample) else -60f
                val overallRms = if (sampleCount > 0) sqrt(energySum / sampleCount).toFloat() else 0f
                val rmsDb = if (overallRms > 1e-5f) 20f * log10(overallRms) else -60f
                val sortedRms = frameRmsHistory.sorted()
                val noiseFloorLin = if (sortedRms.isNotEmpty()) sortedRms[(sortedRms.size * 0.12f).toInt().coerceIn(0, sortedRms.lastIndex)] else 0.001f
                val noiseFloorDb = if (noiseFloorLin > 1e-5f) 20f * log10(noiseFloorLin) else -60f
                val downsampled = downsamplePeaks(allPeaks, 120)

                val take = VocalTake(
                    name = takeName,
                    filePath = file.absolutePath,
                    sampleRate = SAMPLE_RATE,
                    channelCount = channelCount,
                    durationMs = durationMs,
                    peakDb = peakDb.coerceIn(-60f, 0f),
                    rmsDb = rmsDb.coerceIn(-60f, 0f),
                    clippedSamples = clipped,
                    noiseFloorDb = noiseFloorDb.coerceIn(-60f, 0f),
                    waveformPeaks = downsampled
                )
                onTakeSaved(take)
            } else {
                file.delete()
            }
        }, "CM-VocalRecorder").apply {
            isDaemon = true
            start()
        }
    }

    fun stopRecording() {
        recordingFlag = false
    }

    fun setCountInBeats(beats: Int) {
        _meter.value = _meter.value.copy(countInBeatsLeft = beats)
    }

    private fun downsamplePeaks(raw: List<Float>, target: Int): List<Float> {
        if (raw.isEmpty()) return emptyList()
        if (raw.size <= target) return raw
        val step = raw.size.toFloat() / target
        return (0 until target).map { i ->
            val start = (i * step).toInt()
            val end = ((i + 1) * step).toInt().coerceIn(start + 1, raw.size)
            raw.subList(start, end).maxOrNull() ?: 0f
        }
    }

    private fun writeWavHeaderInPlace(
        raf: RandomAccessFile,
        dataBytes: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = (channels * (bitsPerSample / 8)).toShort()
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt((36 + dataBytes).toInt())
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign)
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataBytes.toInt())
        raf.seek(0)
        raf.write(header.array())
    }
}

/**
 * Loads raw uncompressed PCM WAV bytes from private storage into normalized stereo floats [-1, 1].
 */
object WavFileReader {
    data class PcmData(val samplesMonoOrL: FloatArray, val samplesR: FloatArray, val sampleRate: Int, val channels: Int)

    fun readWav(filePath: String): PcmData? {
        val f = File(filePath)
        if (!f.exists() || f.length() < 46) return null
        return runCatching {
            val bytes = f.readBytes()
            val buf = ByteBuffer.wrap(bytes, 44, bytes.size - 44).order(ByteOrder.LITTLE_ENDIAN)
            val channels = ByteBuffer.wrap(bytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceIn(1, 2)
            val sampleRate = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val frames = (bytes.size - 44) / (2 * channels)
            val left = FloatArray(frames)
            val right = FloatArray(frames)
            for (i in 0 until frames) {
                val l = buf.short / 32768f
                val r = if (channels == 2) buf.short / 32768f else l
                left[i] = l
                right[i] = r
            }
            PcmData(left, right, sampleRate, channels)
        }.getOrNull()
    }
}
