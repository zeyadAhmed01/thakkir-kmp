package com.thakkir.poc

import android.Manifest
import android.media.MediaPlayer
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import com.thakkir.shared.ReminderAction
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import android.content.res.Configuration
import androidx.compose.runtime.SideEffect
import com.thakkir.shared.*
import com.thakkir.shared.data.CounterState
import com.thakkir.shared.data.Theme

class MainActivity : ComponentActivity() {
    private val app get() = application as ThakkirApplication
    private val reminder get() = app.reminder
    private var foreground by mutableStateOf(false)
    private var exact by mutableStateOf(false)
    private var player by mutableStateOf<MediaPlayer?>(null)
    private fun stopAudio() {
        player?.release()
        player = null
    }

    private fun preview() {
        if (player != null) return stopAudio()
        player = MediaPlayer.create(this, R.raw.adhan)?.apply {
            setOnCompletionListener { stopAudio() }
            setOnErrorListener { _, _, _ -> stopAudio(); true }
            start()
        }
    }

    override fun onPause() {
        foreground = false
        stopAudio()
        super.onPause()
    }

    private var allowed by mutableStateOf(false)
    private val create = registerForActivityResult(StartActivityForResult()) {
        app.backups.document(if (it.resultCode == RESULT_OK) it.data?.data else null, true)
    }
    private val open = registerForActivityResult(StartActivityForResult()) {
        app.backups.document(if (it.resultCode == RESULT_OK) it.data?.data else null, false)
    }

    private fun backup(action: BackupAction) {
        try {
            when (action) {
                BackupAction.Export -> create.launch(documentIntent(true))
                BackupAction.Import -> open.launch(documentIntent(false))
                BackupAction.Undo -> app.backups.undo()
                BackupAction.Cancel -> app.backups.cancel()
                BackupAction.Apply -> app.backups.confirm()
            }
        } catch (_: android.content.ActivityNotFoundException) {
            app.backups.failed()
        }
    }
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        this.allowed = reminder.permitted()
        if (allowed) reminder.change(ReminderAction.Send) else reminder.denied()
    }

    private fun handleReminder(action: ReminderAction) {
        when {
            action == ReminderAction.Settings -> startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
            action == ReminderAction.Send && !reminder.permitted() && Build.VERSION.SDK_INT >= 33 ->
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> reminder.change(action)
        }
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        exact = app.prayers.exact
        reminder.reconcile()
        allowed = reminder.permitted()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(0),
            navigationBarStyle = SystemBarStyle.light(0, 0),
        )
        val counter = app.counter
        setContent {
            val state by counter.state.collectAsState()
            val saved = (state as? CounterState.Ready)?.preferences
            var destination by rememberSaveable { mutableStateOf(if (intent.getBooleanExtra("planner", false)) Destination.More else Destination.Sebha) }
            val needsLibrary = destination == Destination.Quran || destination == Destination.Adhkar ||
                destination == Destination.More
            val library by produceState<Library>(Library.Loading, needsLibrary) {
                if (needsLibrary && value !is Library.Loaded) {
                    value = withContext(Dispatchers.IO) { runCatching { app.quran }.getOrElse { Library.Error } }
                }
            }
            val location = saved?.practice?.place
            val alerts by app.prayers.config.collectAsState()
            val failed by app.prayers.failed.collectAsState()
            var compass by remember { mutableStateOf(false) }
            var heading by remember { mutableStateOf<Float?>(null) }
            if (location != null && foreground && compass) DisposableEffect(location) {
                val sensor = Compass(this@MainActivity, location) { heading = it }
                sensor.start()
                onDispose { sensor.close() }
            }
            LaunchedEffect(location, alerts, foreground, saved?.language) {
                if (location != null && foreground) withContext(Dispatchers.IO) {
                    app.prayers.reconcile(location, saved.language.rtl)
                }
            }
            val enabled by app.planner.enabled.collectAsState()
            val plannerFailed by app.planner.failed.collectAsState()
            val scheduleData = remember(saved?.practice) { saved?.practice?.reminderData() }
            LaunchedEffect(scheduleData, enabled, foreground, saved?.language) {
                if (scheduleData != null && saved != null) withContext(Dispatchers.IO) {
                    app.planner.reconcile(scheduleData, saved.language.rtl)
                }
            }
            val planner = PlannerDevice(::lunarDate, enabled, app.planner::save,
                loadBooks = { withContext(Dispatchers.IO) { runCatching { app.books }.getOrNull() } },
                share = { content ->
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, content)
                    }
                    startActivity(Intent.createChooser(send, null))
                }, copyText = { content ->
                    getSystemService(android.content.ClipboardManager::class.java)
                        ?.setPrimaryClip(android.content.ClipData.newPlainText("Thakkir", content))
                }, failed = plannerFailed)
            val device = Device(library, alerts, app.prayers::save, exact, requestExact = {
                if (Build.VERSION.SDK_INT >= 31) runCatching {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:$packageName")))
                }.onFailure { handleReminder(ReminderAction.Settings) }
            }, heading = heading, compass = { compass = it }, playing = player != null, preview = ::preview, failed = failed,
                planner = planner, version = "\u2066${BuildConfig.VERSION_NAME} · ${BuildConfig.APPLICATION_ID}\u2069",
                notice = { name ->
                    withContext(Dispatchers.IO) {
                        try {
                            assets.open("licenses/$name.txt").bufferedReader().use { it.readText() }
                        } catch (_: java.io.IOException) { null }
                    }
                })
            val language = saved?.language ?: app.initial
            var picking by rememberSaveable { mutableStateOf(false) }
            val reminderState by reminder.state.collectAsState()
            val transfer by app.backups.state.collectAsState()
            BackHandler(enabled = picking || destination != Destination.Sebha) {
                if (picking) picking = false else destination = Destination.Sebha
            }
            val dark = when (saved?.theme) {
                Theme.Dark -> true
                Theme.Light -> false
                else -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            }
            SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                    .isAppearanceLightNavigationBars = !dark
            }
            ThakkirApp(
                language, counter, picking, { picking = it }, destination, { destination = it },
                reminderState, ::handleReminder, allowed, transfer, ::backup, device, counter::language,
            )
        }
    }
}
