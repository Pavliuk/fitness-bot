package com.scrollstop.app

import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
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
 * Pause: before Reels/Shorts/TikTok (when not blocked) a full-screen "take a breath" overlay
 * is shown; the video's sound is paused via transient audio focus. "Continue" allows the
 * session until the user is away from short video for SESSION_GAP_MS.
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
    private var pauseEnabled = true
    private var limitMs = 0L

    private var day = ""
    private var usedMs = 0L
    private var dirty = false
    private var lastSave = 0L

    private var lastCheck = 0L
    private var lastSeenOnShortVideo = 0L
    private var lastBlock = 0L
    private var lastShortSeen = 0L
    private var sessionAllowed = false

    private val handler = Handler(Looper.getMainLooper())
    private var overlay: View? = null
    private var focusRequest: AudioFocusRequest? = null
    private val overlayWatchdog = object : Runnable {
        override fun run() {
            if (overlay == null) return
            // User went Home / to another app while the pause was up: just remove it.
            if (!targetAppVisible()) hidePause() else handler.postDelayed(this, 1_000)
        }
    }

    // Strong reference: SharedPreferences keeps listeners only weakly.
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == Prefs.KEY_INSTAGRAM || key == Prefs.KEY_YOUTUBE || key == Prefs.KEY_TIKTOK ||
            key == Prefs.KEY_LIMIT || key == Prefs.KEY_PAUSE) {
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
        pauseEnabled = Prefs.pause(this)
        limitMs = Prefs.limitMinutes(this) * 60_000L
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        val now = SystemClock.elapsedRealtime()
        if (overlay != null) return // paused: nothing to count or block
        if (now - lastCheck < CHECK_INTERVAL_MS) return
        lastCheck = now

        val isTiktok = pkg in TIKTOK
        val onShortVideo = when {
            blockInstagram && pkg == INSTAGRAM -> isOnShortVideo(pkg, INSTAGRAM_REELS_IDS)
            blockYoutube && pkg in YOUTUBE_PKGS -> isOnShortVideo(pkg, YOUTUBE_SHORTS_IDS)
            blockTiktok && isTiktok -> isInForeground(pkg)
            else -> false
        }
        if (!onShortVideo) {
            leftShortVideo()
            return
        }

        if (now - lastShortSeen > SESSION_GAP_MS) sessionAllowed = false
        lastShortSeen = now

        val blocked = limitMs == 0L || usedMs >= limitMs
        if (!blocked && pauseEnabled && !sessionAllowed) {
            lastSeenOnShortVideo = 0
            showPause(pkg)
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

    private fun showPause(pkg: String) {
        val isTiktok = pkg in TIKTOK
        val target = getString(
            when {
                pkg == INSTAGRAM -> R.string.target_reels
                isTiktok -> R.string.target_tiktok
                else -> R.string.target_shorts
            }
        )
        val view = PauseScreen.create(
            this, target,
            onClose = {
                hidePause()
                performGlobalAction(if (isTiktok) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK)
            },
            onContinue = {
                sessionAllowed = true
                lastShortSeen = SystemClock.elapsedRealtime()
                hidePause()
            },
        )
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE,
        )
        try {
            getSystemService(WindowManager::class.java).addView(view, params)
        } catch (e: RuntimeException) {
            return
        }
        overlay = view
        pauseMedia()
        handler.postDelayed(overlayWatchdog, 1_000)
    }

    private fun hidePause() {
        val view = overlay ?: return
        overlay = null
        handler.removeCallbacks(overlayWatchdog)
        try {
            getSystemService(WindowManager::class.java).removeView(view)
        } catch (_: RuntimeException) {
        }
        resumeMedia()
    }

    /** Transient audio focus makes Instagram/YouTube/TikTok pause their sound. */
    private fun pauseMedia() {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_UNKNOWN)
                    .build()
            )
            .setOnAudioFocusChangeListener { }
            .build()
        getSystemService(AudioManager::class.java).requestAudioFocus(request)
        focusRequest = request
    }

    private fun resumeMedia() {
        val request = focusRequest ?: return
        focusRequest = null
        getSystemService(AudioManager::class.java).abandonAudioFocusRequest(request)
    }

    @Suppress("DEPRECATION")
    private fun targetAppVisible(): Boolean {
        val all = windows
        if (all.isEmpty()) return true // can't tell: keep the pause
        for (w in all) {
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val root = w.root ?: continue
            val p = root.packageName?.toString()
            root.recycle()
            if (p == INSTAGRAM || p in YOUTUBE_PKGS || p in TIKTOK) return true
        }
        return false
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

    override fun onInterrupt() {
        hidePause()
    }

    override fun onDestroy() {
        hidePause()
        if (::prefs.isInitialized) {
            if (dirty) save(SystemClock.elapsedRealtime())
            prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        }
        super.onDestroy()
    }

    private companion object {
        const val INSTAGRAM = "com.instagram.android"
        // Official YouTube and the popular ReVanced build (same screen ids).
        val YOUTUBE_PKGS = setOf("com.google.android.youtube", "app.revanced.android.youtube")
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
        const val SESSION_GAP_MS = 60_000L
    }
}
