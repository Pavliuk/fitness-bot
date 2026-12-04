package com.scrollstop.app

import android.app.Activity
import android.os.Bundle

/** Full-screen preview of the breathing pause ("Try it" on the main screen). */
class PausePreviewActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            PauseScreen.create(
                this, getString(R.string.target_reels),
                onClose = { finish() },
                onContinue = { finish() },
            )
        )
    }
}
