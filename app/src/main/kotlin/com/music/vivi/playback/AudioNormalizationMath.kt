/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.playback

import kotlin.math.pow

/**
 * Computes attenuation-only linear PCM audio normalization from YouTube loudness metadata.
 *
 * `loudnessDb` is relative to YouTube's `-14.0 LUFS` target; `perceptualLoudnessDb` is absolute
 * loudness in LUFS/LKFS and must be converted against [TARGET_LUFS] before computing gain.
 *
 * Tracks louder than target are attenuated cleanly via `player.volume` (down to
 * [MIN_ATTENUATION_DB]). Tracks at or below target stay at unity (`1f`), avoiding Android
 * `LoudnessEnhancer` dynamic compression, pumping, and OEM driver quirks.
 */
internal object AudioNormalizationMath {
    const val TARGET_LUFS = -14.0
    const val MIN_ATTENUATION_DB = -12f // -12.0 dB max downward attenuation (~0.251x amplitude)

    private const val MIN_VALID_RELATIVE_DB = -30.0
    private const val MAX_VALID_RELATIVE_DB = 24.0
    private const val MIN_VALID_PERCEPTUAL_LUFS = -45.0
    private const val MAX_VALID_PERCEPTUAL_LUFS = 0.0

    fun resolveRelativeLoudnessDb(loudnessDb: Double?, perceptualLoudnessDb: Double?): Float? {
        if (loudnessDb != null && loudnessDb.isFinite() && loudnessDb in MIN_VALID_RELATIVE_DB..MAX_VALID_RELATIVE_DB) {
            return loudnessDb.toFloat()
        }
        if (perceptualLoudnessDb != null && perceptualLoudnessDb.isFinite() && perceptualLoudnessDb in MIN_VALID_PERCEPTUAL_LUFS..MAX_VALID_PERCEPTUAL_LUFS) {
            return (perceptualLoudnessDb - TARGET_LUFS).toFloat()
        }
        return null
    }

    fun computeVolumeScale(enabled: Boolean, relativeLoudnessDb: Float?): Float {
        if (!enabled || relativeLoudnessDb == null || !relativeLoudnessDb.isFinite()) return 1f
        val desiredGainDb = -relativeLoudnessDb
        if (desiredGainDb >= -0.05f) return 1f
        val clampedDb = desiredGainDb.coerceAtLeast(MIN_ATTENUATION_DB)
        return 10f.pow(clampedDb / 20f).coerceIn(0.25f, 1f)
    }
}
