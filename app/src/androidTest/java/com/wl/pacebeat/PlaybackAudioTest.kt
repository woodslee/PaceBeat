package com.wl.pacebeat

import android.app.Activity
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wl.pacebeat.data.*
import com.wl.pacebeat.service.MetronomeService as Service
import com.wl.pacebeat.service.PlaybackBus
import com.wl.pacebeat.service.PlaybackState
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaybackAudioTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private lateinit var activity: Activity

    @Before fun foreground() {
        activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        PlaybackBus.clear()
    }

    @After fun stop() {
        context.startService(Intent(context, Service::class.java).setAction(Service.ACTION_STOP))
        waitFor { !it.active }
        instrumentation.runOnMainSync { activity.finish() }
    }

    private fun start(segments: List<Segment>) {
        val plan = WorkoutPlan("音效集成测试", PlanType.BLANK, segments)
        ContextCompat.startForegroundService(context, Intent(context, Service::class.java).apply {
            action = Service.ACTION_START
            putExtra(Service.EXTRA_PLAN, PlanCodec.encode(plan))
            putExtra(Service.EXTRA_SOUND, SoundProfile.CC0_MPC.id)
            putExtra(Service.EXTRA_BEATS, 2)
            putExtra(Service.EXTRA_VOICE, false)
            putExtra(Service.EXTRA_VOLUME, 0f)
        })
        waitFor { it.active && it.planName == plan.name }
    }

    private fun action(value: String) {
        context.startService(Intent(context, Service::class.java).setAction(value))
    }

    private fun waitFor(timeout: Long = 8000, predicate: (PlaybackState) -> Boolean): PlaybackState {
        val end = SystemClock.elapsedRealtime() + timeout
        while (SystemClock.elapsedRealtime() < end) {
            PlaybackBus.state.value.let { if (predicate(it)) return it }
            SystemClock.sleep(30)
        }
        throw AssertionError("Timed out: ${PlaybackBus.state.value}")
    }

    @Test fun stagesSwitchAutomaticallyWithIndependentSoundAndBeats() {
        val first = Segment(name = "第一段", durationSec = 5, spm = 150,
            soundId = SoundProfile.PERC_BONGO.id, beatsPerBar = 3, countdown = CountdownConfig(enabled = false))
        val second = Segment(name = "第二段", durationSec = 10, spm = 175,
            soundId = SoundProfile.CC0_STUDIO.id, beatsPerBar = 4, countdown = CountdownConfig(enabled = false))
        start(listOf(first, second))
        assertEquals(first.soundId, waitFor { it.index == 0 }.soundId)
        assertEquals(3, PlaybackBus.state.value.beatsPerBar)
        val state = waitFor { it.index == 1 }
        assertEquals(second.soundId, state.soundId)
        assertEquals(4, state.beatsPerBar)
        assertEquals(175, state.bpm)
        assertNull(state.countdownSecond)
    }

    @Test fun countdownIsIndependentOfAnnouncementsAndPausesWithWorkout() {
        start(listOf(Segment(name = "倒数", durationSec = 5, spm = 160,
            countdown = CountdownConfig(seconds = 3, sound = CountdownSound.MUSIC))))
        val ticking = waitFor { it.countdownSecond != null }
        assertFalse(ticking.voice)
        action(Service.ACTION_PAUSE)
        val paused = waitFor { it.paused }
        SystemClock.sleep(700)
        assertEquals(paused.remainingMs, PlaybackBus.state.value.remainingMs)
        assertEquals(paused.countdownSecond, PlaybackBus.state.value.countdownSecond)
        action(Service.ACTION_RESUME)
        waitFor { !it.paused }
        val complete = waitFor { it.completed }
        assertNull(complete.countdownSecond)
        assertTrue(complete.actualElapsedMs in 4900..5600)
    }

    @Test fun skippingAndResettingClearCountdownAndPreviewDoesNotPauseClock() {
        start(listOf(
            Segment(name = "倒数段", durationSec = 5, spm = 160,
                countdown = CountdownConfig(sound = CountdownSound.TONE)),
            Segment(name = "恢复", durationSec = 30, spm = 150, countdown = CountdownConfig(enabled = false))
        ))
        waitFor { it.countdownSecond != null }
        action(Service.ACTION_RESET)
        waitFor { it.remainingMs > 4400 && it.countdownSecond == null }
        waitFor { it.countdownSecond != null }
        action(Service.ACTION_NEXT)
        waitFor { it.index == 1 && it.countdownSecond == null }
        context.startService(Intent(context, Service::class.java).apply {
            action = Service.ACTION_PREVIEW
            putExtra(Service.EXTRA_PREVIEW_ACTIVE, true)
            putExtra(Service.EXTRA_PREVIEW_DURATION, 200)
        })
        val preview = waitFor { it.previewing }
        val restored = waitFor { !it.previewing }
        assertFalse(restored.paused)
        assertTrue(restored.remainingMs < preview.remainingMs)
    }

    @Test fun soundSelectionChangesOnlyThisStageAndGlobalDefaultsRespectOverrides() {
        val inherited = Segment(name = "跟随全局", durationSec = 60, spm = 160, countdown = CountdownConfig(enabled = false))
        val custom = inherited.copy(id = "custom", soundId = SoundProfile.PERC_BONGO.id, beatsPerBar = 4)
        start(listOf(inherited, custom, inherited.copy(id = "third")))
        context.startService(Intent(context, Service::class.java).apply {
            action = Service.ACTION_APPLY_SOUND
            putExtra(Service.EXTRA_SOUND, SoundProfile.CC0_STUDIO.id)
            putExtra(Service.EXTRA_BEATS, 3)
            putExtra(Service.EXTRA_SESSION_ONLY, false)
        })
        waitFor { it.soundId == SoundProfile.CC0_STUDIO.id && it.beatsPerBar == 3 }
        action(Service.ACTION_NEXT)
        waitFor { it.index == 1 }
        assertEquals(custom.soundId, PlaybackBus.state.value.soundId)
        assertEquals(4, PlaybackBus.state.value.beatsPerBar)
        context.startService(Intent(context, Service::class.java).apply {
            action = Service.ACTION_APPLY_SOUND
            putExtra(Service.EXTRA_SOUND, SoundProfile.CC0_MPC.id)
            putExtra(Service.EXTRA_BEATS, 2)
            putExtra(Service.EXTRA_SESSION_ONLY, true)
        })
        waitFor { it.soundId == SoundProfile.CC0_MPC.id && it.beatsPerBar == 2 }
        action(Service.ACTION_NEXT)
        waitFor { it.index == 2 }
        assertEquals(SoundProfile.CC0_STUDIO.id, PlaybackBus.state.value.soundId)
        assertEquals(3, PlaybackBus.state.value.beatsPerBar)
    }
}
