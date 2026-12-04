package com.scrollstop.app

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

object Prefs {
    const val KEY_INSTAGRAM = "block_instagram"
    const val KEY_YOUTUBE = "block_youtube"
    const val KEY_TIKTOK = "block_tiktok"
    const val KEY_PAUSE = "pause_before"
    const val KEY_LIMIT = "limit_minutes"
    private const val KEY_CONSENT = "accessibility_consent"
    private const val KEY_DAY = "usage_day"
    private const val KEY_USED = "usage_ms"

    fun sp(c: Context): SharedPreferences =
        c.getSharedPreferences("scrollstop", Context.MODE_PRIVATE)

    fun instagram(c: Context) = sp(c).getBoolean(KEY_INSTAGRAM, true)
    fun setInstagram(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_INSTAGRAM, v).apply()

    fun youtube(c: Context) = sp(c).getBoolean(KEY_YOUTUBE, true)
    fun setYoutube(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_YOUTUBE, v).apply()

    fun tiktok(c: Context) = sp(c).getBoolean(KEY_TIKTOK, true)
    fun setTiktok(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_TIKTOK, v).apply()

    /** Show the breathing pause before Reels/Shorts/TikTok. */
    fun pause(c: Context) = sp(c).getBoolean(KEY_PAUSE, true)
    fun setPause(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_PAUSE, v).apply()

    /** 0 means fully blocked. */
    fun limitMinutes(c: Context) = sp(c).getInt(KEY_LIMIT, 0)
    fun setLimitMinutes(c: Context, v: Int) = sp(c).edit().putInt(KEY_LIMIT, v).apply()

    /** User accepted the in-app Accessibility disclosure (Google Play requirement). */
    fun consent(c: Context) = sp(c).getBoolean(KEY_CONSENT, false)
    fun setConsent(c: Context, v: Boolean) = sp(c).edit().putBoolean(KEY_CONSENT, v).apply()

    fun today(): String = LocalDate.now().toString()

    /** Time spent in Reels/Shorts today, in milliseconds. Resets at midnight. */
    fun usedToday(c: Context): Long {
        val p = sp(c)
        return if (p.getString(KEY_DAY, null) == today()) p.getLong(KEY_USED, 0) else 0
    }

    fun saveUsed(c: Context, day: String, ms: Long) {
        sp(c).edit().putString(KEY_DAY, day).putLong(KEY_USED, ms).apply()
    }
}
