package com.wl.pacebeat

import com.wl.pacebeat.audio.ClickLoudness
import com.wl.pacebeat.audio.ClickPair
import com.wl.pacebeat.audio.ClickSynth
import com.wl.pacebeat.data.SoundProfile
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClickLoudnessTest {
    @Test
    fun allFourBoostLevelsAreLinearAndUnclippedForEverySampleAndBeatGroup() {
        for ((profile, pair) in samples) {
            for (bpm in listOf(100, 160, 200, 240, 300)) {
                for (beats in 2..4) {
                    val base = ClickSynth.buildBar(bpm, pair, 1, beats)
                    var previous = base
                    for (boost in 2..4) {
                        val bar = ClickSynth.buildBar(bpm, pair, boost, beats)
                        val label = "$profile at $bpm SPM, $beats beats, ${boost}x"
                        assertFalse("$label must differ from the previous level", bar.contentEquals(previous))
                        assertEquals("$label amplitude ratio", boost.toDouble(), rms(bar) / rms(base), 0.002)
                        assertTrue("$label peak headroom", bar.all { abs(it.toInt()) <= 31_129 })
                        previous = bar
                    }
                }
            }
        }
    }

    @Test
    fun calibratedSamplesHaveConsistentEnergyAndThreeDbAccents() {
        // 100 SPM leaves enough space to measure each complete hit without overlap.
        val framesPerBeat = ClickSynth.SAMPLE_RATE * 60 / 100
        val normalLevels = mutableListOf<Double>()
        val accentLevels = mutableListOf<Double>()
        for ((profile, pair) in samples) {
            val bar = ClickSynth.buildBar(100, pair, 4, 2)
            val accent = ClickLoudness.weightedEnergy(bar.copyOfRange(0, framesPerBeat))
            val normal = ClickLoudness.weightedEnergy(bar.copyOfRange(framesPerBeat, bar.size))
            assertEquals("$profile accent contrast", 3.0, 10 * log10(accent / normal), 0.02)
            normalLevels += 10 * log10(normal)
            accentLevels += 10 * log10(accent)
        }
        assertTrue("normal hits match across sounds", normalLevels.max() - normalLevels.min() < 0.02)
        assertTrue("accents match across sounds", accentLevels.max() - accentLevels.min() < 0.02)
    }

    @Test
    fun fallbackSoundsAlsoHaveFourDistinctBoostLevelsAndStrongerAccents() {
        val framesPerBeat = ClickSynth.SAMPLE_RATE * 60 / 100
        for (profile in SoundProfile.entries) {
            val base = ClickSynth.buildBar(100, profile, 1, 2)
            for (boost in 2..4) {
                val bar = ClickSynth.buildBar(100, profile, boost, 2)
                assertEquals("$profile fallback boost", boost.toDouble(), rms(bar) / rms(base), 0.002)
                assertTrue(bar.all { abs(it.toInt()) <= 31_129 })
            }
            val accent = ClickLoudness.weightedEnergy(base.copyOfRange(0, framesPerBeat))
            val normal = ClickLoudness.weightedEnergy(base.copyOfRange(framesPerBeat, base.size))
            assertEquals("$profile fallback accent", 3.0, 10 * log10(accent / normal), 0.02)
        }
    }

    @Test
    fun overlappingTailsReserveTheSameHeadroomAtEveryBoost() {
        // Near-DC samples need large calibration gains and overlap several beats.
        val pair = ClickPair(ShortArray(44_100) { Short.MAX_VALUE }, ShortArray(44_100) { Short.MIN_VALUE })
        val base = ClickSynth.buildBar(300, pair, 1, 4)
        for (boost in 2..4) {
            val bar = ClickSynth.buildBar(300, pair, boost, 4)
            assertEquals(boost.toDouble(), rms(bar) / rms(base), 0.002)
            assertTrue(bar.all { abs(it.toInt()) <= 31_129 })
        }
    }

    @Test
    fun silenceAndEmptySamplesStaySilent() {
        for (pair in listOf(ClickPair(shortArrayOf(), shortArrayOf()),
            ClickPair(ShortArray(1000), ShortArray(1000)))) {
            assertTrue(ClickSynth.buildBar(160, pair, 4, 2).all { it == 0.toShort() })
        }
    }

    @Test
    fun paddingDoesNotChangeCalibrationAndWeightingAccountsForFrequency() {
        val pair = samples.getValue(SoundProfile.CC0_MPC)
        val padded = ClickPair(pair.accent + ShortArray(22_050), pair.normal + ShortArray(22_050))
        assertEquals(pair.gains.accent, padded.gains.accent, 0.000001)
        assertEquals(pair.gains.normal, padded.gains.normal, 0.000001)
        fun tone(hz: Double) = ShortArray(44_100) { (8000 * sin(2 * PI * hz * it / 44_100)).roundToInt().toShort() }
        val low = ClickLoudness.weightedEnergy(tone(50.0))
        val mid = ClickLoudness.weightedEnergy(tone(1000.0))
        assertTrue("weighting should discount low bass at equal RMS", mid > low * 2)
    }

    private fun rms(samples: ShortArray): Double = sqrt(samples.sumOf { it.toDouble() * it } / samples.size)

    private companion object {
        val samples = SoundProfile.entries.associateWith { profile ->
            fun read(kind: String): ShortArray {
                val bytes = File("src/main/assets/sounds/${profile.id}_$kind.pcm").readBytes()
                return ShortArray(bytes.size / 2).also {
                    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it)
                }
            }
            ClickPair(read("accent"), read("normal"))
        }
    }
}
