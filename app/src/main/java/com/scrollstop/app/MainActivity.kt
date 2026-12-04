package com.scrollstop.app

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var statusPill: TextView
    private lateinit var ring: RingView
    private lateinit var heroValue: TextView
    private lateinit var heroCaption: TextView
    private lateinit var heroTitle: TextView
    private lateinit var openSettings: View
    private lateinit var declined: View
    private lateinit var limitValue: TextView
    private lateinit var limitUnit: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusPill = findViewById(R.id.statusPill)
        ring = findViewById(R.id.ring)
        heroValue = findViewById(R.id.heroValue)
        heroCaption = findViewById(R.id.heroCaption)
        heroTitle = findViewById(R.id.heroTitle)
        openSettings = findViewById(R.id.openSettings)
        declined = findViewById(R.id.declined)
        limitValue = findViewById(R.id.limitValue)
        limitUnit = findViewById(R.id.limitUnit)

        openSettings.setOnClickListener { requestAccessibility() }
        findViewById<View>(R.id.privacy).setOnClickListener { showPrivacyPolicy() }

        bindSwitch(R.id.switchInstagram, Prefs.instagram(this)) { Prefs.setInstagram(this, it) }
        bindSwitch(R.id.switchYoutube, Prefs.youtube(this)) { Prefs.setYoutube(this, it) }
        bindSwitch(R.id.switchTiktok, Prefs.tiktok(this)) { Prefs.setTiktok(this, it) }
        bindSwitch(R.id.switchPause, Prefs.pause(this)) { Prefs.setPause(this, it) }
        findViewById<View>(R.id.pauseTry).setOnClickListener { previewPause() }
        setupOemHint()

        findViewById<View>(R.id.limitMinus).setOnClickListener { stepLimit(-1) }
        findViewById<View>(R.id.limitPlus).setOnClickListener { stepLimit(+1) }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun bindSwitch(id: Int, checked: Boolean, save: (Boolean) -> Unit) {
        findViewById<Switch>(id).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, v -> save(v) }
        }
    }

    /** Shows the same breathing pause the service shows over Reels/Shorts/TikTok. */
    private fun previewPause() {
        val dialog = Dialog(this, R.style.AppTheme)
        val view = PauseScreen.create(
            this, getString(R.string.target_reels),
            onClose = { dialog.dismiss() },
            onContinue = { dialog.dismiss() },
        )
        dialog.setContentView(view)
        dialog.show()
    }

    /**
     * Some brands stop background services to save battery, which would silently turn the
     * limiter off. On those phones, explain how to exempt ScrollStop.
     */
    private fun setupOemHint() {
        val brand = Build.MANUFACTURER.lowercase()
        if (AGGRESSIVE_BRANDS.none { brand.contains(it) }) return
        findViewById<View>(R.id.oemCard).visibility = View.VISIBLE
        findViewById<TextView>(R.id.oemText).text =
            getString(R.string.oem_text, Build.MANUFACTURER.replaceFirstChar { it.uppercase() })
        findViewById<View>(R.id.oemButton).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        }
    }

    /** Moves the daily limit to the previous/next preset. */
    private fun stepLimit(direction: Int) {
        val current = Prefs.limitMinutes(this)
        val next = if (direction > 0) {
            LIMIT_STEPS.firstOrNull { it > current } ?: LIMIT_STEPS.last()
        } else {
            LIMIT_STEPS.lastOrNull { it < current } ?: 0
        }
        Prefs.setLimitMinutes(this, next)
        refresh()
    }

    /**
     * Google Play policy: before sending the user to the Accessibility settings, show an
     * in-app prominent disclosure and get affirmative consent. Declining is respected and
     * the disclosure is shown again the next time the user taps the button.
     */
    private fun requestAccessibility() {
        AlertDialog.Builder(this)
            .setTitle(R.string.disclosure_title)
            .setMessage(getText(R.string.disclosure_text))
            .setCancelable(false)
            .setPositiveButton(R.string.disclosure_agree) { _, _ ->
                Prefs.setConsent(this, true)
                declined.visibility = View.GONE
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton(R.string.disclosure_decline) { _, _ ->
                Prefs.setConsent(this, false)
                declined.visibility = View.VISIBLE
            }
            .show()
    }

    private fun showPrivacyPolicy() {
        AlertDialog.Builder(this)
            .setTitle(R.string.privacy_title)
            .setMessage(R.string.privacy_text)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    private fun refresh() {
        val on = isServiceEnabled()
        val accent = getColor(R.color.accent)

        statusPill.setText(if (on) R.string.status_pill_on else R.string.status_pill_off)
        statusPill.setTextColor(getColor(if (on) R.color.good else R.color.accent))
        statusPill.backgroundTintList =
            ColorStateList.valueOf(getColor(if (on) R.color.good_soft else R.color.accent_soft))
        heroTitle.setText(if (on) R.string.hero_title_on else R.string.hero_title_off)
        openSettings.visibility = if (on) View.GONE else View.VISIBLE
        if (on) declined.visibility = View.GONE

        val limit = Prefs.limitMinutes(this)
        val ringColor = if (on) accent else getColor(R.color.text_secondary)
        if (limit > 0) {
            val used = (Prefs.usedToday(this) / 60_000).toInt()
            heroValue.text = used.toString()
            heroCaption.text = getString(R.string.hero_caption_limit, limit)
            ring.setProgress(used.toFloat() / limit, ringColor)
            limitValue.text = limit.toString()
            limitUnit.setText(R.string.limit_unit)
        } else {
            heroValue.text = "0"
            heroCaption.setText(R.string.hero_caption_blocked)
            ring.setProgress(1f, ringColor)
            limitValue.text = "0"
            limitUnit.setText(R.string.limit_unit_blocked)
        }
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = ComponentName(this, BlockerService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    private companion object {
        val LIMIT_STEPS = intArrayOf(0, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240)
        val AGGRESSIVE_BRANDS = listOf(
            "xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "realme", "oneplus",
            "vivo", "iqoo", "meizu", "asus", "tecno", "infinix", "itel", "samsung", "nothing",
        )
    }
}
