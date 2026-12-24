package com.example.data.model

import java.util.UUID

object GenrePresets {

    /**
     * Creates a genuinely empty DAW project with zero demo channels, zero demo notes,
     * and zero demo clips — ready for the artist to build from scratch.
     */
    fun createEmptyProject(
        name: String = "Untitled Project",
        bpm: Int = 112,
        rootKey: String = "F",
        scale: ScaleType = ScaleType.MINOR
    ): DawProject {
        val cleanName = name.trim().ifBlank { "Untitled Project" }
        val pat = Pattern(name = "Pattern 1", lengthSteps = 16, swing = 0f)
        val tr1 = PlaylistTrack(name = "Track 1", colorHex = 0xFFFF8A2B)
        return DawProject(
            name = cleanName,
            genre = GenrePreset.SOULFUL_AMAPIANO,
            bpm = bpm.coerceIn(55, 200),
            rootKey = rootKey,
            scale = scale,
            channels = emptyList(),
            patterns = listOf(pat),
            activePatternId = pat.id,
            playlistTracks = listOf(tr1),
            playlistClips = emptyList(),
            vocalTracks = emptyList(),
            favoriteSounds = emptySet(),
            aiHistory = emptyList(),
            loopEnabled = false,
            loopStartBar = 0,
            loopEndBar = 8
        )
    }

    fun createProject(preset: GenrePreset, customName: String? = null): DawProject {
        val title = customName?.takeIf { it.isNotBlank() } ?: "${preset.title} Session"
        return when (preset) {
            GenrePreset.SOULFUL_AMAPIANO,
            GenrePreset.PRIVATE_SCHOOL_AMAPIANO,
            GenrePreset.DEEP_AMAPIANO,
            GenrePreset.EMOTIONAL_AMAPIANO -> buildAmapianoProject(preset, title)
            GenrePreset.MELODIC_DRILL -> buildDrillProject(preset, title)
            GenrePreset.EMOTIONAL_RAP,
            GenrePreset.MELODIC_RAP,
            GenrePreset.HIP_HOP -> buildRapProject(preset, title)
            GenrePreset.AFRO_SOUL -> buildAfroSoulProject(preset, title)
        }
    }

    private fun buildAmapianoProject(preset: GenrePreset, title: String): DawProject {
        val kick = Channel(name = "Kick", instrumentType = InstrumentType.KICK_AMAPIANO, fx = ChannelFx(volume = 0.88f, compressorEnabled = true))
        val shaker = Channel(name = "Shaker", instrumentType = InstrumentType.SHAKER_AMAPIANO, fx = ChannelFx(volume = 0.56f, pan = 0.16f))
        val clap = Channel(name = "Clap", instrumentType = InstrumentType.CLAP_WIDE, fx = ChannelFx(volume = 0.62f, pan = -0.1f, reverbEnabled = true, reverbMix = 0.22f))
        val perc = Channel(name = "Conga", instrumentType = InstrumentType.CONGA_PERC, fx = ChannelFx(volume = 0.54f, pan = -0.22f, delayEnabled = true, delayMix = 0.16f))
        val logDrum = Channel(name = "Log Drum", instrumentType = InstrumentType.LOG_DRUM_DEEP, fx = ChannelFx(volume = 0.92f, eqLow = 3.0f, distortionEnabled = true, distortionDrive = 0.18f, compressorEnabled = true))
        val epiano = Channel(name = "Soulful EP", instrumentType = InstrumentType.PIANO_SOULFUL, fx = ChannelFx(volume = 0.68f, reverbEnabled = true, reverbMix = 0.34f, delayEnabled = true, delayMix = 0.14f))
        val pad = Channel(name = "Soft Pad", instrumentType = InstrumentType.PAD_ATMOSPHERIC, fx = ChannelFx(volume = 0.44f, filterEnabled = true, filterCutoff = 0.62f, reverbEnabled = true, reverbMix = 0.45f))
        val sub = Channel(name = "Deep Sub", instrumentType = InstrumentType.BASS_DEEP_SUB, fx = ChannelFx(volume = 0.7f, eqLow = 2.5f))

        val channels = listOf(kick, shaker, clap, perc, logDrum, epiano, pad, sub)
        val mood = when (preset) {
            GenrePreset.PRIVATE_SCHOOL_AMAPIANO -> "jazzy"
            GenrePreset.EMOTIONAL_AMAPIANO -> "emotional"
            else -> "soulful"
        }

        val introPat = Pattern(
            name = "Intro Keys",
            swing = 0.18f,
            stepsByChannel = mapOf(
                shaker.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.SHAKER_AMAPIANO, preset)
                    .map { it.copy(velocity = it.velocity * 0.75f) }
            ),
            notesByChannel = mapOf(
                epiano.id to LocalCompositionEngine.generateChordProgression(preset.defaultKey, preset.defaultScale, mood),
                pad.id to LocalCompositionEngine.generateChordProgression(preset.defaultKey, preset.defaultScale, mood)
                    .map { it.copy(velocity = 0.55f) }
            )
        )

        val groovePat = Pattern(
            name = "Main Groove",
            swing = 0.22f,
            stepsByChannel = mapOf(
                kick.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.KICK_AMAPIANO, preset),
                shaker.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.SHAKER_AMAPIANO, preset),
                clap.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.CLAP_WIDE, preset),
                perc.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.CONGA_PERC, preset)
            ),
            notesByChannel = mapOf(
                epiano.id to LocalCompositionEngine.generateChordProgression(preset.defaultKey, preset.defaultScale, mood),
                pad.id to LocalCompositionEngine.generateChordProgression(preset.defaultKey, preset.defaultScale, mood)
                    .map { it.copy(velocity = 0.45f) },
                sub.id to listOf(
                    MidiNote(pitch = 36 + MusicTheory.rootToPitchClass(preset.defaultKey) - 12, startStep = 0f, durationSteps = 7.5f, velocity = 0.78f),
                    MidiNote(pitch = 36 + MusicTheory.rootToPitchClass(preset.defaultKey) - 16, startStep = 8f, durationSteps = 7.5f, velocity = 0.78f)
                )
            )
        )

        val dropPat = Pattern(
            name = "Log Drop",
            swing = 0.24f,
            stepsByChannel = groovePat.stepsByChannel,
            notesByChannel = groovePat.notesByChannel + mapOf(
                logDrum.id to LocalCompositionEngine.generateAmapianoLogDrum(preset.defaultKey, preset.defaultScale, energy = 0.85f)
            )
        )

        val t1 = PlaylistTrack(name = "Keys & Pad", colorHex = epiano.colorHex)
        val t2 = PlaylistTrack(name = "Drums & Shaker", colorHex = kick.colorHex)
        val t3 = PlaylistTrack(name = "Log Drum", colorHex = logDrum.colorHex)

        val clips = listOf(
            PlaylistClip(trackId = t1.id, patternId = introPat.id, startBar = 0, lengthBars = 4, label = "Intro", sectionType = SongSection.INTRO),
            PlaylistClip(trackId = t2.id, patternId = groovePat.id, startBar = 4, lengthBars = 4, label = "Verse Groove", sectionType = SongSection.VERSE),
            PlaylistClip(trackId = t1.id, patternId = groovePat.id, startBar = 4, lengthBars = 4, label = "Verse Chords", sectionType = SongSection.VERSE),
            PlaylistClip(trackId = t2.id, patternId = dropPat.id, startBar = 8, lengthBars = 8, label = "Chorus Drop", sectionType = SongSection.CHORUS),
            PlaylistClip(trackId = t3.id, patternId = dropPat.id, startBar = 8, lengthBars = 8, label = "Log Drum Drop", sectionType = SongSection.CHORUS),
            PlaylistClip(trackId = t1.id, patternId = introPat.id, startBar = 16, lengthBars = 4, label = "Bridge", sectionType = SongSection.BRIDGE),
            PlaylistClip(trackId = t3.id, patternId = dropPat.id, startBar = 20, lengthBars = 4, label = "Outro Drop", sectionType = SongSection.OUTRO)
        )

        return DawProject(
            name = title,
            genre = preset,
            bpm = preset.defaultBpm,
            rootKey = preset.defaultKey,
            scale = preset.defaultScale,
            channels = channels,
            patterns = listOf(dropPat, groovePat, introPat),
            activePatternId = dropPat.id,
            playlistTracks = listOf(t1, t2, t3),
            playlistClips = clips,
            favoriteSounds = setOf(InstrumentType.LOG_DRUM_DEEP, InstrumentType.PIANO_SOULFUL, InstrumentType.SHAKER_AMAPIANO)
        )
    }

    private fun buildDrillProject(preset: GenrePreset, title: String): DawProject {
        val kick = Channel(name = "Kick", instrumentType = InstrumentType.KICK_808, fx = ChannelFx(volume = 0.9f, compressorEnabled = true))
        val snare = Channel(name = "Snare", instrumentType = InstrumentType.SNARE_CRISP, fx = ChannelFx(volume = 0.78f, reverbEnabled = true, reverbMix = 0.14f))
        val hat = Channel(name = "Drill Hat", instrumentType = InstrumentType.DRILL_HAT, fx = ChannelFx(volume = 0.6f, pan = 0.12f))
        val bass = Channel(name = "Sliding 808", instrumentType = InstrumentType.BASS_SLIDING_808, fx = ChannelFx(volume = 0.9f, eqLow = 3.5f, distortionEnabled = true, distortionDrive = 0.25f))
        val piano = Channel(name = "Dark Piano", instrumentType = InstrumentType.PIANO_DARK, fx = ChannelFx(volume = 0.72f, filterEnabled = true, filterCutoff = 0.78f, reverbEnabled = true, reverbMix = 0.36f))
        val strings = Channel(name = "Strings", instrumentType = InstrumentType.STRINGS_ENSEMBLE, fx = ChannelFx(volume = 0.48f, reverbEnabled = true, reverbMix = 0.48f))

        val mainPat = Pattern(
            name = "Drill Hook",
            swing = 0.04f,
            stepsByChannel = mapOf(
                kick.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.KICK_808, preset),
                snare.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.SNARE_CRISP, preset),
                hat.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.DRILL_HAT, preset)
            ),
            notesByChannel = mapOf(
                piano.id to LocalCompositionEngine.generateChordProgression(preset.defaultKey, preset.defaultScale, "drill"),
                strings.id to LocalCompositionEngine.generateEmotionalMelody(preset.defaultKey, preset.defaultScale),
                bass.id to LocalCompositionEngine.generateDrill808(preset.defaultKey, preset.defaultScale)
            )
        )
        val introPat = Pattern(
            name = "Intro Piano",
            stepsByChannel = emptyMap(),
            notesByChannel = mapOf(
                piano.id to LocalCompositionEngine.generateChordProgression(preset.defaultKey, preset.defaultScale, "drill")
            )
        )
        val t1 = PlaylistTrack(name = "Dark Keys", colorHex = piano.colorHex)
        val t2 = PlaylistTrack(name = "Drill Drums", colorHex = kick.colorHex)
        val t3 = PlaylistTrack(name = "Sliding 808", colorHex = bass.colorHex)

        return DawProject(
            name = title,
            genre = preset,
            bpm = preset.defaultBpm,
            rootKey = preset.defaultKey,
            scale = preset.defaultScale,
            channels = listOf(kick, snare, hat, bass, piano, strings),
            patterns = listOf(mainPat, introPat),
            activePatternId = mainPat.id,
            playlistTracks = listOf(t1, t2, t3),
            playlistClips = listOf(
                PlaylistClip(trackId = t1.id, patternId = introPat.id, startBar = 0, lengthBars = 4, label = "Intro", sectionType = SongSection.INTRO),
                PlaylistClip(trackId = t2.id, patternId = mainPat.id, startBar = 4, lengthBars = 8, label = "Hook", sectionType = SongSection.CHORUS),
                PlaylistClip(trackId = t3.id, patternId = mainPat.id, startBar = 4, lengthBars = 8, label = "808 Drop", sectionType = SongSection.CHORUS),
                PlaylistClip(trackId = t1.id, patternId = introPat.id, startBar = 12, lengthBars = 4, label = "Bridge", sectionType = SongSection.BRIDGE)
            ),
            favoriteSounds = setOf(InstrumentType.BASS_SLIDING_808, InstrumentType.DRILL_HAT, InstrumentType.PIANO_DARK)
        )
    }

    private fun buildRapProject(preset: GenrePreset, title: String): DawProject {
        val kick = Channel(name = "Kick", instrumentType = InstrumentType.KICK_808, fx = ChannelFx(volume = 0.88f, compressorEnabled = true))
        val clap = Channel(name = "Clap", instrumentType = InstrumentType.CLAP_WIDE, fx = ChannelFx(volume = 0.72f, reverbEnabled = true, reverbMix = 0.18f))
        val hat = Channel(name = "Closed Hat", instrumentType = InstrumentType.HIHAT_CLOSED, fx = ChannelFx(volume = 0.54f, pan = 0.15f))
        val openHat = Channel(name = "Open Hat", instrumentType = InstrumentType.HIHAT_OPEN, fx = ChannelFx(volume = 0.44f, pan = -0.15f))
        val piano = Channel(name = "Emotion Pno", instrumentType = InstrumentType.PIANO_ACOUSTIC, fx = ChannelFx(volume = 0.74f, reverbEnabled = true, reverbMix = 0.38f, delayEnabled = true, delayMix = 0.15f))
        val pad = Channel(name = "Warm Pad", instrumentType = InstrumentType.PAD_ATMOSPHERIC, fx = ChannelFx(volume = 0.42f, reverbEnabled = true, reverbMix = 0.42f))
        val bass = Channel(name = "Sub 808", instrumentType = InstrumentType.BASS_DEEP_SUB, fx = ChannelFx(volume = 0.84f, eqLow = 2.0f))

        val pat = Pattern(
            name = "Main Loop",
            swing = if (preset == GenrePreset.HIP_HOP) 0.2f else 0.06f,
            stepsByChannel = mapOf(
                kick.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.KICK_808, preset),
                clap.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.CLAP_WIDE, preset),
                hat.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.HIHAT_CLOSED, preset),
                openHat.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.HIHAT_OPEN, preset)
            ),
            notesByChannel = mapOf(
                piano.id to LocalCompositionEngine.generateChordProgression(preset.defaultKey, preset.defaultScale, "emotional"),
                pad.id to LocalCompositionEngine.generateChordProgression(preset.defaultKey, preset.defaultScale, "emotional").map { it.copy(velocity = 0.48f) },
                bass.id to listOf(
                    MidiNote(pitch = (36 + MusicTheory.rootToPitchClass(preset.defaultKey) - 12).coerceIn(30, 44), startStep = 0f, durationSteps = 7.5f, velocity = 0.9f),
                    MidiNote(pitch = (36 + MusicTheory.rootToPitchClass(preset.defaultKey) - 15).coerceIn(30, 44), startStep = 8f, durationSteps = 7.5f, velocity = 0.88f)
                )
            )
        )
        val t1 = PlaylistTrack(name = "Keys", colorHex = piano.colorHex)
        val t2 = PlaylistTrack(name = "Drums", colorHex = kick.colorHex)
        return DawProject(
            name = title,
            genre = preset,
            bpm = preset.defaultBpm,
            rootKey = preset.defaultKey,
            scale = preset.defaultScale,
            channels = listOf(kick, clap, hat, openHat, piano, pad, bass),
            patterns = listOf(pat),
            activePatternId = pat.id,
            playlistTracks = listOf(t1, t2),
            playlistClips = listOf(
                PlaylistClip(trackId = t1.id, patternId = pat.id, startBar = 0, lengthBars = 4, label = "Intro", sectionType = SongSection.INTRO),
                PlaylistClip(trackId = t2.id, patternId = pat.id, startBar = 4, lengthBars = 8, label = "Verse", sectionType = SongSection.VERSE),
                PlaylistClip(trackId = t1.id, patternId = pat.id, startBar = 4, lengthBars = 8, label = "Chords", sectionType = SongSection.VERSE)
            ),
            favoriteSounds = setOf(InstrumentType.PIANO_ACOUSTIC, InstrumentType.BASS_DEEP_SUB)
        )
    }

    private fun buildAfroSoulProject(preset: GenrePreset, title: String): DawProject {
        val kick = Channel(name = "Kick", instrumentType = InstrumentType.KICK_AMAPIANO, fx = ChannelFx(volume = 0.82f))
        val shaker = Channel(name = "Shaker", instrumentType = InstrumentType.SHAKER_AMAPIANO, fx = ChannelFx(volume = 0.58f, pan = 0.2f))
        val conga = Channel(name = "Conga", instrumentType = InstrumentType.CONGA_PERC, fx = ChannelFx(volume = 0.65f, pan = -0.2f))
        val guitar = Channel(name = "Guitar", instrumentType = InstrumentType.GUITAR_PLUCK, fx = ChannelFx(volume = 0.72f, delayEnabled = true, delayMix = 0.2f, reverbEnabled = true, reverbMix = 0.28f))
        val ep = Channel(name = "EPiano", instrumentType = InstrumentType.PIANO_SOULFUL, fx = ChannelFx(volume = 0.62f, reverbEnabled = true, reverbMix = 0.32f))
        val sub = Channel(name = "Bass", instrumentType = InstrumentType.BASS_DEEP_SUB, fx = ChannelFx(volume = 0.76f))

        val pat = Pattern(
            name = "Afro Groove",
            swing = 0.16f,
            stepsByChannel = mapOf(
                kick.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.KICK_AMAPIANO, preset),
                shaker.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.SHAKER_AMAPIANO, preset),
                conga.id to LocalCompositionEngine.generateDrumGroove(InstrumentType.CONGA_PERC, preset)
            ),
            notesByChannel = mapOf(
                ep.id to LocalCompositionEngine.generateChordProgression(preset.defaultKey, preset.defaultScale, "uplifting"),
                guitar.id to LocalCompositionEngine.generateEmotionalMelody(preset.defaultKey, preset.defaultScale),
                sub.id to listOf(
                    MidiNote(pitch = (36 + MusicTheory.rootToPitchClass(preset.defaultKey)).coerceIn(32, 48), startStep = 0f, durationSteps = 7.5f, velocity = 0.8f),
                    MidiNote(pitch = (36 + MusicTheory.rootToPitchClass(preset.defaultKey) - 3).coerceIn(32, 48), startStep = 8f, durationSteps = 7.5f, velocity = 0.8f)
                )
            )
        )
        val t1 = PlaylistTrack(name = "Guitar & EP", colorHex = guitar.colorHex)
        val t2 = PlaylistTrack(name = "Percussion", colorHex = conga.colorHex)
        return DawProject(
            name = title,
            genre = preset,
            bpm = preset.defaultBpm,
            rootKey = preset.defaultKey,
            scale = preset.defaultScale,
            channels = listOf(kick, shaker, conga, guitar, ep, sub),
            patterns = listOf(pat),
            activePatternId = pat.id,
            playlistTracks = listOf(t1, t2),
            playlistClips = listOf(
                PlaylistClip(trackId = t1.id, patternId = pat.id, startBar = 0, lengthBars = 8, label = "Afro Soul", sectionType = SongSection.CHORUS),
                PlaylistClip(trackId = t2.id, patternId = pat.id, startBar = 4, lengthBars = 8, label = "Groove", sectionType = SongSection.VERSE)
            ),
            favoriteSounds = setOf(InstrumentType.GUITAR_PLUCK, InstrumentType.CONGA_PERC)
        )
    }

    fun newEmptyProject(name: String = "New Project"): DawProject {
        val kick = Channel(name = "Kick", instrumentType = InstrumentType.KICK_AMAPIANO)
        val clap = Channel(name = "Clap", instrumentType = InstrumentType.CLAP_WIDE)
        val shaker = Channel(name = "Shaker", instrumentType = InstrumentType.SHAKER_AMAPIANO)
        val logDrum = Channel(name = "Log Drum", instrumentType = InstrumentType.LOG_DRUM_DEEP)
        val piano = Channel(name = "Soulful EP", instrumentType = InstrumentType.PIANO_SOULFUL)
        val pat = Pattern(id = UUID.randomUUID().toString(), name = "Pattern 1", lengthSteps = 16)
        val t1 = PlaylistTrack(name = "Track 1", colorHex = piano.colorHex)
        val t2 = PlaylistTrack(name = "Track 2", colorHex = kick.colorHex)
        return DawProject(
            name = name,
            genre = GenrePreset.SOULFUL_AMAPIANO,
            bpm = 112,
            rootKey = "F",
            scale = ScaleType.MINOR,
            channels = listOf(kick, clap, shaker, logDrum, piano),
            patterns = listOf(pat),
            activePatternId = pat.id,
            playlistTracks = listOf(t1, t2),
            playlistClips = listOf(
                PlaylistClip(trackId = t1.id, patternId = pat.id, startBar = 0, lengthBars = 4, label = "Pattern 1", sectionType = SongSection.VERSE)
            )
        )
    }
}
