package com.example.data.model

import java.util.UUID

enum class VocalRole(val label: String, val colorHex: Long) {
    LEAD("Lead Vocal", 0xFFFF8A2B),
    BACKING("Backing Vocal", 0xFF2EE6D6),
    HARMONY("Harmony", 0xFFA855F7),
    AD_LIB("Ad-Lib", 0xFF38BDF8)
}

enum class MixBusType(val label: String, val colorHex: Long) {
    INSTRUMENTAL("Instrumental Bus", 0xFF38BDF8),
    VOCAL("Vocal Bus", 0xFFFF8A2B),
    BACKING("Backing Bus", 0xFF2EE6D6)
}

data class VocalFxChain(
    val highPassHz: Float = 80f,           // 40..250 Hz rumble filter
    val eqLowDb: Float = 0f,               // 120 Hz shelf (-12..+12)
    val eqMidDb: Float = 0f,               // 650 Hz body (-12..+12)
    val eqPresenceDb: Float = 0f,          // 3.5 kHz clarity (-12..+12)
    val eqHighDb: Float = 0f,              // 10 kHz air (-12..+12)
    val compEnabled: Boolean = false,
    val compThresholdDb: Float = -18f,     // -36..0 dB
    val compRatio: Float = 3.0f,           // 1.2..10:1
    val compMakeupDb: Float = 2.0f,        // 0..12 dB
    val deEsserEnabled: Boolean = false,
    val deEsserAmount: Float = 0.35f,      // 0..1
    val noiseReductionEnabled: Boolean = false,
    val noiseReductionAmount: Float = 0.3f,// 0..1
    val gateEnabled: Boolean = false,
    val gateThresholdDb: Float = -42f,     // -60..-15 dB
    val reverbEnabled: Boolean = false,
    val reverbMix: Float = 0.22f,          // 0..1
    val reverbDecay: Float = 0.48f,        // 0..1
    val delayEnabled: Boolean = false,
    val delayMix: Float = 0.16f,           // 0..0.8
    val delayTimeMs: Int = 260,            // 90..600 ms
    val pitchCorrectionEnabled: Boolean = false, // Always OFF by default!
    val pitchCorrectionStrength: Float = 0.25f,  // 0..1 subtle by default
    val doublerEnabled: Boolean = false,
    val doublerMix: Float = 0.24f,         // 0..1
    val stereoWidth: Float = 1.0f,         // 0..1.8
    val saturationEnabled: Boolean = false,
    val saturationDrive: Float = 0.18f,    // 0..1
    val limiterEnabled: Boolean = true,
    val limiterCeilingDb: Float = -1.0f    // -6..0 dB
)

data class VocalTake(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val filePath: String,
    val sampleRate: Int = 44100,
    val channelCount: Int = 1,
    val durationMs: Long = 0L,
    val peakDb: Float = -60f,
    val rmsDb: Float = -60f,
    val clippedSamples: Int = 0,
    val noiseFloorDb: Float = -60f,
    val waveformPeaks: List<Float> = emptyList(),
    val recordedAt: Long = System.currentTimeMillis()
)

data class VocalClip(
    val id: String = UUID.randomUUID().toString(),
    val takeId: String,
    val label: String,
    val startBar: Float = 0f,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,     // 0 means full take length
    val fadeInMs: Long = 20L,
    val fadeOutMs: Long = 35L,
    val gain: Float = 1.0f,       // 0..2.0
    val offsetMs: Long = 0L,      // fine alignment nudge (-300..+300ms)
    val reversed: Boolean = false,
    val pitchSemitones: Int = 0,  // -12..+12 semitones
    val playbackRate: Float = 1.0f // 0.5x..2.0x speed
)

data class VocalTrack(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val role: VocalRole = VocalRole.LEAD,
    val colorHex: Long = role.colorHex,
    val bus: MixBusType = if (role == VocalRole.LEAD) MixBusType.VOCAL else MixBusType.BACKING,
    val muted: Boolean = false,
    val soloed: Boolean = false,
    val volume: Float = 0.88f,
    val pan: Float = 0f,
    val fx: VocalFxChain = VocalFxChain(),
    val takes: List<VocalTake> = emptyList(),
    val activeTakeId: String? = null,
    val clips: List<VocalClip> = emptyList(),
    val activePresetName: String = "Natural"
)

data class BusSettings(
    val volume: Float = 0.9f,
    val pan: Float = 0f,
    val eqLowDb: Float = 0f,
    val eqHighDb: Float = 0f,
    val compRatio: Float = 1.8f,
    val compEnabled: Boolean = false,
    val muted: Boolean = false,
    val soloed: Boolean = false
)

data class MasteringSettings(
    val enabled: Boolean = true,
    val bypassedForAB: Boolean = false,
    val eqLowDb: Float = 0f,
    val eqMidDb: Float = 0f,
    val eqHighDb: Float = 0f,
    val multibandEnabled: Boolean = false,
    val mbLowGainDb: Float = 0f,
    val mbMidGainDb: Float = 0f,
    val mbHighGainDb: Float = 0f,
    val stereoWidth: Float = 1.0f,
    val limiterEnabled: Boolean = true,
    val limiterDriveDb: Float = 0f,
    val limiterCeilingDb: Float = -0.3f,
    val targetLufs: Float = -14.0f
)

data class SavedVocalPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val genreTag: String,
    val fx: VocalFxChain
)

enum class LoudnessTarget(val label: String, val targetLufs: Float, val ceilingDb: Float) {
    STREAMING("Streaming (-14 LUFS)", -14f, -1.0f),
    LOUD_CLUB("Club / Afro (-10 LUFS)", -10f, -0.3f),
    DYNAMIC("Dynamic / Soul (-16 LUFS)", -16f, -1.2f),
    CD_MASTER("Warm Master (-12 LUFS)", -12f, -0.5f)
}

object BuiltInVocalPresets {
    val ALL: List<SavedVocalPreset> = listOf(
        SavedVocalPreset(
            id = "builtin_natural",
            name = "Natural",
            genreTag = "Clean",
            fx = VocalFxChain(highPassHz = 80f, compEnabled = false, reverbEnabled = false, pitchCorrectionEnabled = false)
        ),
        SavedVocalPreset(
            id = "builtin_soulful_amapiano",
            name = "Soulful Amapiano",
            genreTag = "Amapiano",
            fx = VocalFxChain(
                highPassHz = 90f, eqLowDb = -1f, eqMidDb = 0.5f, eqPresenceDb = 2.0f, eqHighDb = 2.5f,
                compEnabled = true, compThresholdDb = -18f, compRatio = 2.8f, compMakeupDb = 2.5f,
                deEsserEnabled = true, deEsserAmount = 0.35f,
                reverbEnabled = true, reverbMix = 0.32f, reverbDecay = 0.58f,
                delayEnabled = true, delayMix = 0.16f, delayTimeMs = 268,
                stereoWidth = 1.15f, saturationEnabled = true, saturationDrive = 0.14f,
                pitchCorrectionEnabled = false // Preserves natural vocal character
            )
        ),
        SavedVocalPreset(
            id = "builtin_emotional_rap",
            name = "Emotional Rap",
            genreTag = "Rap",
            fx = VocalFxChain(
                highPassHz = 85f, eqLowDb = 1.2f, eqMidDb = -0.5f, eqPresenceDb = 2.6f, eqHighDb = 1.8f,
                compEnabled = true, compThresholdDb = -20f, compRatio = 3.6f, compMakeupDb = 3.5f,
                deEsserEnabled = true, deEsserAmount = 0.42f,
                gateEnabled = true, gateThresholdDb = -44f,
                reverbEnabled = true, reverbMix = 0.28f, reverbDecay = 0.52f,
                delayEnabled = true, delayMix = 0.2f, delayTimeMs = 326,
                saturationEnabled = true, saturationDrive = 0.18f,
                pitchCorrectionEnabled = false
            )
        ),
        SavedVocalPreset(
            id = "builtin_melodic_rap",
            name = "Melodic Rap",
            genreTag = "Melodic",
            fx = VocalFxChain(
                highPassHz = 100f, eqLowDb = -1.5f, eqPresenceDb = 3.0f, eqHighDb = 3.2f,
                compEnabled = true, compThresholdDb = -19f, compRatio = 3.8f, compMakeupDb = 3.5f,
                deEsserEnabled = true, deEsserAmount = 0.45f,
                reverbEnabled = true, reverbMix = 0.34f, reverbDecay = 0.6f,
                delayEnabled = true, delayMix = 0.22f, delayTimeMs = 234,
                doublerEnabled = true, doublerMix = 0.22f, stereoWidth = 1.25f,
                saturationEnabled = true, saturationDrive = 0.2f,
                pitchCorrectionEnabled = false
            )
        ),
        SavedVocalPreset(
            id = "builtin_melodic_drill",
            name = "Melodic Drill",
            genreTag = "Drill",
            fx = VocalFxChain(
                highPassHz = 110f, eqLowDb = -2.0f, eqMidDb = 0.8f, eqPresenceDb = 3.5f, eqHighDb = 2.8f,
                compEnabled = true, compThresholdDb = -21f, compRatio = 4.5f, compMakeupDb = 4.0f,
                deEsserEnabled = true, deEsserAmount = 0.48f,
                gateEnabled = true, gateThresholdDb = -40f,
                reverbEnabled = true, reverbMix = 0.22f, reverbDecay = 0.45f,
                delayEnabled = true, delayMix = 0.18f, delayTimeMs = 211,
                doublerEnabled = true, doublerMix = 0.18f, stereoWidth = 1.2f,
                saturationEnabled = true, saturationDrive = 0.26f,
                pitchCorrectionEnabled = false
            )
        )
    )
}

fun defaultMixBuses(): Map<MixBusType, BusSettings> = mapOf(
    MixBusType.INSTRUMENTAL to BusSettings(volume = 0.88f),
    MixBusType.VOCAL to BusSettings(volume = 0.94f, compEnabled = true, compRatio = 2.2f),
    MixBusType.BACKING to BusSettings(volume = 0.78f, eqLowDb = -1.5f)
)
