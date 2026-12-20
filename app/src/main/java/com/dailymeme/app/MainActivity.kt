package com.dailymeme.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.DynamicColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.util.Calendar
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs
    private lateinit var root: View
    private lateinit var statusTitle: TextView
    private lateinit var statusText: TextView
    private lateinit var folderText: TextView
    private lateinit var chooseFolder: MaterialButton
    private lateinit var timeButton: TextView
    private lateinit var enabled: MaterialSwitch
    private lateinit var exactBox: View

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this) // wallpaper colors on Android 12+
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        root = findViewById(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.updatePadding(top = bars.top, bottom = bars.bottom, left = bars.left, right = bars.right)
            insets
        }

        statusTitle = findViewById(R.id.statusTitle)
        statusText = findViewById(R.id.statusText)
        folderText = findViewById(R.id.folderText)
        chooseFolder = findViewById(R.id.chooseFolder)
        timeButton = findViewById(R.id.timeButton)
        enabled = findViewById(R.id.enabled)
        exactBox = findViewById(R.id.exactBox)

        findViewById<TextInputEditText>(R.id.friendName).apply {
            setText(prefs.friendName)
            doAfterTextChanged { prefs.friendName = it.toString() }
        }
        findViewById<TextInputEditText>(R.id.phone).apply {
            setText(prefs.phone)
            doAfterTextChanged { prefs.phone = it.toString() }
        }

        val pickFolder = View.OnClickListener {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_FOLDER)
        }
        chooseFolder.setOnClickListener(pickFolder)
        findViewById<View>(R.id.folderCard).setOnClickListener(pickFolder)

        timeButton.setOnClickListener { pickTime() }
        findViewById<View>(R.id.allowExact).setOnClickListener {
            if (Build.VERSION.SDK_INT >= 31) {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")),
                )
            }
        }
        findViewById<View>(R.id.sendNow).setOnClickListener { sendNow() }
        findViewById<View>(R.id.showNotification).setOnClickListener { showNotificationNow() }
        findViewById<View>(R.id.resetHistory).setOnClickListener { confirmReset() }

        askNotificationPermission()
    }

    override fun onResume() {
        super.onResume()
        Scheduler.schedule(this) // picks up "exact alarm" permission changes
        refresh()
    }

    private fun refresh() {
        val folder = prefs.folderUri
        folderText.text = folder?.let { MemeFolder.displayName(it) } ?: "Not chosen yet"
        chooseFolder.setText(if (folder == null) R.string.choose_folder else R.string.change_folder)
        findViewById<View>(R.id.sendNow).visibility = if (folder == null) View.GONE else View.VISIBLE

        timeButton.text = formatTime(prefs.hour, prefs.minute)
        timeButton.alpha = if (prefs.enabled) 1f else 0.5f

        enabled.setOnCheckedChangeListener(null)
        enabled.isChecked = prefs.enabled
        enabled.setOnCheckedChangeListener { _, on ->
            if (on && prefs.folderUri == null) {
                snack("Choose the meme folder first")
                enabled.isChecked = false
                return@setOnCheckedChangeListener
            }
            prefs.enabled = on
            if (on) askNotificationPermission()
            Scheduler.schedule(this)
            refresh()
        }
        exactBox.visibility =
            if (prefs.enabled && !Scheduler.canScheduleExact(this)) View.VISIBLE else View.GONE

        statusTitle.text = when {
            folder == null -> "Pick a meme folder"
            !prefs.enabled -> "Paused"
            else -> formatNext(Scheduler.nextTriggerMillis(this))
        }
        statusText.text = if (folder == null) "Then choose who gets them and when." else "Counting memes…"
        if (folder != null) {
            thread {
                val all = MemeFolder.listOrNull(this, prefs)
                val sent = prefs.sentIds
                val text = when {
                    all == null -> "⚠️ Can't open the folder anymore. Please choose it again."
                    all.isEmpty() -> "No pictures or videos in the folder yet."
                    else -> {
                        val left = all.count { it.id !in sent }
                        "${all.size} memes · $left not sent yet"
                    }
                }
                runOnUiThread { statusText.text = text }
            }
        }
    }

    private fun pickTime() {
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(if (DateFormat.is24HourFormat(this)) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H)
            .setHour(prefs.hour)
            .setMinute(prefs.minute)
            .setTitleText("Daily reminder time")
            .build()
        picker.addOnPositiveButtonClickListener {
            prefs.hour = picker.hour
            prefs.minute = picker.minute
            Scheduler.schedule(this)
            refresh()
        }
        picker.show(supportFragmentManager, "time")
    }

    private fun sendNow() {
        thread {
            val pick = MemeFolder.pickRandom(this, prefs)
            runOnUiThread {
                when (pick) {
                    is Pick.Found -> {
                        prefs.currentMemeId = pick.meme.id
                        startActivity(
                            Intent(this, SendActivity::class.java)
                                .putExtra(SendActivity.EXTRA_MEME_ID, pick.meme.id),
                        )
                    }
                    Pick.NoFolder -> snack("Choose the meme folder first")
                    Pick.EmptyFolder -> snack("No pictures or videos in the folder")
                    Pick.AllSent -> snack("Every meme was already sent. Add more or reset the history.")
                }
            }
        }
    }

    private fun showNotificationNow() {
        if (!Notifier.canNotify(this)) {
            snack("Notifications are turned off for Daily Meme")
            askNotificationPermission()
            return
        }
        thread {
            Daily.showMemeNotification(this)
            runOnUiThread { snack("Done! Pull down your notifications.") }
        }
    }

    private fun confirmReset() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Reset sent history?")
            .setMessage("Memes you already sent can be picked again.")
            .setPositiveButton("Reset") { _, _ ->
                prefs.sentIds = emptySet()
                refresh()
                snack("History cleared")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    @Deprecated("Platform Activity API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_FOLDER || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        // Release access to the old folder, keep access to the new one after reboots.
        prefs.folderUri?.let { old ->
            if (old != uri) {
                try {
                    contentResolver.releasePersistableUriPermission(old, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {
                }
            }
        }
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        prefs.folderUri = uri
        refresh()
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFICATIONS)
        }
    }

    private fun snack(text: String) = Snackbar.make(root, text, Snackbar.LENGTH_LONG).show()

    private fun formatTime(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return DateFormat.getTimeFormat(this).format(cal.time)
    }

    private fun formatNext(millis: Long): String {
        val time = DateFormat.getTimeFormat(this).format(millis)
        val day = if (DateUtils.isToday(millis)) "Today" else "Tomorrow"
        return "$day at $time"
    }

    companion object {
        private const val REQ_FOLDER = 1
        private const val REQ_NOTIFICATIONS = 2
    }
}
