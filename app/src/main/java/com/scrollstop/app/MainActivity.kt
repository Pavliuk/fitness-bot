package com.scrollstop.app

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var usage: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        status = findViewById(R.id.status)
        usage = findViewById(R.id.usage)

        findViewById<Button>(R.id.openSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Switch>(R.id.switchInstagram).apply {
            isChecked = Prefs.instagram(this@MainActivity)
            setOnCheckedChangeListener { _, v -> Prefs.setInstagram(this@MainActivity, v) }
        }
        findViewById<Switch>(R.id.switchYoutube).apply {
            isChecked = Prefs.youtube(this@MainActivity)
            setOnCheckedChangeListener { _, v -> Prefs.setYoutube(this@MainActivity, v) }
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

    private fun refresh() {
        if (isServiceEnabled()) {
            status.text = "✅ Служба увімкнена"
            status.setBackgroundColor(Color.parseColor("#E8F5E9"))
        } else {
            status.text = "⚠️ Служба вимкнена. Натисніть кнопку нижче, знайдіть ScrollStop і увімкніть."
            status.setBackgroundColor(Color.parseColor("#FFEBEE"))
        }
        val limit = Prefs.limitMinutes(this)
        val usedMin = Prefs.usedToday(this) / 60_000
        usage.text = if (limit > 0) "Сьогодні використано: $usedMin з $limit хв" else "Режим: повна заборона"
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = ComponentName(this, BlockerService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }
}
