/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped

import java.util.Calendar

object WrappedConstants {
    val YEAR: Int
        get() = Calendar.getInstance().get(Calendar.YEAR)

    val PLAYLIST_NAME: String
        get() = "vivimusic $YEAR"

    fun yearRangeMs(year: Int = YEAR): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            set(year, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = Calendar.getInstance().apply {
            set(year, Calendar.DECEMBER, 31, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        return start to end
    }
}
