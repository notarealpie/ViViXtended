package com.music.vivi.playback

import com.music.vivi.constants.CrossfadeCurve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPlaybackMathTest {

    @Test
    fun allCrossfadeCurvesPreserveConstantPowerAndMonotonicBounds() {
        for (curve in CrossfadeCurve.entries) {
            assertEquals(1f, curve.fadeOut(0f), 1e-5f)
            assertEquals(0f, curve.fadeOut(1f), 1e-5f)
            assertEquals(0f, curve.fadeIn(0f), 1e-5f)
            assertEquals(1f, curve.fadeIn(1f), 1e-5f)

            // Out-of-range inputs must clamp safely
            assertEquals(1f, curve.fadeOut(-0.5f), 1e-5f)
            assertEquals(0f, curve.fadeIn(-0.5f), 1e-5f)
            assertEquals(0f, curve.fadeOut(1.5f), 1e-5f)
            assertEquals(1f, curve.fadeIn(1.5f), 1e-5f)

            var prevOut = 1f
            var prevIn = 0f
            for (step in 0..100) {
                val t = step / 100f
                val outGain = curve.fadeOut(t)
                val inGain = curve.fadeIn(t)

                assertTrue("$curve fadeOut in [0,1]", outGain in 0f..1f)
                assertTrue("$curve fadeIn in [0,1]", inGain in 0f..1f)
                assertTrue("$curve fadeOut monotonic", outGain <= prevOut + 1e-5f)
                assertTrue("$curve fadeIn monotonic", inGain >= prevIn - 1e-5f)

                // Constant acoustic power: out^2 + in^2 == 1.0 prevents spikes and mid-fade dips
                val power = outGain * outGain + inGain * inGain
                assertEquals("$curve constant power at t=$t", 1f, power, 1e-4f)

                prevOut = outGain
                prevIn = inGain
            }
        }
    }

    @Test
    fun resolveRelativeLoudnessDbHandlesRelativePerceptualAndOutliers() {
        // loudnessDb takes priority over perceptualLoudnessDb
        assertEquals(3.5f, AudioNormalizationMath.resolveRelativeLoudnessDb(3.5, -8.0)!!, 1e-4f)
        assertEquals(-2.0f, AudioNormalizationMath.resolveRelativeLoudnessDb(-2.0, -14.0)!!, 1e-4f)

        // perceptualLoudnessDb is absolute LUFS relative to -14.0 target
        assertEquals(0.0f, AudioNormalizationMath.resolveRelativeLoudnessDb(null, -14.0)!!, 1e-4f)
        assertEquals(6.0f, AudioNormalizationMath.resolveRelativeLoudnessDb(null, -8.0)!!, 1e-4f)
        assertEquals(-5.0f, AudioNormalizationMath.resolveRelativeLoudnessDb(null, -19.0)!!, 1e-4f)

        // Invalid loudnessDb falls back to valid perceptualLoudnessDb
        assertEquals(2.0f, AudioNormalizationMath.resolveRelativeLoudnessDb(Double.NaN, -12.0)!!, 1e-4f)
        assertEquals(2.0f, AudioNormalizationMath.resolveRelativeLoudnessDb(99.0, -12.0)!!, 1e-4f)

        // Outliers, non-finite values, and nulls return null
        assertEquals(null, AudioNormalizationMath.resolveRelativeLoudnessDb(null, null))
        assertEquals(null, AudioNormalizationMath.resolveRelativeLoudnessDb(Double.NaN, Double.POSITIVE_INFINITY))
        assertEquals(null, AudioNormalizationMath.resolveRelativeLoudnessDb(null, 2.0))
        assertEquals(null, AudioNormalizationMath.resolveRelativeLoudnessDb(null, -50.0))
    }

    @Test
    fun normalizationAttenuatesLoudTracksOnlyWithoutBoost() {
        // Disabled, missing, or non-finite -> unity gain
        assertEquals(1f, AudioNormalizationMath.computeVolumeScale(false, 6f), 1e-5f)
        assertEquals(1f, AudioNormalizationMath.computeVolumeScale(true, null), 1e-5f)
        assertEquals(1f, AudioNormalizationMath.computeVolumeScale(true, Float.NaN), 1e-5f)

        // Loud track (+6 dB above target) -> ~0.501x linear attenuation
        assertEquals(0.501187f, AudioNormalizationMath.computeVolumeScale(true, 6.0f), 0.005f)

        // Loud perceptual track (-8 LUFS -> +6 dB relative) -> attenuated instead of boosted
        val perceptualLoud = AudioNormalizationMath.resolveRelativeLoudnessDb(null, -8.0)
        assertEquals(0.501187f, AudioNormalizationMath.computeVolumeScale(true, perceptualLoud), 0.005f)

        // Very loud track (+20 dB) -> clamped to -12 dB minimum attenuation (~0.251x)
        val extremeLoud = AudioNormalizationMath.computeVolumeScale(true, 20.0f)
        assertTrue(extremeLoud >= 0.25f)
        assertEquals(0.251189f, extremeLoud, 0.005f)

        // Tracks at or below target remain untouched at unity (no LoudnessEnhancer boost)
        assertEquals(1f, AudioNormalizationMath.computeVolumeScale(true, 0.0f), 1e-5f)
        assertEquals(1f, AudioNormalizationMath.computeVolumeScale(true, -3.0f), 1e-5f)
        assertEquals(1f, AudioNormalizationMath.computeVolumeScale(true, -12.0f), 1e-5f)
    }
}
