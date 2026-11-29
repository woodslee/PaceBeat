package com.wl.pacebeat.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.wl.pacebeat.data.CountdownConfig
import com.wl.pacebeat.data.SoundProfile

/** One preview at a time, with a finite lifetime and explicit resource cleanup. */
class AudioPreview(
    context: Context,
    private val onPlaying: (String?) -> Unit,
    private val onActivity: (Boolean, Int) -> Unit,
    onError: (String) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private val metronome = MetronomeEngine(context.applicationContext)
    private val countdown = CountdownAudio(context.applicationContext, onError)
    private var endAt = 0L
    private var active = false
    private val tick = object : Runnable {
        override fun run() {
            if (!active) return
            val remaining = endAt - SystemClock.elapsedRealtime()
            if (remaining <= 0) { stop(); return }
            countdown.tick(remaining)
            handler.postDelayed(this, 50)
        }
    }

    private fun begin(id: String, duration: Int) {
        stop()
        active = true
        endAt = SystemClock.elapsedRealtime() + duration
        onPlaying(id)
        onActivity(true, duration)
        handler.post(tick)
    }

    fun sound(profile: SoundProfile, bpm: Int, beats: Int, volume: Float, boost: Int) {
        begin(profile.id, PREVIEW_DURATION_MS)
        metronome.start(bpm, profile, boost, volume, beats)
    }

    fun countdown(config: CountdownConfig, volume: Float) {
        begin("countdown", PREVIEW_DURATION_MS)
        countdown.start(config.copy(enabled = true, seconds = PREVIEW_DURATION_MS / 1000),
            PREVIEW_DURATION_MS.toLong(), volume, loopFile = true)
    }

    fun stop() {
        handler.removeCallbacks(tick)
        metronome.stop()
        countdown.stop()
        val wasActive = active
        active = false
        onPlaying(null)
        if (wasActive) onActivity(false, 0)
    }

    fun close() {
        stop()
        countdown.close()
    }

    companion object {
        const val PREVIEW_DURATION_MS = 10_000
    }
}
