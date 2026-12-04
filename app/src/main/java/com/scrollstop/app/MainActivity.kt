package com.scrollstop.app

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var usage: TextView
    private lateinit var declined: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        status = findViewById(R.id.status)
        usage = findViewById(R.id.usage)
        declined = findViewById(R.id.declined)

        findViewById<Button>(R.id.openSettings).setOnClickListener { requestAccessibility() }
        findViewById<Button>(R.id.privacy).setOnClickListener { showPrivacyPolicy() }

        findViewById<Switch>(R.id.switchInstagram).apply {
            isChecked = Prefs.instagram(this@MainActivity)
            setOnCheckedChangeListener { _, v -> Prefs.setInstagram(this@MainActivity, v) }
        }
        findViewById<Switch>(R.id.switchYoutube).apply {
            isChecked = Prefs.youtube(this@MainActivity)
            setOnCheckedChangeListener { _, v -> Prefs.setYoutube(this@MainActivity, v) }
        }

        findViewById<Switch>(R.id.switchTiktok).apply {
            isChecked = Prefs.tiktok(this@MainActivity)
            setOnCheckedChangeListener { _, v -> Prefs.setTiktok(this@MainActivity, v) }
        }

        findViewById<EditText>(R.id.limitInput).apply {
            setText(Prefs.limitMinutes(this@MainActivity).toString())
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    Prefs.setLimitMinutes(this@MainActivity, s?.toString()?.toIntOrNull() ?: 0)
                    refresh()
                }
            })
        }
    }

    override fun onResume() {
        super.onResume()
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
        if (isServiceEnabled()) {
            status.setText(R.string.status_on)
            status.setBackgroundColor(Color.parseColor("#E8F5E9"))
        } else {
            status.setText(R.string.status_off)
            status.setBackgroundColor(Color.parseColor("#FFEBEE"))
        }
        val limit = Prefs.limitMinutes(this)
        usage.text = if (limit > 0) {
            getString(R.string.usage_limit, (Prefs.usedToday(this) / 60_000).toInt(), limit)
        } else {
            getString(R.string.usage_blocked)
        }
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = ComponentName(this, BlockerService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }
}
