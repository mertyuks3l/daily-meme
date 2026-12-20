package com.dailymeme.app

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

/** Invisible screen opened from the notification: hands the meme to WhatsApp and closes. */
class SendActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        val id = intent.getStringExtra(EXTRA_MEME_ID) ?: prefs.currentMemeId
        val meme = id?.let { MemeFolder.find(this, prefs, it) }
        if (meme == null) {
            Toast.makeText(this, "That meme isn't in the folder anymore", Toast.LENGTH_LONG).show()
        } else if (WhatsApp.share(this, meme, prefs.phone)) {
            prefs.markSent(meme.id)
            prefs.currentMemeId = null
            Notifier.cancel(this)
        }
        finish()
    }

    companion object {
        const val EXTRA_MEME_ID = "meme_id"
    }
}
