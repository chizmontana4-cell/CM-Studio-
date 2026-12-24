package com.example.data.model

import java.util.UUID

enum class SoundCategory(val label: String) {
    AMAPIANO("Amapiano"),
    DRUMS("Drums & Perc"),
    BASS("Bass & 808"),
    KEYS("Keys & Piano"),
    MELODIC("Pads & Leads"),
    DRILL("Drill & Trap")
}

enum class InstrumentType(
    val displayName: String,
    val category: SoundCategory,
    val isDrum: Boolean,
    val defaultPitch: Int,
    val defaultColor: Long,
    val shortCode: String,
    val description: String
) {
    LOG_DRUM_DEEP("Deep Log Drum", SoundCategory.AMAPIANO, false, 41, 0xFFA855F7, "LOG", "Warm pitch-dropping South African Amapiano log drum"),
    LOG_DRUM_MELODIC("Melodic Log Drum", SoundCategory.AMAPIANO, false, 48, 0xFFC084FC, "MLG", "Punchy harmonic log drum voiced for sliding fills"),
    KICK_AMAPIANO("Amapiano Kick", SoundCategory.DRUMS, true, 36, 0xFFFF8A2B, "KCK", "Soft rounded low-end kick built for 112 BPM grooves"),
    KICK_808("Trap / Rap Kick", SoundCategory.DRUMS, true, 36, 0xFFEA580C, "K80", "Tight punchy chest-hit kick for rap & drill"),
    SNARE_CRISP("Crisp Snare", SoundCategory.DRUMS, true, 38, 0xFF2EE6D6, "SNR", "Snappy body snare with airy top crack"),
    CLAP_WIDE("Wide Clap", SoundCategory.DRUMS, true, 39, 0xFF14B8A6, "CLP", "Layered multi-tap studio clap"),
    HIHAT_CLOSED("Closed Hat", SoundCategory.DRUMS, true, 42, 0xFF94A3B8, "CHH", "Tight metallic closed hi-hat"),
    HIHAT_OPEN("Open Hat", SoundCategory.DRUMS, true, 46, 0xFFCBD5E1, "OHH", "Shimmering decaying open hi-hat"),
    SHAKER_AMAPIANO("Amapiano Shaker", SoundCategory.AMAPIANO, true, 70, 0xFFFACC15, "SHK", "Organic groove shaker with rhythmic attack"),
    CONGA_PERC("Conga / Perc", SoundCategory.AMAPIANO, true, 63, 0xFFF59E0B, "PRC", "Resonant wooden hand percussion"),
    DRILL_HAT("Drill Hat", SoundCategory.DRILL, true, 42, 0xFF64748B, "DHH", "Razor-sharp metallic drill hat for rapid rolls"),
    BASS_DEEP_SUB("Deep Sub Bass", SoundCategory.BASS, false, 36, 0xFFFB7185, "SUB", "Lush rounded analog sub foundation"),
    BASS_SLIDING_808("Sliding 808", SoundCategory.DRILL, false, 38, 0xFFF43F5E, "808", "Long sustaining drill/trap 808 with saturation"),
    PIANO_SOULFUL("Soulful EPiano", SoundCategory.KEYS, false, 60, 0xFF38BDF8, "EPN", "Warm Rhodes-style electric piano for chords"),
    PIANO_ACOUSTIC("Acoustic Piano", SoundCategory.KEYS, false, 60, 0xFF60A5FA, "PNO", "Bright expressive studio piano"),
    PIANO_DARK("Dark Piano", SoundCategory.KEYS, false, 57, 0xFF3B82F6, "DPN", "Moody low-filtered piano for emotional rap & drill"),
    PAD_ATMOSPHERIC("Atmosphere Pad", SoundCategory.MELODIC, false, 60, 0xFF818CF8, "PAD", "Detuned lush evolving stereo pad"),
    SYNTH_LEAD("Soft Synth Lead", SoundCategory.MELODIC, false, 67, 0xFF22C55E, "SYN", "Expressive melodic lead with smooth attack"),
    STRINGS_ENSEMBLE("Emotional Strings", SoundCategory.MELODIC, false, 60, 0xFFA78BFA, "STR", "Warm bowed string section texture"),
    GUITAR_PLUCK("Guitar Pluck", SoundCategory.MELODIC, false, 64, 0xFFEAB308, "GTR", "Intimate acoustic-like plucked guitar tone"),
    BELL_SOFT("Afro Bell", SoundCategory.MELODIC, false, 72, 0xFF2DD4BF, "BEL", "Shimmering crystalline bell for hooks & chords"),
    PLUCK_SYNTH("Melodic Pluck", SoundCategory.MELODIC, false, 65, 0xFFF472B6, "PLK", "Punchy modern afro/drill melodic synth pluck")
}

enum class GenrePreset(
    val title: String,
    val subtitle: String,
    val defaultBpm: Int,
    val defaultKey: String,
    val defaultScale: ScaleType,
    val accentHex: Long
) {
    SOULFUL_AMAPIANO("Soulful Amapiano", "Warm EPiano chords, shakers & deep log drum", 112, "F", ScaleType.MINOR, 0xFFFF8A2B),
    PRIVATE_SCHOOL_AMAPIANO("Private School", "Jazzy extensions, lush pads & laid-back bounce", 113, "C", ScaleType.DORIAN, 0xFF2EE6D6),
    DEEP_AMAPIANO("Deep Amapiano", "Hypnotic percussion & rolling bass movement", 111, "D", ScaleType.MINOR, 0xFFA855F7),
    EMOTIONAL_AMAPIANO("Emotional Amapiano", "Heartfelt keys, soft strings & gentle log drum", 110, "A", ScaleType.MINOR, 0xFF38BDF8),
    AFRO_SOUL("Afro-Soul", "Organic perc, warm guitar pluck & silky chords", 102, "G", ScaleType.MAJOR, 0xFF22C55E),
    EMOTIONAL_RAP("Emotional Rap", "Dark piano progressions, lush pads & 808s", 92, "C#", ScaleType.MINOR, 0xFF60A5FA),
    MELODIC_RAP("Melodic Rap", "Dreamy keys, crisp trap drums & sub bass", 128, "E", ScaleType.MINOR, 0xFF818CF8),
    MELODIC_DRILL("Melodic Drill", "Sliding 808s, syncopated hats & haunting piano", 142, "D", ScaleType.HARMONIC_MINOR, 0xFFFF4D6D),
    HIP_HOP("Hip-Hop", "Classic boom-bap swing, warm bass & keys", 94, "A", ScaleType.PENTATONIC_MINOR, 0xFFFACC15)
}

enum class ScaleType(val label: String, val intervals: List<Int>) {
    MAJOR("Major", listOf(0, 2, 4, 5, 7, 9, 11)),
    MINOR("Natural Minor", listOf(0, 2, 3, 5, 7, 8, 10)),
    DORIAN("Dorian", listOf(0, 2, 3, 5, 7, 9, 10)),
    HARMONIC_MINOR("Harmonic Minor", listOf(0, 2, 3, 5, 7, 8, 11)),
    PENTATONIC_MINOR("Minor Pent", listOf(0, 3, 5, 7, 10)),
    PHRYGIAN("Phrygian", listOf(0, 1, 3, 5, 7, 8, 10))
}

enum class SongSection(val label: String, val colorHex: Long) {
    INTRO("Intro", 0xFF38BDF8),
    VERSE("Verse", 0xFF2EE6D6),
    CHORUS("Chorus", 0xFFFF8A2B),
    BRIDGE("Bridge", 0xFFA855F7),
    OUTRO("Outro", 0xFF64748B)
}

data class ChannelFx(
    val volume: Float = 0.8f,
    val pan: Float = 0f,
    val eqLow: Float = 0f,          // -12..+12 dB
    val eqMid: Float = 0f,
    val eqHigh: Float = 0f,
    val filterCutoff: Float = 1f,   // 0.08..1.0 normalized
    val filterEnabled: Boolean = false,
    val reverbMix: Float = 0.18f,
    val reverbEnabled: Boolean = false,
    val delayMix: Float = 0.15f,
    val delayTimeMs: Int = 280,
    val delayEnabled: Boolean = false,
    val distortionDrive: Float = 0.2f,
    val distortionEnabled: Boolean = false,
    val compressorRatio: Float = 0.4f,
    val compressorEnabled: Boolean = false,
    val chorusMix: Float = 0.25f,
    val chorusEnabled: Boolean = false,
    val stereoWidth: Float = 1.0f
)

data class StepEvent(
    val stepIndex: Int,
    val velocity: Float = 0.85f,
    val pitchOffset: Int = 0
)

data class MidiNote(
    val id: String = UUID.randomUUID().toString(),
    val pitch: Int,                 // MIDI note 24..96
    val startStep: Float,           // 0..patternLengthSteps
    val durationSteps: Float = 1f,
    val velocity: Float = 0.82f
)

data class Channel(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val instrumentType: InstrumentType,
    val colorHex: Long = instrumentType.defaultColor,
    val muted: Boolean = false,
    val soloed: Boolean = false,
    val fx: ChannelFx = ChannelFx(),
    val attackScale: Float = 1f,
    val decayScale: Float = 1f,
    val pitchSemitones: Int = 0
)

data class Pattern(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val lengthSteps: Int = 16,
    val swing: Float = 0.0f,        // 0..0.5
    val stepsByChannel: Map<String, List<StepEvent>> = emptyMap(),
    val notesByChannel: Map<String, List<MidiNote>> = emptyMap()
)

data class PlaylistTrack(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val colorHex: Long,
    val volume: Float = 1.0f,
    val pan: Float = 0f,
    val muted: Boolean = false,
    val soloed: Boolean = false
)

data class PlaylistClip(
    val id: String = UUID.randomUUID().toString(),
    val trackId: String,
    val patternId: String,
    val startBar: Int,
    val lengthBars: Int = 4,
    val label: String,
    val sectionType: SongSection = SongSection.VERSE
)

data class MasterFx(
    val volume: Float = 0.85f,
    val limiterThreshold: Float = 0.92f,
    val limiterEnabled: Boolean = true,
    val eqLow: Float = 0f,
    val eqHigh: Float = 0f,
    val reverbTail: Float = 0.45f
)

data class AiEditRecord(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val prompt: String,
    val summary: String,
    val changesCount: Int,
    val source: String = "CHIZ AI"
)

data class DawProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Untitled Beat",
    val genre: GenrePreset = GenrePreset.SOULFUL_AMAPIANO,
    val bpm: Int = 112,
    val timeSignatureNum: Int = 4,
    val timeSignatureDen: Int = 4,
    val rootKey: String = "F",
    val scale: ScaleType = ScaleType.MINOR,
    val channels: List<Channel> = emptyList(),
    val patterns: List<Pattern> = emptyList(),
    val activePatternId: String = "",
    val playlistTracks: List<PlaylistTrack> = emptyList(),
    val playlistClips: List<PlaylistClip> = emptyList(),
    val masterFx: MasterFx = MasterFx(),
    val favoriteSounds: Set<InstrumentType> = emptySet(),
    val aiHistory: List<AiEditRecord> = emptyList(),
    val vocalTracks: List<VocalTrack> = emptyList(),
    val busSettings: Map<MixBusType, BusSettings> = defaultMixBuses(),
    val mastering: MasteringSettings = MasteringSettings(),
    val savedVocalPresets: List<SavedVocalPreset> = emptyList(),
    val inputLatencyMs: Int = 0,
    val loopEnabled: Boolean = false,
    val loopStartBar: Int = 0,
    val loopEndBar: Int = 8,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val activePattern: Pattern?
        get() = patterns.find { it.id == activePatternId } ?: patterns.firstOrNull()

    val totalBars: Int
        get() {
            val clipMax = playlistClips.maxOfOrNull { it.startBar + it.lengthBars } ?: 8
            val vocalMax = vocalTracks.flatMap { vt ->
                vt.clips.map { c ->
                    val takeDurMs = vt.takes.find { it.id == c.takeId }?.durationMs ?: 0L
                    val effectiveMs = if (c.trimEndMs > c.trimStartMs) (c.trimEndMs - c.trimStartMs) else (takeDurMs - c.trimStartMs).coerceAtLeast(0L)
                    val msPerBar = (60_000.0 / bpm.coerceIn(55, 200)) * 4.0
                    (c.startBar + (effectiveMs / msPerBar)).toInt() + 1
                }
            }.maxOrNull() ?: 8
            return maxOf(clipMax, vocalMax, 8)
        }
}

enum class StudioTab(val label: String) {
    SONG("Playlist"),
    RACK("Rack"),
    KEYS("Keys"),
    MIX("Mixer"),
    SOUNDS("Sounds"),
    INSTRUMENTS("Instr"),
    EFFECTS("FX"),
    VOCAL("Vocal"),
    MASTER("Master")
}
