package com.dailymeme.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Size
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object Notifier {
    private const val CHANNEL_ID = "daily_meme"
    private const val NOTIFICATION_ID = 1

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showMeme(context: Context, meme: Meme, unsentLeft: Int, friendName: String) {
        if (!canNotify(context)) return
        ensureChannel(context)

        val send = PendingIntent.getActivity(
            context,
            1,
            Intent(context, SendActivity::class.java)
                .putExtra(SendActivity.EXTRA_MEME_ID, meme.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val another = PendingIntent.getBroadcast(
            context,
            2,
            Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_ANOTHER),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val who = friendName.trim().ifEmpty { "your friend" }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Today's meme is ready 😄")
            .setContentText("Tap to send it to $who on WhatsApp")
            .setSubText(if (unsentLeft == 1) "last one left" else "$unsentLeft left")
            .setContentIntent(send)
            .setAutoCancel(true)
            .addAction(0, "Send", send)
            .addAction(0, "Another one", another)

        val preview = loadPreview(context, meme)
        if (preview != null) {
            builder.setLargeIcon(preview)
                .setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(preview)
                        .bigLargeIcon(null as Bitmap?),
                )
        }
        notify(context, builder)
    }

    fun showMessage(context: Context, title: String, text: String) {
        if (!canNotify(context)) return
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            3,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        notify(
            context,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true),
        )
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    @Suppress("MissingPermission") // checked in canNotify()
    private fun notify(context: Context, builder: NotificationCompat.Builder) {
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Daily meme", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "The daily reminder to send a meme" },
            )
        }
    }

    /** A small version of the meme for the notification (max ~1024px), or null. */
    private fun loadPreview(context: Context, meme: Meme): Bitmap? = try {
        val resolver = context.contentResolver
        if (meme.mime.startsWith("video/")) {
            if (Build.VERSION.SDK_INT >= 29) resolver.loadThumbnail(meme.uri, Size(768, 768), null) else null
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(meme.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            resolver.openInputStream(meme.uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    } catch (e: Exception) {
        null
    }
}
