package com.thakkir.poc

import android.Manifest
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
            val language = saved?.language ?: app.initial
            var picking by rememberSaveable { mutableStateOf(false) }
            var destination by rememberSaveable { mutableStateOf(Destination.Sebha) }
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
                reminderState, ::handleReminder, allowed, transfer, ::backup, counter::language,
            )
        }
    }
}
