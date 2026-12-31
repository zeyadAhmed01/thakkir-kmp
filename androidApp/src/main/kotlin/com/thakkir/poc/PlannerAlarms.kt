package com.thakkir.poc

import android.app.*
import android.content.*
import com.thakkir.shared.*
import com.thakkir.shared.data.CounterState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.time.Clock
import kotlin.time.Instant

class PlannerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_MY_PACKAGE_REPLACED -> Unit
            // Existing immutable alarm PendingIntents have no action.
            null -> if (!intent.hasExtra("kind") || !intent.hasExtra("due")) return
            else -> return
        }
        val result = goAsync()
        val app = context.applicationContext as ThakkirApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val ready = withTimeoutOrNull(7000) {
                    app.counter.state.first { it !is CounterState.Loading }
                } as? CounterState.Ready ?: return@launch
                app.planner.reconcile(ready.preferences.practice, ready.preferences.language.rtl, intent)
            } finally {
                result.finish()
            }
        }
    }
}

internal class PlannerAlarms(private val app: Application) {
    private val prefs = app.getSharedPreferences("planner_alerts", Context.MODE_PRIVATE)
    private val manager = requireNotNull(app.getSystemService(AlarmManager::class.java))
    private val notifications = requireNotNull(app.getSystemService(NotificationManager::class.java))
    private val channel = "daily_plans"
    val enabled = MutableStateFlow(Prompt.entries.filter { prefs.getBoolean(it.name, false) }.toSet())
    val failed = MutableStateFlow(false)

    @Synchronized
    fun save(values: Set<Prompt>) {
        val edit = prefs.edit()
        Prompt.entries.forEach { edit.putBoolean(it.name, it in values) }
        edit.apply()
        enabled.value = values
    }

    private fun request(kind: Prompt) = 700 + kind.ordinal
    private fun alarm(kind: Prompt, due: Long, flags: Int) = PendingIntent.getBroadcast(app, request(kind),
        Intent(app, PlannerReceiver::class.java).putExtra("kind", kind.name).putExtra("due", due),
        flags or PendingIntent.FLAG_IMMUTABLE)

    private fun clear(kind: Prompt) {
        alarm(kind, 0, PendingIntent.FLAG_NO_CREATE)?.let { manager.cancel(it); it.cancel() }
        prefs.edit().remove("due$kind").apply()
    }

    internal fun schedule(notice: Notice) {
        val kind = notice.kind
        val due = notice.at.toEpochMilliseconds()
        val job = checkNotNull(alarm(kind, due, PendingIntent.FLAG_CANCEL_CURRENT))
        // Calendar and task reminders have no need for special exact-alarm access.
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, job)
        prefs.edit().putLong("due$kind", due).apply()
    }

    @Synchronized
    fun reconcile(practice: Practice, ar: Boolean, intent: Intent? = null) {
        val active = enabled.value
        val now = Clock.System.now()
        try {
            failed.value = false
            if (active.isEmpty() || !notifications.areNotificationsEnabled()) {
                Prompt.entries.filter { prefs.contains("due$it") }.forEach(::clear)
                return
            }
            val kind = Prompt.entries.find { it.name == intent?.getStringExtra("kind") }
            if (kind != null) {
                val due = intent?.getLongExtra("due", 0) ?: 0
                if (kind !in active || due <= 0 || due != prefs.getLong("due$kind", 0)) return
                clear(kind)
                val valid = now.toEpochMilliseconds() - due in 0L..3600000L &&
                    practice.nextNotices(Instant.fromEpochMilliseconds(due - 1), setOf(kind), ::lunarDate)
                        .singleOrNull()?.at?.toEpochMilliseconds() == due
                if (valid) post(kind, ar)
            }
            val next = practice.nextNotices(now, active, ::lunarDate).associateBy { it.kind }
            for (item in Prompt.entries) {
                if (kind != null && kind != item) continue
                val notice = next[item]
                if (notice == null) {
                    if (prefs.contains("due$item")) clear(item)
                } else schedule(notice)
            }
        } catch (_: Exception) {
            failed.value = true
            Prompt.entries.forEach { runCatching { clear(it) } }
        }
    }

    private fun post(kind: Prompt, ar: Boolean) {
        notifications.createNotificationChannel(NotificationChannel(channel,
            "Daily plans · الخطط", NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null) })
        val label = when (kind) {
            Prompt.Tasks -> if (ar) "راجع مهام اليوم" else "Review today’s tasks"
            Prompt.Events -> if (ar) "موعد في تقويمك" else "Calendar event"
            Prompt.Taraweeh -> if (ar) "تذكير بالتراويح" else "Taraweeh reminder"
            Prompt.Fasting -> if (ar) "تذكير بصيام الغد" else "Fasting reminder for tomorrow"
        }
        val open = PendingIntent.getActivity(app, request(kind),
            Intent(app, MainActivity::class.java).putExtra("planner", true), PendingIntent.FLAG_IMMUTABLE)
        notifications.notify(request(kind), Notification.Builder(app, channel)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(label)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true)
            .setContentIntent(open).setTimeoutAfter(3600000L).build())
    }
}
