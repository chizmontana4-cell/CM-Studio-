package com.example.data.model

import kotlin.math.pow

object MusicTheory {
    val NOTE_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun rootToPitchClass(root: String): Int {
        val idx = NOTE_NAMES.indexOf(root.uppercase())
        return if (idx >= 0) idx else 0
    }

    fun midiToNoteName(midi: Int): String {
        val octave = (midi / 12) - 1
        val name = NOTE_NAMES[(midi % 12 + 12) % 12]
        return "$name$octave"
    }

    fun midiToFreq(midi: Float): Float {
        return (440.0 * 2.0.pow((midi - 69.0) / 12.0)).toFloat()
    }

    fun isBlackKey(midi: Int): Boolean {
        val pc = (midi % 12 + 12) % 12
        return pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10
    }

    fun isInScale(midi: Int, rootKey: String, scale: ScaleType): Boolean {
        val rootPc = rootToPitchClass(rootKey)
        val interval = ((midi - rootPc) % 12 + 12) % 12
        return scale.intervals.contains(interval)
    }

    fun scalePitchesInOctave(rootKey: String, scale: ScaleType, octave: Int): List<Int> {
        val base = (octave + 1) * 12 + rootToPitchClass(rootKey)
        return scale.intervals.map { base + it }
    }

    fun detectScale(notes: List<MidiNote>): Pair<String, ScaleType> {
        if (notes.isEmpty()) return "F" to ScaleType.MINOR
        val pitchCounts = IntArray(12)
        notes.forEach { n ->
            val pc = ((n.pitch % 12) + 12) % 12
            pitchCounts[pc] += (n.durationSteps * 2f).toInt().coerceAtLeast(1)
        }
        var bestRoot = 0
        var bestScale = ScaleType.MINOR
        var bestScore = Int.MIN_VALUE
        for (root in 0 until 12) {
            for (scale in listOf(ScaleType.MINOR, ScaleType.MAJOR, ScaleType.DORIAN, ScaleType.HARMONIC_MINOR)) {
                var score = 0
                for (pc in 0 until 12) {
                    val interval = (pc - root + 12) % 12
                    if (scale.intervals.contains(interval)) {
                        score += pitchCounts[pc] * 2
                    } else {
                        score -= pitchCounts[pc] * 3
                    }
                }
                if (pitchCounts[root] > 0) score += pitchCounts[root]
                if (score > bestScore) {
                    bestScore = score
                    bestRoot = root
                    bestScale = scale
                }
            }
        }
        return NOTE_NAMES[bestRoot] to bestScale
    }

    enum class ChordVoicing(val label: String, val offsets: List<Int>) {
        TRIAD("Triad", listOf(0, 3, 7)),
        MAJ_TRIAD("Maj", listOf(0, 4, 7)),
        MIN7("Min7", listOf(0, 3, 7, 10)),
        MAJ7("Maj7", listOf(0, 4, 7, 11)),
        MIN9("Min9", listOf(0, 3, 7, 10, 14)),
        SUS2("Sus2", listOf(0, 2, 7))
    }

    fun buildChordDegrees(rootKey: String, scale: ScaleType, octave: Int, degree: Int, voices: Int = 4): List<Int> {
        val rootMidi = (octave + 1) * 12 + rootToPitchClass(rootKey)
        val intervals = scale.intervals
        val len = intervals.size
        return (0 until voices).map { i ->
            val deg = degree + i * 2
            val octShift = deg / len
            val idx = ((deg % len) + len) % len
            rootMidi + intervals[idx] + octShift * 12
        }
    }
}
