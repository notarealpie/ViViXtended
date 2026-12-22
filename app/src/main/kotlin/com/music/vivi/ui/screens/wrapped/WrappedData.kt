/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped

object WrappedMessages {
    private val quips = listOf(
        0L..999L to listOf(
            "Just warming up the speakers.",
            "Short, sweet, and well spent.",
            "A quick dip into your soundtrack.",
        ),
        1_000L..4_999L to listOf(
            "A healthy balance of silence and sound.",
            "Steady vibes all year long.",
            "Always ready with the right track.",
        ),
        5_000L..14_999L to listOf(
            "A solid soundtrack for the year.",
            "Your commute definitely stayed interesting.",
            "Consistent, rhythmic, and all yours.",
        ),
        15_000L..39_999L to listOf(
            "Music might actually be your oxygen.",
            "Your headphones earned overtime this year.",
            "Main character soundtrack, unlocked.",
        ),
        40_000L..Long.MAX_VALUE to listOf(
            "You practically lived inside your library.",
            "Certified heavy listener.",
            "Silence didn't stand a chance.",
        ),
    )

    fun forMinutes(minutes: Long): String {
        val pool = quips.firstOrNull { minutes in it.first }?.second ?: return "Thanks for pressing play."
        return pool.random()
    }
}
