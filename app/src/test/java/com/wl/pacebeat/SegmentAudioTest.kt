package com.wl.pacebeat

import com.wl.pacebeat.audio.CountdownSynth
import com.wl.pacebeat.data.*
import com.wl.pacebeat.service.PlaybackBus
import org.junit.Assert.*
import org.junit.Test

class SegmentAudioTest {
    @Test
    fun independentOverridesFollowOnlyTheDefaultsTheyInherit() {
        val defaults = PlayerSettings(soundId = SoundProfile.CC0_STUDIO.id, beatsPerBar = 4, volume = 0.4f, voice = false)
        val inherited = Segment(name = "热身", durationSec = 60, spm = 150)
        assertEquals(defaults, inherited.effectiveSettings(defaults))
        val customSound = inherited.copy(soundId = SoundProfile.PERC_BONGO.id)
        assertEquals(defaults.copy(soundId = customSound.soundId!!), customSound.effectiveSettings(defaults))
        val customBeats = inherited.copy(beatsPerBar = 3)
        assertEquals(defaults.copy(beatsPerBar = 3), customBeats.effectiveSettings(defaults))
        val changed = defaults.copy(soundId = SoundProfile.CC0_MPC.id, beatsPerBar = 2)
        assertEquals(SoundProfile.PERC_BONGO.id, customSound.effectiveSettings(changed).soundId)
        assertEquals(2, customSound.effectiveSettings(changed).beatsPerBar)
    }

    @Test
    fun newFieldsRoundTripForEveryCountdownSourceAndInheritedSound() {
        val file = "countdown_11111111-2222-3333-4444-555555555555.audio"
        val segments = CountdownSound.entries.mapIndexed { i, sound ->
            Segment(name = sound.label, durationSec = 60, spm = 160 + i,
                soundId = if (i == 0) null else SoundProfile.PERC_BONGO.id,
                beatsPerBar = if (i == 0) null else 3,
                countdown = CountdownConfig(enabled = i != 0, seconds = 10, sound = sound,
                    audioFile = if (sound == CountdownSound.FILE) file else null,
                    audioName = if (sound == CountdownSound.FILE) "我的倒数.mp3" else null))
        }
        val plan = WorkoutPlan("分段音效", PlanType.BLANK, segments)
        assertEquals(plan, PlanCodec.decode(PlanCodec.encode(plan)))
        val library = PlanLibrary(listOf(plan))
        assertEquals(library, PlanCodec.decodeLibrary(PlanCodec.encodeLibrary(library)))
    }

    @Test
    fun legacyCountdownKeepsTheFormerVoiceSwitchAndThenBecomesIndependent() {
        val raw = """{"name":"旧计划","type":"EASY","segments":[{"name":"热身","duration":30,"spm":155}]}"""
        for (voice in listOf(true, false)) {
            val migrated = PlanCodec.decode(raw, legacyVoice = voice)!!
            val segment = migrated.segments.single()
            assertEquals(voice, segment.countdown.enabled)
            assertEquals(3, segment.countdown.seconds)
            assertNull(segment.soundId)
            assertNull(segment.beatsPerBar)
            // Once saved, changing the global announcements switch cannot change this stage's countdown.
            val reloaded = PlanCodec.decode(PlanCodec.encode(migrated), legacyVoice = !voice)!!
            assertEquals(segment, reloaded.segments.single())
        }
    }

    @Test
    fun malformedOptionsFallBackAndExternalPathsAreRejected() {
        val raw = """{"segments":[{"name":"跑步","soundId":"unknown","beatsPerBar":99,
          "countdown":{"seconds":999,"sound":"unknown","audioFile":"../../secret"}}]}"""
        val segment = PlanCodec.decode(raw)!!.segments.single()
        assertEquals(SoundProfile.CC0_MPC.id, segment.soundId)
        assertNull(segment.beatsPerBar)
        assertEquals(3, segment.countdown.seconds)
        assertEquals(CountdownSound.VOICE, segment.countdown.sound)
        assertNull(segment.countdown.audioFile)
    }

    @Test
    fun countdownBoundariesNeverAddTimeToTheSegment() {
        for (duration in listOf(3, 5, 10)) {
            val config = CountdownConfig(seconds = duration)
            assertNull(config.remainingSecond(duration * 1000L + 1))
            assertEquals(duration, config.remainingSecond(duration * 1000L))
            assertEquals(1, config.remainingSecond(1000))
            assertEquals(1, config.remainingSecond(1))
            assertNull(config.remainingSecond(0))
            assertNull(config.remainingSecond(-1))
            assertNull(config.copy(enabled = false).remainingSecond(1000))
        }
    }

    @Test
    fun initialPlaybackUsesFirstSegmentSettings() {
        val segment = Segment(name = "自定义音色", durationSec = 60, spm = 172,
            soundId = SoundProfile.PERC_BONGO.id, beatsPerBar = 3)
        PlaybackBus.prepare(WorkoutPlan("测试", PlanType.BLANK, listOf(segment)), PlayerSettings())
        try {
            assertEquals(segment.soundId, PlaybackBus.state.value.soundId)
            assertEquals(3, PlaybackBus.state.value.beatsPerBar)
            assertEquals(172, PlaybackBus.state.value.bpm)
        } finally { PlaybackBus.clear() }
    }

    @Test
    fun builtInMusicHasExactDurationAndBothCuesAreAudible() {
        listOf(3, 5, 10).forEach { seconds ->
            val music = CountdownSynth.music(seconds)
            assertEquals(CountdownSynth.SAMPLE_RATE * seconds, music.size)
            assertTrue(music.any { it.toInt() != 0 })
        }
        val tone = CountdownSynth.tone(780.0)
        assertTrue(tone.any { it.toInt() != 0 })
        assertTrue(kotlin.math.abs(tone.first().toInt()) < 10)
        assertTrue(kotlin.math.abs(tone.last().toInt()) < 100)
    }
}
