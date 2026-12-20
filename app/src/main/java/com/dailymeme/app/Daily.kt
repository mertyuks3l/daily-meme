package com.dailymeme.app

import android.content.Context

object Daily {

    /** Picks a meme and shows the "today's meme" notification (or explains why it can't). */
    fun showMemeNotification(context: Context, pickDifferent: Boolean = false) {
        val prefs = Prefs(context)
        val exclude = if (pickDifferent) prefs.currentMemeId else null
        when (val pick = MemeFolder.pickRandom(context, prefs, exclude)) {
            is Pick.Found -> {
                prefs.currentMemeId = pick.meme.id
                Notifier.showMeme(context, pick.meme, pick.unsentLeft, prefs.friendName)
            }
            Pick.AllSent -> Notifier.showMessage(
                context,
                "You've sent every meme 🎉",
                "Add new memes to the folder, or reset the sent history in Daily Meme.",
            )
            Pick.EmptyFolder -> Notifier.showMessage(
                context,
                "No memes found",
                "The meme folder has no pictures or videos in it.",
            )
            Pick.NoFolder -> Notifier.showMessage(
                context,
                "Choose your meme folder",
                "Daily Meme can't open the meme folder. Open the app and choose it again.",
            )
        }
    }
}
