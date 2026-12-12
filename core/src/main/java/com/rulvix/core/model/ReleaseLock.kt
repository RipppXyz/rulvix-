package com.rulvix.core.model

import java.time.LocalDate

/**
 * Titles that are not released yet stay locked, and only become playable
 * [GRACE_DAYS] days after their release date.
 */
object ReleaseLock {
    const val GRACE_DAYS: Long = 2L

    fun isLocked(releaseDate: String?, year: Int?, status: ReleaseStatus? = null): Boolean {
        val today = LocalDate.now()
        val parsed = releaseDate
            ?.trim()
            ?.take(10)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (parsed != null) {
            return today.isBefore(parsed.plusDays(GRACE_DAYS))
        }
        if (status == ReleaseStatus.UPCOMING) return true
        if (year != null && year > today.year) return true
        return false
    }
}
