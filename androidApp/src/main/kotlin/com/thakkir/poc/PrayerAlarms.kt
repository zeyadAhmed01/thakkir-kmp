package com.thakkir.poc

import android.app.*
import android.content.*
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import com.thakkir.shared.*
import com.thakkir.shared.data.CounterState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.time.Clock

class PrayerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> Unit
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> Unit
            "com.thakkir.poc.PRAYER" -> if (!intent.hasExtra("id") || !intent.hasExtra("due")) return
            else -> return
        }
        val pending = goAsync()
        val app = context.applicationContext as ThakkirApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val state = withTimeoutOrNull(7000) {
                    app.counter.state.first { it !is CounterState.Loading }
                }
                if (state is CounterState.Ready) {
                    val prefs = state.preferences
                    app.prayers.reconcile(prefs.practice.place, prefs.language.rtl, intent)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

// OS-level consent and pending deliveries stay on this installation, outside backups.
internal class PrayerAlarms(private val app: Application) {
    private val prefs = app.getSharedPreferences("prayer_alerts", Context.MODE_PRIVATE)
    private val manager = requireNotNull(app.getSystemService(AlarmManager::class.java))
    private val notices = requireNotNull(app.getSystemService(NotificationManager::class.java))
    // Android can batch inexact alarms. While this process is alive, dispatch the same
    // PendingIntent at the target time. The persisted token makes late OS delivery harmless.
    private val timer = android.os.Handler(android.os.Looper.getMainLooper())
    private val callbacks = mutableMapOf<Int, Runnable>()
    private val quiet = "prayer_quiet"
    private val sound = "prayer_adhan"
    val exact get() = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()
    val allowed get() = notices.areNotificationsEnabled()
    val failed = MutableStateFlow(false)
    val config = MutableStateFlow(Alerts(
        Prayer.entries.filter { prefs.getBoolean(it.name, false) }.toSet(),
        prefs.getBoolean("adhan", false), prefs.getInt("lead", 0), prefs.getBoolean("iqamah", false),
    ))

    @Synchronized
    fun save(next: Alerts) {
        val editor = prefs.edit()
        Prayer.entries.forEach { editor.putBoolean(it.name, it in next.enabled) }
        editor.putBoolean("adhan", next.adhan).putInt("lead", next.lead)
            .putBoolean("iqamah", next.iqamah).apply()
        config.value = next
    }

    private fun channel(adhan: Boolean): String {
        val id = if (adhan) sound else quiet
        if (notices.getNotificationChannel(id) == null) {
            val channel = NotificationChannel(id, if (adhan) "Adhan · الأذان" else "Prayer · الصلاة",
                if (adhan) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_LOW)
            channel.setSound(if (adhan) Uri.parse("android.resource://${app.packageName}/raw/adhan") else null,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            notices.createNotificationChannel(channel)
        }
        return id
    }

    private fun intent(id: Int, due: Long) = Intent(app, PrayerReceiver::class.java)
        .setAction("com.thakkir.poc.PRAYER").putExtra("id", id).putExtra("due", due)

    private fun cancel(id: Int) {
        callbacks.remove(id)?.let { timer.removeCallbacks(it) }
        PendingIntent.getBroadcast(app, id, intent(id, 0), PendingIntent.FLAG_NO_CREATE or
            PendingIntent.FLAG_IMMUTABLE)?.let { manager.cancel(it); it.cancel() }
        prefs.edit().remove("due$id").apply()
    }

    @Synchronized
    internal fun schedule(event: Event) {
        val due = event.at.toEpochMilliseconds()
        val id = event.id
        val job = PendingIntent.getBroadcast(app, id, intent(id, due),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_CANCEL_CURRENT)
        if (exact) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, job)
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, job)
        prefs.edit().putLong("due$id", due).apply()
        callbacks.remove(id)?.let { timer.removeCallbacks(it) }
        if (!exact) {
            val task = Runnable {
                try {
                    job.send()
                } catch (_: PendingIntent.CanceledException) {
                    // A configuration change or alarm delivery superseded this token.
                }
            }
            callbacks[id] = task
            timer.postDelayed(task, (due - System.currentTimeMillis()).coerceAtLeast(0))
        }
    }

    @Synchronized
    fun reconcile(place: Place, ar: Boolean, delivery: Intent? = null) {
        val config = config.value
        val now = Clock.System.now()
        val id = delivery?.getIntExtra("id", -1) ?: -1
        val due = delivery?.getLongExtra("due", 0) ?: 0L
        val ids = 100..114
        try {
            failed.value = false
            if (id in ids) {
                if (due == 0L || prefs.getLong("due$id", 0) != due) return
                prefs.edit().remove("due$id").apply()
                val prayer = Prayer.entries[(id - 100) / 3]
                val signal = Signal.entries[(id - 100) % 3]
                val valid = when (signal) {
                    Signal.Before -> config.lead > 0
                    Signal.Iqamah -> config.iqamah
                    Signal.PrayerTime -> true
                }
                if (allowed && valid && prayer in config.enabled && now.toEpochMilliseconds() - due in 0..600_000L) {
                    notify(prayer, signal, ar, id)
                }
            }
            val events = if (allowed) plan(now, place, config) else emptyList()
            val wanted = events.map { it.id }.toSet()
            ids.filter { it !in wanted && prefs.contains("due$it") }.forEach(::cancel)
            if (events.isEmpty()) return
            val channelId = channel(config.adhan)
            failed.value = notices.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE
            events.forEach { event ->
                // Do not replace an unrelated pending event while Android is dispatching its broadcast.
                if (id !in ids || event.id == id || !prefs.contains("due${event.id}")) schedule(event)
            }
        } catch (_: Exception) {
            failed.value = true
            ids.filter { prefs.contains("due$it") }.forEach { runCatching { cancel(it) } }
        }
    }

    private fun notify(prayer: Prayer, signal: Signal, ar: Boolean, id: Int) {
        val label = if (ar) prayer.arabic else prayer.english
        val message = when (signal) {
            Signal.Before -> if (ar) "اقترب وقت $label" else "$label is approaching"
            Signal.PrayerTime -> if (ar) "حان وقت $label" else "Time for $label"
            Signal.Iqamah -> if (ar) "تذكير بإقامة $label" else "$label · Iqamah reminder"
        }
        val open = PendingIntent.getActivity(app, 201, Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val channel = channel(config.value.adhan && signal == Signal.PrayerTime)
        val note = Notification.Builder(app, channel).setContentTitle(message).setContentText("Thakkir · ذكّر")
            .setVisibility(Notification.VISIBILITY_PRIVATE).setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setAutoCancel(true).setTimeoutAfter(600_000).setContentIntent(open).build()
        notices.notify(1000 + id, note)
    }
}
