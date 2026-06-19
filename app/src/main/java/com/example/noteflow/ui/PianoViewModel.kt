package com.example.noteflow.ui

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.noteflow.synth.NoteFlowSynth
import com.example.noteflow.synth.Waveform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.pow

data class PianoKey(
    val midiNote: Int,
    val name: String,
    val isBlack: Boolean,
    val octave: Int,
    val semitone: Int, // 0 to 11
    val whiteIndex: Int // sequential white key index, 0-indexed
)

// Particle for the NoteFlow animation effect
data class NoteParticle(
    val id: Long,
    val midiNote: Int,
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val colorHex: Long,
    var alpha: Float,
    val size: Float,
    val maxAgeFrames: Int,
    var ageFrames: Int = 0
)

class PianoViewModel : ViewModel() {
    val synth = NoteFlowSynth()

    // Key list configs
    val keys = mutableListOf<PianoKey>()

    // Interactive UI controls
    private val _keyWidth = mutableStateOf(75f) // White key width in dp
    val keyWidth: State<Float> = _keyWidth

    private val _keyHeight = mutableStateOf(260f) // White key height in dp
    val keyHeight: State<Float> = _keyHeight

    private val _waveform = mutableStateOf(Waveform.ORGAN)
    val waveform: State<Waveform> = _waveform

    private val _releaseTime = mutableStateOf(0.35f)
    val releaseTime: State<Float> = _releaseTime

    private val _showNoteLabels = mutableStateOf(true)
    val showNoteLabels: State<Boolean> = _showNoteLabels

    private val _scrollLockEnabled = mutableStateOf(true) // Locked = drag-to-play, Unlocked = swipe-to-scroll
    val scrollLockEnabled: State<Boolean> = _scrollLockEnabled

    // Current scroll offset of the keyboard, as a percentage (0.0 to 1.0)
    private val _scrollPercent = mutableStateOf(0.35f) // Default scrolled near center (C4 octave)
    val scrollPercent: State<Float> = _scrollPercent

    // Sound master volume
    private val _masterVolume = mutableStateOf(0.8f)
    val masterVolume: State<Float> = _masterVolume

    // Interactive Chord Match Trainer Configuration
    data class TrainerChord(
        val id: String,
        val name: String,
        val noteNames: String,
        val description: String,
        val targetMidiNotes: List<Int>
    )

    val chordTemplates = listOf(
        TrainerChord("C_MAJ", "C Major", "C4 • E4 • G4", "Bright & Uplifting", listOf(60, 64, 67)),
        TrainerChord("A_MIN", "A Minor", "A3 • C4 • E4", "Melancholy & Deep", listOf(57, 60, 64)),
        TrainerChord("F_MAJ", "F Major", "F3 • A3 • C4", "Warm & Grounded", listOf(53, 57, 60)),
        TrainerChord("G_MAJ", "G Major", "G3 • B3 • D4", "Hopeful & Joyous", listOf(55, 59, 62)),
        TrainerChord("D_MIN", "D Minor", "D4 • F4 • A4", "Expressive & Sad", listOf(62, 65, 69)),
        TrainerChord("E_MIN", "E Minor", "E3 • G3 • B3", "Mysterious & Cosmic", listOf(52, 55, 59)),
        TrainerChord("C_DOM7", "C Dominant 7th", "C4 • E4 • G4 • Bb4", "Bluesy & Rich", listOf(60, 64, 67, 70))
    )

    private val _selectedTrainerChord = mutableStateOf<TrainerChord?>(null)
    val selectedTrainerChord: State<TrainerChord?> = _selectedTrainerChord

    private val _isChordMatched = mutableStateOf(false)
    val isChordMatched: State<Boolean> = _isChordMatched

    // Set selected trainer target chord, scrolling key viewport automatically to fit target notes if needed
    fun selectTrainerChord(chord: TrainerChord?) {
        _selectedTrainerChord.value = chord
        _isChordMatched.value = false
        
        if (chord != null && chord.targetMidiNotes.isNotEmpty()) {
            // Find optimal scroll percentage to fit target notes in focus
            val avgMidi = chord.targetMidiNotes.average().toFloat()
            // Map 24 (C1) to 108 (C8) to scroll range 0f..1f
            val pct = ((avgMidi - 36f) / 60f).coerceIn(0f, 1f)
            setScrollPercent(pct)
        }
    }

    // Currently playing/touched notes (midiNote -> isTouched)
    private val _activeNotes = mutableStateMapOf<Int, Boolean>()
    val activeNotesMap: Map<Int, Boolean> = _activeNotes

    // Visual particles list for animation
    val particles = mutableStateListOf<NoteParticle>()
    private var particleIdCounter = 0L

    init {
        buildKeyboard()
        synth.start()
        applySynthSettings()
    }

    private fun buildKeyboard() {
        var wIndex = 0
        // We cover 7 full octaves: MIDI 24 (C1) to MIDI 107 (B7), plus MIDI 108 (C8)
        // Octaves 1 to 7
        for (octave in 1..7) {
            val baseMidi = (octave + 1) * 12 // C1 is 24, C2 is 36, etc.
            
            // Map the 12 semitones
            for (semitone in 0..11) {
                val midi = baseMidi + semitone
                val isBlack = when (semitone) {
                    1, 3, 6, 8, 10 -> true
                    else -> false
                }
                val name = when (semitone) {
                    0 -> "C"
                    1 -> "C#"
                    2 -> "D"
                    3 -> "D#"
                    4 -> "E"
                    5 -> "F"
                    6 -> "F#"
                    7 -> "G"
                    8 -> "G#"
                    9 -> "A"
                    10 -> "A#"
                    11 -> "B"
                    else -> ""
                }

                val currentWhiteIndex = if (isBlack) -1 else wIndex
                if (!isBlack) {
                    wIndex++
                }

                keys.add(
                    PianoKey(
                        midiNote = midi,
                        name = "$name$octave",
                        isBlack = isBlack,
                        octave = octave,
                        semitone = semitone,
                        whiteIndex = currentWhiteIndex
                    )
                )
            }
        }
        
        // Append C8 as final key
        keys.add(
            PianoKey(
                midiNote = 108,
                name = "C8",
                isBlack = false,
                octave = 8,
                semitone = 0,
                whiteIndex = wIndex
            )
        )
    }

    private fun applySynthSettings() {
        synth.waveform = _waveform.value
        synth.releaseTimeSeconds = _releaseTime.value.toDouble()
        synth.masterVolume = _masterVolume.value
    }

    fun setKeyWidth(width: Float) {
        _keyWidth.value = width.coerceIn(36f, 130f)
    }

    fun setKeyHeight(height: Float) {
        _keyHeight.value = height.coerceIn(160f, 320f)
    }

    fun setWaveform(wave: Waveform) {
        _waveform.value = wave
        synth.waveform = wave
    }

    fun setReleaseTime(time: Float) {
        _releaseTime.value = time.coerceIn(0.1f, 1.2f)
        synth.releaseTimeSeconds = time.toDouble()
    }

    fun setShowNoteLabels(show: Boolean) {
        _showNoteLabels.value = show
    }

    fun setScrollLock(locked: Boolean) {
        _scrollLockEnabled.value = locked
    }

    fun setScrollPercent(percent: Float) {
        _scrollPercent.value = percent.coerceIn(0f, 1f)
    }

    fun setMasterVolume(vol: Float) {
        _masterVolume.value = vol.coerceIn(0f, 1f)
        synth.masterVolume = vol
    }

    // Triggered from Touch Pointer UI
    fun updatePressedNotes(newPressedMidiNotes: Set<Int>) {
        // Find notes that need to be turned ON
        for (midi in newPressedMidiNotes) {
            if (_activeNotes[midi] != true) {
                _activeNotes[midi] = true
                val freq = calculateMidiFrequency(midi)
                synth.noteOn(midi, freq)
            }
        }

        // Find notes that need to be turned OFF
        val activeKeys = _activeNotes.keys.toList()
        for (midi in activeKeys) {
            if (_activeNotes[midi] == true && !newPressedMidiNotes.contains(midi)) {
                _activeNotes.remove(midi)
                synth.noteOff(midi)
            }
        }

        // Run real-time check for interactive chord targets
        checkChordMatch()
    }

    private fun checkChordMatch() {
        val target = _selectedTrainerChord.value ?: return
        if (target.targetMidiNotes.isEmpty()) return

        // Match if active notes contains all target notes
        val matched = _activeNotes.keys.containsAll(target.targetMidiNotes)
        if (matched && !_isChordMatched.value) {
            _isChordMatched.value = true
            // Spawn 35 gorgeous celebratory firework particles
            for (i in 0..35) {
                val randX = (40..900).random().toFloat()
                val colorIdx = listOf(0xFF00E5FF, 0xFFFF4081, 0xFFFFD700, 0xFF00FA9A, 0xFFDA70D6).random()
                particles.add(
                    NoteParticle(
                        id = particleIdCounter++,
                        midiNote = 0,
                        x = randX,
                        y = 200f + (0..400).random().toFloat(),
                        vx = (-5..5).random().toFloat() * 0.8f,
                        vy = -(4f + Math.random() * 10f).toFloat(),
                        colorHex = colorIdx,
                        alpha = 1.0f,
                        size = 12f + (Math.random() * 18f).toFloat(),
                        maxAgeFrames = 90 + (Math.random() * 70).toInt()
                    )
                )
            }
        } else if (!matched) {
            _isChordMatched.value = false
        }
    }

    fun getDetectedChordName(): String {
        val pressed = _activeNotes.keys.toList().sorted()
        if (pressed.isEmpty()) return "None"
        if (pressed.size == 1) {
            return "${getNoteName(pressed[0])} (Single Note)"
        }

        // Extract distinct pitches (0..11)
        val pitchClasses = pressed.map { it % 12 }.distinct().sorted()

        // Helper list of note letters
        val noteLetters = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

        // Search each active pitch class to see if it acts as a root for a standard chord
        for (root in pitchClasses) {
            // Find other active pitches relativized to this root
            val relativeIntervals = pitchClasses.map { (it - root + 12) % 12 }.toSet()

            val rootName = noteLetters[root]
            when {
                // Dominant 7th (0, 4, 7, 10)
                relativeIntervals.containsAll(listOf(0, 4, 7, 10)) -> return "$rootName Dominant 7"
                // Major 7th (0, 4, 7, 11)
                relativeIntervals.containsAll(listOf(0, 4, 7, 11)) -> return "$rootName Major 7"
                // Minor 7th (0, 3, 7, 10)
                relativeIntervals.containsAll(listOf(0, 3, 7, 10)) -> return "$rootName Minor 7"
                // Major (0, 4, 7)
                relativeIntervals.containsAll(listOf(0, 4, 7)) -> return "$rootName Major"
                // Minor (0, 3, 7)
                relativeIntervals.containsAll(listOf(0, 3, 7)) -> return "$rootName Minor"
                // Diminished (0, 3, 6)
                relativeIntervals.containsAll(listOf(0, 3, 6)) -> return "$rootName Diminished"
                // Augmented (0, 4, 8)
                relativeIntervals.containsAll(listOf(0, 4, 8)) -> return "$rootName Augmented"
                // Suspended 4th (0, 5, 7)
                relativeIntervals.containsAll(listOf(0, 5, 7)) -> return "$rootName sus4"
                // Suspended 2nd (0, 2, 7)
                relativeIntervals.containsAll(listOf(0, 2, 7)) -> return "$rootName sus2"
            }
        }

        // Check intervals for exactly 2 notes
        if (pitchClasses.size == 2) {
            val first = pitchClasses[0]
            val second = pitchClasses[1]
            val interval = (second - first + 12) % 12
            val rootName = noteLetters[first]
            return when (interval) {
                7 -> "$rootName 5th (Power Chord)"
                4 -> "$rootName Major 3rd"
                3 -> "$rootName Minor 3rd"
                else -> "${noteLetters[first]} + ${noteLetters[second]}"
            }
        }

        return pressed.joinToString(" • ") { getNoteName(it) }
    }

    private fun getNoteName(midi: Int): String {
        val noteLetters = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        val octave = (midi / 12) - 1
        return "${noteLetters[midi % 12]}$octave"
    }

    // Individual triggers (e.g. settings demo tap or specific action)
    fun playStandaloneNote(midi: Int) {
        viewModelScope.launch {
            _activeNotes[midi] = true
            synth.noteOn(midi, calculateMidiFrequency(midi))
            kotlinx.coroutines.delay(200)
            _activeNotes.remove(midi)
            synth.noteOff(midi)
        }
    }

    fun releaseAll() {
        _activeNotes.keys.forEach { midi ->
            synth.noteOff(midi)
        }
        _activeNotes.clear()
    }

    private fun calculateMidiFrequency(midi: Int): Double {
        return 440.0 * 2.0.pow((midi - 69.0) / 12.0)
    }

    // Particle flow system ticking - run 60 FPS update
    fun updateParticles(canvasWidth: Float, canvasHeight: Float, visibleXOffset: Float) {
        // 1. Spawn particles for currently active keys
        _activeNotes.keys.forEach { midi ->
            // Let's locate the visual center of this key
            val key = keys.find { it.midiNote == midi }
            if (key != null) {
                val keyCenterWorldX = getKeyCenterWorldX(key, _keyWidth.value)
                
                // Spawn 1 or 2 new particles each frame for active keys
                if (Math.random() < 0.6) {
                    val colorHex = getPitchColor(midi)
                    val particleSize = (10f + Math.random() * 20f).toFloat()
                    val particleAge = 60 + (Math.random() * 60).toInt()
                    
                    particles.add(
                        NoteParticle(
                            id = particleIdCounter++,
                            midiNote = midi,
                            x = keyCenterWorldX + (-15..15).random().toFloat(),
                            y = canvasHeight - 30f, // starts right above the keys
                            vx = (Math.random() * 2.5 - 1.25).toFloat(),
                            vy = -(3f + Math.random() * 4.5).toFloat(), // rising up
                            colorHex = colorHex,
                            alpha = 0.9f,
                            size = particleSize,
                            maxAgeFrames = particleAge
                        )
                    )
                }
            }
        }

        // 2. Update existing particles and recycle dead ones
        val iterator = particles.listIterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.x += p.vx
            p.y += p.vy
            p.ageFrames++
            p.alpha = 1.0f - (p.ageFrames.toFloat() / p.maxAgeFrames)

            if (p.ageFrames >= p.maxAgeFrames || p.y < 0f) {
                iterator.remove()
            }
        }
    }

    fun getKeyCenterWorldX(key: PianoKey, keyWidthDp: Float): Float {
        // Standard density scaling will be applied during layout, here we represent in logic units (dp size scale equivalent)
        return if (key.isBlack) {
            val octaveBase = (key.octave - 1) * 7
            val centerStepOffset = when (key.semitone) {
                1 -> octaveBase + 1 // C# is centered at whiteIndex + 1
                3 -> octaveBase + 2 // D# is centered at whiteIndex + 2
                6 -> octaveBase + 4 // F# is centered at whiteIndex + 4
                8 -> octaveBase + 5 // G# is centered at whiteIndex + 5
                10 -> octaveBase + 6 // A# is centered at whiteIndex + 6
                else -> octaveBase + 1
            }
            centerStepOffset * keyWidthDp
        } else {
            (key.whiteIndex + 0.5f) * keyWidthDp
        }
    }

    // Helper map of MIDI notes to rich glowing colors (Color Wave spectrum)
    private fun getPitchColor(midiNote: Int): Long {
        val tone = midiNote % 12
        return when (tone) {
            0 -> 0xFFFF4500 // Red-Orange C
            1 -> 0xFFFF8C00 // Coral C#
            2 -> 0xFFFFD700 // Yellow D
            3 -> 0xFFADFF2F // Green-Yellow D#
            4 -> 0xFF32CD32 // Lime Green E
            5 -> 0xFF00FA9A // Medium Spring Green F
            6 -> 0xFF00FFFF // Cyan F#
            7 -> 0xFF1E90FF // Dodger Blue G
            8 -> 0xFF8A2BE2 // Blue Violet G#
            9 -> 0xFFDA70D6 // Orchid A
            10 -> 0xFFFF1493 // Deep Pink A#
            11 -> 0xFFFF00FF // Magenta B
            else -> 0xFFFFFFFF
        }
    }

    override fun onCleared() {
        super.onCleared()
        synth.stop()
    }
}
