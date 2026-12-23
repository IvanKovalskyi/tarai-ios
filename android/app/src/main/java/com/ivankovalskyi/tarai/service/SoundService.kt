package com.ivankovalskyi.tarai.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Card sounds and ambient music. The files are synthesised by `tools/make_sounds.py`, so they carry
 * no third-party licence. No audio focus is requested: the app mixes with whatever is playing.
 * Main thread only.
 */
class SoundService(private val context: Context, private val scope: CoroutineScope) {
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val effects = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attributes).build()
    private val shuffle = load("shuffle")
    private val flip = load("flip")
    private val chime = load("chime")

    private var music: MediaPlayer? = null
    private var musicEnabled = false
    private var inForeground = false

    // Volumes chosen by Ivan on 19.12, the same as on iOS.

    fun playShuffle(enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            // The transition chime starts as the reading screen opens; let it bloom first.
            delay(450.milliseconds)
            play(shuffle, 0.05f)
        }
    }

    /** Plays when a card is turned face up. */
    fun playFlip(enabled: Boolean) {
        if (enabled) play(flip, 0.022f)
    }

    /** A soft shimmer when moving to a main screen. */
    fun playChime(enabled: Boolean) {
        if (enabled) play(chime, 0.07f)
    }

    fun setMusic(enabled: Boolean) {
        musicEnabled = enabled
        updateMusic()
    }

    /** Music plays only while the app is on screen. */
    fun setForeground(foreground: Boolean) {
        inForeground = foreground
        updateMusic()
    }

    private fun updateMusic() {
        if (musicEnabled && inForeground) {
            val player = music ?: createMusicPlayer().also { music = it }
            player?.start()
        } else {
            music?.takeIf { it.isPlaying }?.pause()
        }
    }

    private fun createMusicPlayer(): MediaPlayer? = runCatching {
        MediaPlayer().apply {
            setAudioAttributes(attributes)
            context.assets.openFd("sounds/ambient.m4a").use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            isLooping = true
            setVolume(0.25f, 0.25f)
            prepare()
        }
    }.getOrNull()

    private fun load(name: String): Int = context.assets.openFd("sounds/$name.m4a").use { effects.load(it, 1) }

    private fun play(sound: Int, volume: Float) {
        effects.play(sound, volume, volume, 1, 0, 1f)
    }
}
