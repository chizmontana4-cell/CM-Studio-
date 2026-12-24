package com.example.data.model

import java.util.UUID

object LocalCompositionEngine {

    fun generateChordProgression(
        rootKey: String,
        scale: ScaleType,
        mood: String = "soulful",
        barsSteps: Int = 16
    ): List<MidiNote> {
        val degrees = when (mood.lowercase()) {
            "dark", "drill" -> listOf(0, 5, 3, 4)
            "emotional", "sad" -> listOf(5, 3, 0, 4)
            "jazzy", "private" -> listOf(1, 4, 0, 5)
            "uplifting" -> listOf(0, 4, 5, 3)
            else -> listOf(0, 5, 2, 4) // soulful Amapiano i - VI - III - v
        }
        val notes = mutableListOf<MidiNote>()
        val chordLen = barsSteps / 4f
        degrees.forEachIndexed { idx, deg ->
            val pitches = MusicTheory.buildChordDegrees(rootKey, scale, octave = 4, degree = deg, voices = 4)
            val start = idx * chordLen
            pitches.forEachIndexed { voiceIdx, pitch ->
                val vel = (0.72f + voiceIdx * 0.04f - if (voiceIdx == 0) 0.05f else 0f).coerceIn(0.4f, 0.92f)
                notes.add(
                    MidiNote(
                        id = UUID.randomUUID().toString(),
                        pitch = pitch.coerceIn(42, 84),
                        startStep = start + (if (voiceIdx >= 2) 0.06f else 0f), // subtle human strum
                        durationSteps = (chordLen - 0.15f).coerceAtLeast(0.5f),
                        velocity = vel
                    )
                )
            }
        }
        return notes
    }

    fun generateAmapianoLogDrum(
        rootKey: String,
        scale: ScaleType,
        energy: Float = 0.7f,
        lengthSteps: Int = 16
    ): List<MidiNote> {
        val root = 36 + MusicTheory.rootToPitchClass(rootKey) - 12 // deep register around F2
        val base = root.coerceIn(32, 44)
        val intervals = scale.intervals
        val third = base + intervals.getOrElse(2) { 3 }
        val fifth = base + intervals.getOrElse(4) { 7 }
        val octave = base + 12

        data class Hit(val step: Float, val pitch: Int, val dur: Float, val vel: Float)
        val template = if (energy > 0.65f) {
            listOf(
                Hit(0f, base, 1.5f, 0.95f),
                Hit(3f, fifth, 1.0f, 0.88f),
                Hit(5.5f, base, 1.0f, 0.82f),
                Hit(6f, third, 1.0f, 0.9f),
                Hit(8f, base, 1.5f, 0.95f),
                Hit(10f, octave, 0.75f, 0.76f),
                Hit(11f, fifth, 1.0f, 0.88f),
                Hit(13.5f, third, 0.75f, 0.84f),
                Hit(14f, base, 1.25f, 0.92f),
                Hit(15f, fifth, 0.75f, 0.72f)
            )
        } else {
            listOf(
                Hit(0f, base, 2.0f, 0.9f),
                Hit(3f, fifth, 1.0f, 0.78f),
                Hit(6f, third, 1.2f, 0.82f),
                Hit(8f, base, 1.8f, 0.9f),
                Hit(11f, fifth, 1.0f, 0.8f),
                Hit(14f, base, 1.5f, 0.86f)
            )
        }
        val repeats = (lengthSteps / 16).coerceAtLeast(1)
        val out = mutableListOf<MidiNote>()
        for (r in 0 until repeats) {
            val offset = r * 16f
            template.forEach { h ->
                out.add(
                    MidiNote(
                        id = UUID.randomUUID().toString(),
                        pitch = (if (r % 2 == 1 && h.step == 14f) fifth else h.pitch).coerceIn(28, 60),
                        startStep = offset + h.step,
                        durationSteps = h.dur,
                        velocity = h.vel
                    )
                )
            }
        }
        return out
    }

    fun generateEmotionalMelody(
        rootKey: String,
        scale: ScaleType,
        lengthSteps: Int = 16
    ): List<MidiNote> {
        val pitches = MusicTheory.scalePitchesInOctave(rootKey, scale, octave = 5)
        val motif = listOf(
            Triple(0f, 2, 1.5f),
            Triple(2f, 4, 1.0f),
            Triple(3f, 3, 2.0f),
            Triple(6f, 2, 1.5f),
            Triple(8f, 0, 2.0f),
            Triple(10.5f, 2, 1.0f),
            Triple(12f, 4, 1.5f),
            Triple(14f, 5, 1.75f)
        )
        return motif.filter { it.first < lengthSteps }.mapIndexed { idx, (st, deg, dur) ->
            val pitch = pitches[deg.coerceIn(0, pitches.lastIndex)]
            MidiNote(
                id = UUID.randomUUID().toString(),
                pitch = pitch,
                startStep = st,
                durationSteps = dur,
                velocity = (0.72f + if (idx % 3 == 0) 0.14f else 0.04f).coerceIn(0.45f, 0.94f)
            )
        }
    }

    fun generateDrill808(rootKey: String, scale: ScaleType, lengthSteps: Int = 16): List<MidiNote> {
        val base = (36 + MusicTheory.rootToPitchClass(rootKey) - 12).coerceIn(30, 42)
        val sixth = base + scale.intervals.getOrElse(5) { 8 }
        val fifth = base + scale.intervals.getOrElse(4) { 7 }
        return listOf(
            MidiNote(pitch = base, startStep = 0f, durationSteps = 3.0f, velocity = 0.96f),
            MidiNote(pitch = base, startStep = 6f, durationSteps = 2.0f, velocity = 0.88f),
            MidiNote(pitch = sixth, startStep = 8f, durationSteps = 3.0f, velocity = 0.94f),
            MidiNote(pitch = fifth, startStep = 12f, durationSteps = 1.5f, velocity = 0.86f),
            MidiNote(pitch = base + 12, startStep = 14f, durationSteps = 0.75f, velocity = 0.82f), // drill slide jump
            MidiNote(pitch = base, startStep = 15f, durationSteps = 1.0f, velocity = 0.9f)
        ).filter { it.startStep < lengthSteps }
    }

    fun generateDrumGroove(type: InstrumentType, genre: GenrePreset): List<StepEvent> {
        return when (type) {
            InstrumentType.KICK_AMAPIANO -> listOf(0, 4, 8, 12).map { StepEvent(it, 0.92f) }
            InstrumentType.KICK_808 -> when (genre) {
                GenrePreset.MELODIC_DRILL -> listOf(StepEvent(0, 0.95f), StepEvent(6, 0.88f), StepEvent(10, 0.9f))
                else -> listOf(StepEvent(0, 0.95f), StepEvent(7, 0.78f), StepEvent(10, 0.92f))
            }
            InstrumentType.SNARE_CRISP -> when (genre) {
                GenrePreset.MELODIC_DRILL -> listOf(StepEvent(6, 0.9f), StepEvent(14, 0.92f))
                else -> listOf(StepEvent(4, 0.88f), StepEvent(12, 0.92f))
            }
            InstrumentType.CLAP_WIDE -> listOf(StepEvent(4, 0.82f), StepEvent(12, 0.88f))
            InstrumentType.SHAKER_AMAPIANO -> listOf(
                StepEvent(0, 0.62f), StepEvent(2, 0.86f), StepEvent(3, 0.48f),
                StepEvent(4, 0.65f), StepEvent(6, 0.9f), StepEvent(7, 0.52f),
                StepEvent(8, 0.62f), StepEvent(10, 0.88f), StepEvent(11, 0.46f),
                StepEvent(12, 0.68f), StepEvent(14, 0.92f), StepEvent(15, 0.55f)
            )
            InstrumentType.HIHAT_CLOSED -> listOf(0, 2, 4, 6, 8, 10, 12, 14).mapIndexed { i, st ->
                StepEvent(st, if (i % 2 == 0) 0.72f else 0.52f)
            }
            InstrumentType.DRILL_HAT -> listOf(
                StepEvent(0, 0.85f), StepEvent(3, 0.72f), StepEvent(6, 0.88f),
                StepEvent(8, 0.65f), StepEvent(10, 0.8f), StepEvent(11, 0.55f),
                StepEvent(13, 0.78f), StepEvent(14, 0.9f), StepEvent(15, 0.6f)
            )
            InstrumentType.HIHAT_OPEN -> listOf(StepEvent(2, 0.65f), StepEvent(10, 0.72f))
            InstrumentType.CONGA_PERC -> listOf(
                StepEvent(3, 0.68f, 0), StepEvent(7, 0.75f, 2),
                StepEvent(11, 0.65f, 0), StepEvent(14, 0.7f, 4)
            )
            else -> emptyList()
        }
    }

    fun variateSteps(existing: List<StepEvent>, lengthSteps: Int = 16): List<StepEvent> {
        val map = existing.associateBy { it.stepIndex }.toMutableMap()
        val offbeats = listOf(1, 3, 5, 7, 9, 11, 13, 15).filter { it < lengthSteps }
        val toAdd = offbeats.firstOrNull { !map.containsKey(it) }
        if (toAdd != null) {
            map[toAdd] = StepEvent(toAdd, 0.6f)
        }
        return map.values.sortedBy { it.stepIndex }.mapIndexed { i, s ->
            val accent = if (i % 2 == 0) 0.08f else -0.06f
            s.copy(velocity = (s.velocity + accent).coerceIn(0.35f, 1f))
        }
    }
}
