package com.wl.pacebeat.audio

import kotlin.math.pow
import kotlin.math.sqrt

internal data class ClickGains(val accent: Double, val normal: Double)

/** Measures one-shot energy; the weighting filters never alter the audible samples. */
internal object ClickLoudness {
    // A fixed reference duration keeps short clicks comparable with long drum tails.
    // These are K-weighted energy targets, not gated LUFS or device sound pressure.
    private val normalEnergy = ClickSynth.SAMPLE_RATE * 0.4 * 10.0.pow(-45.0 / 10.0)
    private val accentEnergy = normalEnergy * 10.0.pow(3.0 / 10.0)

    fun gains(pair: ClickPair): ClickGains = ClickGains(
        gain(pair.accent, accentEnergy),
        gain(pair.normal, normalEnergy)
    )

    private fun gain(samples: ShortArray, targetEnergy: Double): Double {
        val energy = weightedEnergy(samples)
        return if (energy > 1e-12) sqrt(targetEnergy / energy) else 0.0
    }

    /** K-weighted energy, including 100 ms of filter decay after the sample. */
    internal fun weightedEnergy(samples: ShortArray): Double {
        // BS.1770 / De Man weighting at 44.1 kHz: +4 dB shelf, then RLB high pass.
        // Coefficient design: https://github.com/BrechtDeMan/loudness.py
        val shelf = Biquad(
            1.5308412300498355, -2.6509799951536985, 1.1690790799210682,
            -1.6636551132560204, 0.7125954280732254
        )
        val highPass = Biquad(1.0, -2.0, 1.0, -1.9891696736297957, 0.9891990357870394)
        var energy = 0.0
        for (i in 0 until samples.size + ClickSynth.SAMPLE_RATE / 10) {
            val sample = if (i < samples.size) samples[i] / 32768.0 else 0.0
            val weighted = highPass.process(shelf.process(sample))
            energy += weighted * weighted
        }
        return energy
    }

    private class Biquad(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double
    ) {
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        fun process(x: Double): Double {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            return y
        }
    }
}
