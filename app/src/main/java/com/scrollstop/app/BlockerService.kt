package com.scrollstop.app

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import kotlin.math.min

/**
 * Watches Instagram and YouTube. When a Reels / Shorts screen is visible and the user is
 * over the daily limit (or the limit is 0), presses Back.
 *
 * Detection uses view ids of the apps' own screens. They are not public API, so a new
 * Instagram or YouTube version can rename them: then add the new id to the lists below.
 */
class BlockerService : AccessibilityService() {

    private var lastCheck = 0L
    private var lastSeenOnShortVideo = 0L
    private var lastBlock = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        val now = SystemClock.elapsedRealtime()
        if (now - lastCheck < CHECK_INTERVAL_MS) return
        lastCheck = now

        val ids = when (pkg) {
            INSTAGRAM -> if (Prefs.instagram(this)) INSTAGRAM_REELS_IDS else null
            YOUTUBE -> if (Prefs.youtube(this)) YOUTUBE_SHORTS_IDS else null
            else -> null
        }
        if (ids == null) {
            lastSeenOnShortVideo = 0
            return
        }

        val root = rootInActiveWindow ?: return
        val onShortVideo = ids.any { id ->
            root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").any { it.isVisibleToUser }
        }
        if (!onShortVideo) {
            lastSeenOnShortVideo = 0
            return
        }

        val limitMs = Prefs.limitMinutes(this) * 60_000L
        if (limitMs > 0) {
            if (lastSeenOnShortVideo > 0) {
                Prefs.addUsed(this, min(now - lastSeenOnShortVideo, MAX_TICK_MS))
            }
            lastSeenOnShortVideo = now
            if (Prefs.usedToday(this) < limitMs) return
        }

        if (now - lastBlock < BLOCK_COOLDOWN_MS) return
        lastBlock = now
        lastSeenOnShortVideo = 0
        performGlobalAction(GLOBAL_ACTION_BACK)
        val msg = if (limitMs > 0) "Ліміт на сьогодні вичерпано" else
            if (pkg == INSTAGRAM) "Reels заблоковано" else "Shorts заблоковано"
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    override fun onInterrupt() {}

    companion object {
        const val INSTAGRAM = "com.instagram.android"
        const val YOUTUBE = "com.google.android.youtube"

        private val INSTAGRAM_REELS_IDS = listOf(
            "clips_viewer_view_pager",
            "clips_viewer_container",
            "root_clips_layout",
            "clips_video_container",
        )
        private val YOUTUBE_SHORTS_IDS = listOf(
            "reel_recycler",
            "reel_player_page_container",
            "reel_watch_player",
            "shorts_container",
        )

        private const val CHECK_INTERVAL_MS = 300L
        private const val MAX_TICK_MS = 5_000L
        private const val BLOCK_COOLDOWN_MS = 1_000L
    }
}
