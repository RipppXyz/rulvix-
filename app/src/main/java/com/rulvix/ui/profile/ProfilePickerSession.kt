package com.rulvix.ui.profile

import android.content.Context

/** Remembers when a profile was last picked so the chooser can be skipped for 2 hours. */
object ProfilePickerSession {
    private const val PREFS = "rulvix_session"
    private const val KEY_LAST_PICK = "last_profile_pick_ms"
    const val SKIP_WINDOW_MS: Long = 2L * 60L * 60L * 1000L

    fun isFresh(context: Context): Boolean {
        val last = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_LAST_PICK, 0L)
        val elapsed = System.currentTimeMillis() - last
        return last > 0L && elapsed in 0 until SKIP_WINDOW_MS
    }

    fun markPicked(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong(KEY_LAST_PICK, System.currentTimeMillis()).apply()
    }
}
