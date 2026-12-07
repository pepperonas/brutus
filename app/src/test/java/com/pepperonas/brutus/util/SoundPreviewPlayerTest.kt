package com.pepperonas.brutus.util

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Auditioning a sound must end by itself. Before v2.6.1 a tapped chip looped on the alarm stream
 * until someone found the small "Stop" text — leaving the tab or the app did not stop it, and the
 * volume keys controlled a different stream.
 */
@RunWith(RobolectricTestRunner::class)
class SoundPreviewPlayerTest {

    private lateinit var context: Context
    private lateinit var player: SoundPreviewPlayer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        player = SoundPreviewPlayer(context, FakeOutput())
    }

    @After
    fun tearDown() = player.stop()

    private fun advance(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Test
    fun `an audition stops on its own after the preview length`() {
        player.audition(AlarmSound.KLAXON)
        assertTrue(player.isPlaying)
        advance(SoundPreviewPlayer.PREVIEW_MS - 100)
        assertTrue(player.isPlaying, "must not cut the preview short")
        advance(200)
        assertFalse(player.isPlaying)
    }

    @Test
    fun `a ringing play keeps going past the preview length`() {
        // The finished timer, Sunrise and the test alarm ring until the user stops them.
        player.play(AlarmSound.KLAXON)
        advance(SoundPreviewPlayer.PREVIEW_MS * 3)
        assertTrue(player.isPlaying)
    }

    @Test
    fun `a new audition restarts the countdown instead of inheriting the old one`() {
        player.audition(AlarmSound.KLAXON)
        advance(SoundPreviewPlayer.PREVIEW_MS - 1_000)
        player.audition(AlarmSound.KLAXON)
        advance(2_000)
        assertTrue(player.isPlaying, "the first audition's stop must not end the second one")
    }

    @Test
    fun `stop ends an audition at once`() {
        player.audition(AlarmSound.KLAXON)
        player.stop()
        assertFalse(player.isPlaying)
    }

    @Test
    fun `silent never plays`() {
        player.audition(AlarmSound.SILENT)
        assertFalse(player.isPlaying)
    }

    /** Plays everything except SILENT, like the real output does. */
    private class FakeOutput : SoundPreviewPlayer.Output {
        override fun start(sound: AlarmSound) = sound != AlarmSound.SILENT
        override fun stop() = Unit
    }
}
