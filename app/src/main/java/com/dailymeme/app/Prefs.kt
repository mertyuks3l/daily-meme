package com.dailymeme.app

import android.content.Context
import android.net.Uri
import androidx.core.content.edit

/** Everything the app remembers, stored in SharedPreferences. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("daily_meme", Context.MODE_PRIVATE)

    var folderUri: Uri?
        get() = sp.getString("folder", null)?.let(Uri::parse)
        set(v) = sp.edit { putString("folder", v?.toString()) }

    var phone: String
        get() = sp.getString("phone", "") ?: ""
        set(v) = sp.edit { putString("phone", v) }

    var friendName: String
        get() = sp.getString("friend_name", "") ?: ""
        set(v) = sp.edit { putString("friend_name", v) }

    var hour: Int
        get() = sp.getInt("hour", 10)
        set(v) = sp.edit { putInt("hour", v) }

    var minute: Int
        get() = sp.getInt("minute", 0)
        set(v) = sp.edit { putInt("minute", v) }

    var enabled: Boolean
        get() = sp.getBoolean("enabled", false)
        set(v) = sp.edit { putBoolean("enabled", v) }

    /** The meme shown in the current notification. */
    var currentMemeId: String?
        get() = sp.getString("current", null)
        set(v) = sp.edit(commit = true) { putString("current", v) }

    /** Document ids of memes that were already sent. */
    var sentIds: Set<String>
        get() = sp.getStringSet("sent", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit(commit = true) { putStringSet("sent", v) }

    fun markSent(id: String) {
        sentIds = sentIds + id
    }
}
