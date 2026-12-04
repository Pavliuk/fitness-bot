package com.scrollstop.app

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

object Prefs {
    private const val KEY_INSTAGRAM = "block_instagram"
    private const val KEY_YOUTUBE = "block_youtube"
    private const val KEY_LIMIT = "limit_minutes"
    private const val KEY_DAY = "usage_day"
    private const val KEY_USED = "usage_ms"

    private fun sp(c: Context): SharedPreferences =
        c.getSharedPreferences("scrollstop", Context.MODE_PRIVATE)

    fun instagram(c: Context) = sp(c).getBoolean(KEY_INSTAGRAM, true)
    fun setInstagram(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_INSTAGRAM, v).apply()

    fun youtube(c: Context) = sp(c).getBoolean(KEY_YOUTUBE, true)
    fun setYoutube(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_YOUTUBE, v).apply()

    /** 0 means fully blocked. */
    fun limitMinutes(c: Context) = sp(c).getInt(KEY_LIMIT, 0)
    fun setLimitMinutes(c: Context, v: Int) = sp(c).edit().putInt(KEY_LIMIT, v).apply()

    private fun today() = LocalDate.now().toString()

    /** Time spent in Reels/Shorts today, in milliseconds. Resets at midnight. */
    fun usedToday(c: Context): Long {
        val p = sp(c)
        return if (p.getString(KEY_DAY, null) == today()) p.getLong(KEY_USED, 0) else 0
    }

    fun addUsed(c: Context, ms: Long) {
        sp(c).edit()
            .putString(KEY_DAY, today())
            .putLong(KEY_USED, usedToday(c) + ms)
            .apply()
    }
}
