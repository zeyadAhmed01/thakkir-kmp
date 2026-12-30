package com.thakkir.poc

import android.Manifest
import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.thakkir.shared.data.CounterState
import com.thakkir.shared.ReminderAction
import com.thakkir.shared.ReminderState
import com.thakkir.shared.ReminderStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class TestReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        (context.applicationContext as ThakkirApplication).reminder.deliver(intent.getLongExtra("due", 0))
    }
}

// Main thread only. One stable alarm identity replaces earlier requests.
// The foreground timer avoids waiting for inexact alarm batching while testing.
internal class TestReminder(private val app: Application) {
    private val prefs = app.getSharedPreferences("test_reminder", Context.MODE_PRIVATE)
    private val alarms = requireNotNull(app.getSystemService(AlarmManager::class.java))
    private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
    private val timer = Handler(Looper.getMainLooper())
    private val channel = "thakkir_local_test"
    private val notificationId = 101
    private var due = prefs.getLong("due", 0)
    private val model = MutableStateFlow(ReminderState(
        seconds = prefs.getInt("delay", 10),
        status = when {
            prefs.getBoolean("muted", false) -> ReminderStatus.Muted
            due != 0L -> ReminderStatus.Pending
            else -> ReminderStatus.Idle
        },
    ))
    val state = model.asStateFlow()

    private fun alarm(at: Long) = PendingIntent.getBroadcast(
        app, 0, Intent(app, TestReminderReceiver::class.java).putExtra("due", at),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun permitted(): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(channel)?.importance != NotificationManager.IMPORTANCE_NONE

    private fun clear(status: ReminderStatus) {
        timer.removeCallbacksAndMessages(null)
        if (due != 0L) alarms.cancel(alarm(due))
        due = 0
        prefs.edit().remove("due").putBoolean("muted", status == ReminderStatus.Muted).apply()
        model.value = model.value.copy(status = status)
    }

    fun denied() = clear(ReminderStatus.Blocked)

    fun reconcile() {
        when {
            due != 0L && !permitted() -> denied()
            due != 0L && System.currentTimeMillis() - due > 120000 -> clear(ReminderStatus.Failed)
            due != 0L -> armTimer(due)
            state.value.status == ReminderStatus.Blocked && permitted() -> clear(ReminderStatus.Idle)
        }
    }

    fun change(action: ReminderAction) {
        when (action) {
            ReminderAction.Mute -> {
                clear(ReminderStatus.Muted)
                notifications.cancel(notificationId)
            }
            ReminderAction.Unmute -> clear(ReminderStatus.Idle)
            ReminderAction.ShortDelay, ReminderAction.LongDelay -> {
                val seconds = if (action == ReminderAction.ShortDelay) 10 else 60
                if (seconds == state.value.seconds) return
                prefs.edit().putInt("delay", seconds).apply()
                model.value = model.value.copy(seconds = seconds)
                if (due != 0L) schedule()
            }
            ReminderAction.Send -> schedule()
            ReminderAction.Settings -> Unit
        }
    }

    private fun armTimer(at: Long) {
        timer.removeCallbacksAndMessages(null)
        timer.postDelayed({ deliver(at) }, (at - System.currentTimeMillis()).coerceAtLeast(0))
    }

    private fun schedule() {
        if (state.value.status == ReminderStatus.Muted) return
        if (!permitted()) return denied()
        notifications.createNotificationChannel(
            NotificationChannel(channel, "Thakkir • Test / اختبار", NotificationManager.IMPORTANCE_LOW)
        )
        clear(ReminderStatus.Idle)
        due = System.currentTimeMillis() + state.value.seconds * 1000L
        prefs.edit().putLong("due", due).apply()
        try {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, alarm(due))
            armTimer(due)
            model.value = state.value.copy(status = ReminderStatus.Pending)
        } catch (_: SecurityException) {
            clear(ReminderStatus.Failed)
        }
    }

    fun deliver(at: Long) {
        if (at == 0L || at != due || state.value.status != ReminderStatus.Pending) return
        if (!permitted()) return denied()
        if (System.currentTimeMillis() < at) return armTimer(at)
        if (System.currentTimeMillis() - at > 120000) return clear(ReminderStatus.Failed)
        val owner = app as ThakkirApplication
        val saved = (owner.counter.state.value as? CounterState.Ready)?.preferences
        val arabic = (saved?.language ?: owner.initial).rtl
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val message = Notification.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_reminder)
            .setContentTitle(if (arabic) "ذَكِّرْ • إشعار تجريبي" else "Thakkir • Test reminder")
            .setContentText(if (arabic) "هذا اختبار محلي فقط." else "This is a local test only.")
            .setContentIntent(open).setAutoCancel(true).setTimeoutAfter(60000).build()
        try {
            notifications.notify(notificationId, message)
            clear(ReminderStatus.Sent)
        } catch (_: SecurityException) {
            denied()
        }
    }
}
