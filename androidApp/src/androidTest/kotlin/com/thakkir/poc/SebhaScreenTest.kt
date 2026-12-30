package com.thakkir.poc

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.thakkir.shared.AppLanguage
import com.thakkir.shared.ThakkirApp
import com.thakkir.shared.data.CounterState
import com.thakkir.shared.data.createSebhaCounter
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SebhaScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun tapsSwitchLanguageCancelAndConfirmReset() {
        val app = compose.activity.applicationContext
        val name = "ui-${UUID.randomUUID()}.db"
        val store = createSebhaCounter(app, name)
        fun expect(total: Long, label: String) {
            compose.waitUntil(15000) { store.state.value == CounterState.Ready(total) }
            compose.onNodeWithTag("count", useUnmergedTree = true).assertTextEquals(label)
        }
        try {
            // Render the real shared screen with a disposable database and language preference.
            compose.runOnUiThread {
                compose.activity.setContent {
                    var language by remember { mutableStateOf(AppLanguage.English) }
                    var open by remember { mutableStateOf(false) }
                    ThakkirApp(language, store, open, { open = it }) { language = it }
                }
            }
            expect(0, "0")
            val reset = compose.onNodeWithTag("reset")
            reset.assertIsNotEnabled()
            val dial = compose.onNodeWithTag("increment")
            dial.performClick()
            expect(1, "1")
            dial.performTouchInput { repeat(16) { click() } }
            expect(17, "17")
            savePreview("en")

            compose.onNodeWithTag("language").performClick()
            compose.onNodeWithText("العربية").performClick()
            compose.onNodeWithTag("done").performClick()
            expect(17, "١٧")
            savePreview("ar")

            reset.performScrollTo().performClick()
            compose.onNodeWithTag("cancel").performClick()
            expect(17, "١٧")
            reset.performClick()
            compose.onNodeWithTag("confirm").performClick()
            expect(0, "٠")
            reset.assertIsNotEnabled()
        } finally {
            runBlocking { store.close() }
            app.deleteDatabase(name)
            app.getDatabasePath("$name.lck").delete()
        }
    }

    private fun savePreview(language: String) {
        if (InstrumentationRegistry.getArguments().getString("capture") != "true") return
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.cacheDir, "sebha-$language.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
