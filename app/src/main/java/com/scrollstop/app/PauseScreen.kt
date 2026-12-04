package com.scrollstop.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.TextView

/**
 * The "take a breath" screen shown before Reels, Shorts or TikTok. A slow breathing circle,
 * "Close" right away, "Continue" only after a few seconds. Used both as an overlay from the
 * accessibility service and as an in-app preview.
 */
object PauseScreen {

    const val SECONDS = 5
    private const val BREATH_MS = 4_000L

    fun create(base: Context, target: String, onClose: () -> Unit, onContinue: () -> Unit): View {
        val ctx = ContextThemeWrapper(base, R.style.AppTheme)
        val root = LayoutInflater.from(ctx).inflate(R.layout.overlay_pause, null)
        val circle = root.findViewById<View>(R.id.breathCircle)
        val label = root.findViewById<TextView>(R.id.breathLabel)
        val close = root.findViewById<TextView>(R.id.pauseClose)
        val cont = root.findViewById<TextView>(R.id.pauseContinue)
        root.findViewById<TextView>(R.id.pauseSubtitle).text =
            ctx.getString(R.string.pause_subtitle, target)

        close.setOnClickListener { onClose() }
        cont.setOnClickListener { if (cont.isEnabled) onContinue() }

        // Back = close.
        root.isFocusableInTouchMode = true
        root.defaultFocusHighlightEnabled = false // no grey focus tint over the whole screen
        root.setOnKeyListener { _, code, ev ->
            if (code == KeyEvent.KEYCODE_BACK) {
                if (ev.action == KeyEvent.ACTION_UP) onClose()
                true
            } else false
        }

        val handler = Handler(Looper.getMainLooper())
        var left = SECONDS
        val tick = object : Runnable {
            override fun run() {
                if (left > 0) {
                    cont.isEnabled = false
                    cont.alpha = 0.45f
                    cont.text = ctx.getString(R.string.pause_continue_wait, left)
                    left--
                    handler.postDelayed(this, 1_000)
                } else {
                    cont.isEnabled = true
                    cont.alpha = 1f
                    cont.setText(R.string.pause_continue)
                }
            }
        }

        var inhale = true
        val breath = ValueAnimator.ofFloat(0.62f, 1f).apply {
            duration = BREATH_MS
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                val s = it.animatedValue as Float
                circle.scaleX = s
                circle.scaleY = s
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationRepeat(animation: Animator) {
                    inhale = !inhale
                    label.setText(if (inhale) R.string.breath_in else R.string.breath_out)
                }
            })
        }

        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                label.setText(R.string.breath_in)
                breath.start()
                tick.run()
                root.requestFocus()
            }

            override fun onViewDetachedFromWindow(v: View) {
                breath.cancel()
                handler.removeCallbacks(tick)
            }
        })
        return root
    }
}
