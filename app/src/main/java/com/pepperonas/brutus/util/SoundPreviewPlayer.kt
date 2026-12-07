package com.pepperonas.brutus.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper

/**
 * Plays a Brutus sound on the alarm stream. [play] loops until [stop] (the finished timer, Sunrise,
 * the test alarm); [audition] is for pickers and ends by itself after [PREVIEW_MS].
 */
class SoundPreviewPlayer internal constructor(
    private val context: Context,
    private val output: Output,
) {
    constructor(context: Context) : this(context, AudioOutput(context))

    /** Where the sound goes; swapped in tests (Robolectric cannot initialise a static AudioTrack). */
    internal interface Output {
        /** Starts a looping sound; false if there was nothing to play. */
        fun start(sound: AlarmSound): Boolean
        fun stop()
    }

    private val handler = Handler(Looper.getMainLooper())
    private val autoStop = Runnable { stop() }

    var isPlaying: Boolean = false
        private set

    /** Short preview for a sound picker: stops after [PREVIEW_MS], also if nobody taps "Stop". */
    fun audition(sound: AlarmSound) {
        play(sound)
        if (isPlaying) handler.postDelayed(autoStop, PREVIEW_MS)
    }

    fun play(sound: AlarmSound) {
        stop()
        isPlaying = output.start(sound)
    }

    fun stop() {
        handler.removeCallbacks(autoStop)
        output.stop()
        isPlaying = false
    }

    companion object {
        /** Long enough to hear a sound's character (most loops are ≤ 6 s), short enough to forget. */
        const val PREVIEW_MS = 8_000L
    }
}

/** The real output: synthesized PCM through a looping static AudioTrack, the system tone via MediaPlayer. */
private class AudioOutput(private val context: Context) : SoundPreviewPlayer.Output {

    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null

    override fun start(sound: AlarmSound): Boolean {
        if (sound == AlarmSound.SILENT) return false
        if (sound == AlarmSound.SYSTEM) return playSystem()
        val pcm = AlarmSoundGenerator.generatePcm(sound)
        if (pcm.isEmpty()) return false

        val bufferBytes = pcm.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(AlarmSoundGenerator.SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track.setLoopPoints(0, pcm.size, -1)
        track.play()
        audioTrack = track
        return true
    }

    private fun playSystem(): Boolean {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: return false
        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            setDataSource(context, uri)
            isLooping = true
            prepare()
            start()
        }
        return true
    }

    override fun stop() {
        audioTrack?.let {
            try { it.stop() } catch (_: IllegalStateException) { }
            it.release()
        }
        audioTrack = null
        mediaPlayer?.let {
            try { if (it.isPlaying) it.stop() } catch (_: IllegalStateException) { }
            it.release()
        }
        mediaPlayer = null
    }
}
