package com.dailymeme.app

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

object WhatsApp {
    private val PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    fun installedPackage(context: Context): String? = PACKAGES.firstOrNull {
        try {
            context.packageManager.getPackageInfo(it, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    /** "+90 555 123 45 67" -> "905551234567" */
    fun normalizeNumber(phone: String): String = phone.filter(Char::isDigit).removePrefix("00")

    /**
     * Opens WhatsApp with [meme] attached. With a phone number it goes straight to that chat;
     * without one (or if WhatsApp ignores it) WhatsApp shows its chat picker.
     */
    fun share(activity: Activity, meme: Meme, phone: String): Boolean {
        val pkg = installedPackage(activity)
        if (pkg == null) {
            Toast.makeText(activity, "WhatsApp isn't installed", Toast.LENGTH_LONG).show()
            return false
        }
        val file = try {
            copyToCache(activity, meme)
        } catch (e: Exception) {
            Toast.makeText(activity, "Couldn't read the meme file", Toast.LENGTH_LONG).show()
            return false
        }
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", file)
        val number = normalizeNumber(phone)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = meme.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("meme", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setPackage(pkg)
            if (number.isNotEmpty()) putExtra("jid", "$number@s.whatsapp.net")
        }
        return try {
            activity.startActivity(intent)
            true
        } catch (e: Exception) {
            Toast.makeText(activity, "Couldn't open WhatsApp", Toast.LENGTH_LONG).show()
            false
        }
    }

    /** WhatsApp is happier with a plain file from us than with a storage-folder link. */
    private fun copyToCache(context: Context, meme: Meme): File {
        val dir = File(context.cacheDir, "share")
        dir.deleteRecursively()
        dir.mkdirs()
        var name = meme.name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifEmpty { "meme" }
        if (!name.contains('.')) {
            MimeTypeMap.getSingleton().getExtensionFromMimeType(meme.mime)?.let { name += ".$it" }
        }
        val out = File(dir, name)
        context.contentResolver.openInputStream(meme.uri)!!.use { input ->
            out.outputStream().use { input.copyTo(it) }
        }
        return out
    }
}
