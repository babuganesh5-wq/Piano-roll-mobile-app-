package com.example.noteflow.synth

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.asin
import kotlin.math.floor
import kotlin.math.sin

enum class Waveform {
    SINE,
    TRIANGLE,
    SQUARE,
    SAWTOOTH,
    ORGAN
}

class ActiveNote(
    val midiNote: Int,
    val frequency: Double,
    var phase: Double = 0.0,
    var isReleased: Boolean = false,
    var amplitude: Double = 0.0, // Start with 0 for smooth entry
    var releaseProgress: Double = 1.0
)

class NoteFlowSynth {
    private val SAMPLE_RATE = 44100
    private var audioTrack: AudioTrack? = null
    private var synthThread: Thread? = null
    @Volatile private var isRunning = false

    private val activeNotes = ConcurrentHashMap<Int, ActiveNote>()
    
    // Synth configurations
    @Volatile var waveform: Waveform = Waveform.TRIANGLE
    @Volatile var masterVolume: Float = 0.8f
    @Volatile var releaseTimeSeconds: Double = 0.25 // Smooth decay

    fun start() {
        if (isRunning) return
        isRunning = true

        val bufferSize = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        try {
            audioTrack = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                    AudioTrack.MODE_STREAM
                )
            }

            audioTrack?.play()
        } catch (e: Exception) {
            Log.e("NoteFlowSynth", "Failed to initialize AudioTrack", e)
            isRunning = false
            return
        }

        synthThread = Thread {
            renderLoop(bufferSize / 2)
        }.apply {
            name = "NoteFlowSynthThread"
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        isRunning = false
        try {
            synthThread?.join(500)
        } catch (e: Exception) {
            // Ignore
        }
        synthThread = null

        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (e: Exception) {
            // Ignore
        }
        audioTrack = null
        activeNotes.clear()
    }

    fun noteOn(midiNote: Int, frequency: Double) {
        val existing = activeNotes[midiNote]
        if (existing != null) {
            // Re-trigger the active note by lifting release state
            existing.isReleased = false
            existing.releaseProgress = 1.0
        } else {
            activeNotes[midiNote] = ActiveNote(
                midiNote = midiNote,
                frequency = frequency
            )
        }
    }

    fun noteOff(midiNote: Int) {
        activeNotes[midiNote]?.let {
            it.isReleased = true
        }
    }

    fun releaseAllNotes() {
        activeNotes.values.forEach {
            it.isReleased = true
        }
    }

    private fun renderLoop(bufferSamples: Int) {
        val buffer = ShortArray(bufferSamples)
        
        while (isRunning) {
            val notesList = activeNotes.values.toList()
            val sampleDuration = 1.0 / SAMPLE_RATE

            // Step sizes for ADSR envelope
            val attackStep = sampleDuration / 0.015 // Rapid 15ms target soft attack
            val releaseStep = sampleDuration / releaseTimeSeconds // Smooth decay step

            for (i in 0 until bufferSamples) {
                var mixedSignal = 0.0

                if (notesList.isNotEmpty()) {
                    for (note in notesList) {
                        // Calculate waveform
                        val waveVal = getWaveformSample(note.phase, waveform)

                        // Handle amplitude state machine (Smooth attack and decay)
                        if (note.isReleased) {
                            note.releaseProgress -= releaseStep
                            if (note.releaseProgress <= 0.0) {
                                activeNotes.remove(note.midiNote)
                                continue
                            }
                        } else {
                            if (note.amplitude < 1.0) {
                                note.amplitude = (note.amplitude + attackStep).coerceAtMost(1.0)
                            }
                        }

                        val envVal = note.amplitude * (if (note.isReleased) note.releaseProgress else 1.0)
                        mixedSignal += waveVal * envVal

                        // Advance phase
                        val phaseOffset = (2.0 * Math.PI * note.frequency) / SAMPLE_RATE
                        note.phase = (note.phase + phaseOffset) % (2.0 * Math.PI)
                    }

                    // Apply soft-clipping / compression to avoid clicking
                    mixedSignal = softClip(mixedSignal)

                    // Master Volume
                    mixedSignal *= masterVolume
                }

                // Convert to Signed 16-bit PCM scale
                buffer[i] = (mixedSignal * 30000.0).toInt().coerceIn(-32768, 32767).toShort()
            }

            audioTrack?.let { track ->
                try {
                    track.write(buffer, 0, buffer.size)
                } catch (e: Exception) {
                    Log.e("NoteFlowSynth", "Error writing audio buffer", e)
                }
            }
        }
    }

    private fun getWaveformSample(phase: Double, type: Waveform): Double {
        return when (type) {
            Waveform.SINE -> sin(phase)
            Waveform.TRIANGLE -> {
                val wave = sin(phase)
                2.0 / Math.PI * asin(wave)
            }
            Waveform.SQUARE -> {
                val wave = sin(phase)
                if (wave >= 0.0) 0.5 else -0.5
            }
            Waveform.SAWTOOTH -> {
                val normPhase = phase / (2.0 * Math.PI)
                2.0 * (normPhase - floor(normPhase + 0.5))
            }
            Waveform.ORGAN -> {
                // Rich composite organ waveform (fundamental + 3rd / 5th / 8th harmonics)
                0.5 * sin(phase) + 
                0.25 * sin(2.0 * phase) + 
                0.15 * sin(3.0 * phase) + 
                0.1 * sin(4.0 * phase)
            }
        }
    }

    /**
     * Exponential soft clipping is used to handle extreme high levels gracefully without clipping or popping.
     */
    private fun softClip(signal: Double): Double {
        return when {
            signal > 1.2 -> 1.0
            signal < -1.2 -> -1.0
            else -> {
                // Smooth polynomial curve around limits (+1.0 to -1.0)
                signal - (signal * signal * signal) * 0.15
            }
        }
    }
}
