package com.scrollstop.app

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import kotlin.math.min

/**
 * Watches Instagram, YouTube and TikTok only (packageNames in accessibility_config.xml), so it
 * does nothing while other apps are open. When a Reels / Shorts screen (or TikTok) is visible
 * and the user is over the daily limit (or the limit is 0), leaves it: Back for Reels/Shorts,
 * Home for TikTok (Back there only scrolls the feed).
 *
 * Kept light on purpose:
 * - settings live in fields, reloaded only when they change;
 * - the screen is inspected at most once per CHECK_INTERVAL_MS;
 * - usage is counted in memory and written to disk at most every SAVE_INTERVAL_MS;
 * - accessibility nodes are recycled right after use (matters on Android 8–12).
 *
 * TikTok is all short video and its view ids are obfuscated, so the whole app counts.
 *
 * Instagram/YouTube detection uses view ids of the apps' own screens. They are not public API, so a new
 * Instagram or YouTube version can rename them: then add the new id to the lists below.
 */
class BlockerService : AccessibilityService() {

    private lateinit var prefs: SharedPreferences
    private var blockInstagram = true
    private var blockYoutube = true
    private var blockTiktok = true
    private var limitMs = 0L

    private var day = ""
    private var usedMs = 0L
    private var dirty = false
    private var lastSave = 0L

    private var lastCheck = 0L
    private var lastSeenOnShortVideo = 0L
    private var lastBlock = 0L

    // Strong reference: SharedPreferences keeps listeners only weakly.
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == Prefs.KEY_INSTAGRAM || key == Prefs.KEY_YOUTUBE || key == Prefs.KEY_TIKTOK ||
            key == Prefs.KEY_LIMIT) {
            loadSettings()
        }
    }

    override fun onServiceConnected() {
        prefs = Prefs.sp(this)
        loadSettings()
        day = Prefs.today()
        usedMs = Prefs.usedToday(this)
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
    }

    private fun loadSettings() {
        blockInstagram = Prefs.instagram(this)
        blockYoutube = Prefs.youtube(this)
        blockTiktok = Prefs.tiktok(this)
        limitMs = Prefs.limitMinutes(this) * 60_000L
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        val now = SystemClock.elapsedRealtime()
        if (now - lastCheck < CHECK_INTERVAL_MS) return
        lastCheck = now

        val isTiktok = pkg in TIKTOK
        val onShortVideo = when {
            blockInstagram && pkg == INSTAGRAM -> isOnShortVideo(pkg, INSTAGRAM_REELS_IDS)
            blockYoutube && pkg == YOUTUBE -> isOnShortVideo(pkg, YOUTUBE_SHORTS_IDS)
            blockTiktok && isTiktok -> isInForeground(pkg)
            else -> false
        }
        if (!onShortVideo) {
            leftShortVideo()
            return
        }

        if (limitMs > 0) {
            if (lastSeenOnShortVideo > 0) addUsed(min(now - lastSeenOnShortVideo, MAX_TICK_MS), now)
            lastSeenOnShortVideo = now
            if (usedMs < limitMs) return
        }

        if (now - lastBlock < BLOCK_COOLDOWN_MS) return
        lastBlock = now
        leftShortVideo()
        performGlobalAction(if (isTiktok) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK)
        val msg = when {
            limitMs > 0 -> R.string.toast_limit
            pkg == INSTAGRAM -> R.string.toast_reels
            isTiktok -> R.string.toast_tiktok
            else -> R.string.toast_shorts
        }
        Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
    }

    @Suppress("DEPRECATION") // recycle() is a no-op on 33+, but frees native memory on older versions
    private fun isOnShortVideo(pkg: String, ids: Array<String>): Boolean {
        val root = rootInActiveWindow ?: return false
        try {
            for (id in ids) {
                val nodes = root.findAccessibilityNodeInfosByViewId("$pkg:id/$id")
                var found = false
                for (n in nodes) {
                    if (!found && n.isVisibleToUser) found = true
                    n.recycle()
                }
                if (found) return true
            }
            return false
        } finally {
            root.recycle()
        }
    }

    @Suppress("DEPRECATION")
    private fun isInForeground(pkg: String): Boolean {
        val root = rootInActiveWindow ?: return false
        try {
            return root.packageName?.toString() == pkg
        } finally {
            root.recycle()
        }
    }

    private fun addUsed(ms: Long, now: Long) {
        val today = Prefs.today()
        if (today != day) { day = today; usedMs = 0 }
        usedMs += ms
        dirty = true
        if (now - lastSave >= SAVE_INTERVAL_MS) save(now)
    }

    private fun leftShortVideo() {
        lastSeenOnShortVideo = 0
        if (dirty) save(SystemClock.elapsedRealtime())
    }

    private fun save(now: Long) {
        Prefs.saveUsed(this, day, usedMs)
        dirty = false
        lastSave = now
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (::prefs.isInitialized) {
            if (dirty) save(SystemClock.elapsedRealtime())
            prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        }
        super.onDestroy()
    }

    private companion object {
        const val INSTAGRAM = "com.instagram.android"
        const val YOUTUBE = "com.google.android.youtube"
        // Global TikTok and the build used in some Asian markets.
        val TIKTOK = setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")

        val INSTAGRAM_REELS_IDS = arrayOf(
            "clips_viewer_view_pager",
            "clips_viewer_container",
            "root_clips_layout",
            "clips_video_container",
        )
        val YOUTUBE_SHORTS_IDS = arrayOf(
            "reel_recycler",
            "reel_player_page_container",
            "reel_watch_player",
            "shorts_container",
        )

        const val CHECK_INTERVAL_MS = 500L
        const val MAX_TICK_MS = 5_000L
        const val BLOCK_COOLDOWN_MS = 1_000L
        const val SAVE_INTERVAL_MS = 30_000L
    }
}
