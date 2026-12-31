package com.thakkir.poc

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.thakkir.shared.*
import com.thakkir.shared.data.Theme
import androidx.compose.ui.semantics.SemanticsActions
import com.thakkir.shared.data.CounterState
import com.thakkir.shared.data.createSebhaCounter
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SettingsTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun navigationSurvivesRotationAndBack() {
        compose.onNodeWithTag("settingsTab").performClick()
        compose.onNodeWithTag("settingsTab").assertIsSelected()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("settingsTab").assertIsSelected()
        compose.onNodeWithTag("notificationSettings").performScrollTo().assertHasClickAction()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("navSebha").assertIsSelected()
    }

    @Test
    fun themeScaleAndReview() {
        val app = compose.activity.applicationContext
        val name = "appearance-${UUID.randomUUID()}.db"
        val store = createSebhaCounter(app, name)
        fun tap(tag: String) = compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        try {
            compose.waitUntil(15000) { store.state.value is CounterState.Ready }
            val allowed = (app as ThakkirApplication).reminder.permitted()
            compose.runOnUiThread {
                compose.activity.setContent {
                    val current by store.state.collectAsState()
                    val prefs = (current as CounterState.Ready).preferences
                    var route by remember { mutableStateOf(Destination.Settings) }
                    var transfer by remember { mutableStateOf<Transfer>(Transfer.Idle) }
                    ThakkirApp(prefs.language, store, false, {}, route, { route = it },
                        notificationsAllowed = allowed, transfer = transfer, onBackup = { action ->
                            transfer = if (action == BackupAction.Import) Transfer.Preview(
                                com.thakkir.shared.data.reviewBackup(
                                    """{"sebhaProgress":{"3":128},"theme":"dark"}""", store.snapshot(),
                                )
                            ) else Transfer.Idle
                        }, onLanguageChange = store::language)
                }
            }
            tap("themeLight")
            compose.waitUntil(10000) { store.snapshot().preferences.theme == Theme.Light }
            compose.onNodeWithTag("themeLight").assertIsSelected()
            savePreview("en")
            store.language(AppLanguage.Arabic)
            tap("themeDark")
            compose.waitUntil(10000) { store.snapshot().preferences.theme == Theme.Dark }
            compose.onNodeWithTag("themeDark").assertIsSelected()
            savePreview("ar")
            tap("largeText")
            compose.waitUntil(10000) { store.snapshot().preferences.largeText }
            compose.onNodeWithTag("largeText").assertIsOn()
            compose.onNodeWithTag("import").performScrollTo().performClick()
            compose.onNodeWithTag("review").assertIsDisplayed()
            tap("cancelBackup")
            compose.onNodeWithTag("review").assertDoesNotExist()
            tap("prayers")
            compose.waitUntil(10000) { compose.onNodeWithTag("city").isDisplayed() }
            compose.onNodeWithTag("city").assertIsDisplayed()
            savePreview("prayers-large")
            tap("navSebha")
            compose.onNodeWithTag("increment").assertIsDisplayed()
            savePreview("sebha-large")
        } finally {
            runBlocking { store.close() }
            app.deleteDatabase(name)
            app.getDatabasePath("$name.lck").delete()
        }
    }

    private fun savePreview(language: String) {
        if (InstrumentationRegistry.getArguments().getString("capture") != "true") return
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.cacheDir, "settings-$language.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
