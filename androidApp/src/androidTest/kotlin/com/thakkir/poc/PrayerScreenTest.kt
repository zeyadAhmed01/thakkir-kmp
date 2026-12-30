package com.thakkir.poc

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PrayerScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun switchesBetweenSebhaAndBothCairoLayouts() {
        compose.waitUntil(15000) { compose.onAllNodesWithTag("prayers").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("prayers").performSemanticsAction(SemanticsActions.OnClick)
        val language = compose.onNodeWithTag("language")
        val done = compose.onNodeWithTag("done")
        val english = compose.onNodeWithText("English")
        val arabic = compose.onNodeWithText("العربية")
        language.performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10000) { compose.onAllNodesWithText("English").fetchSemanticsNodes().isNotEmpty() }
        val original = if (english.fetchSemanticsNode().id == compose.onNode(isSelected()).fetchSemanticsNode().id)
            english else arabic
        try {
            english.performSemanticsAction(SemanticsActions.OnClick)
            compose.waitUntil(10000) { compose.onAllNodesWithText("App language").fetchSemanticsNodes().isNotEmpty() }
            done.performSemanticsAction(SemanticsActions.OnClick)
            compose.onNodeWithText("Cairo").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Isha").performScrollTo().assertIsDisplayed()
            assertNextPrayerVisible()
            compose.onNodeWithTag("city").performScrollTo()
            savePreview("en")
            language.performSemanticsAction(SemanticsActions.OnClick)
            arabic.performSemanticsAction(SemanticsActions.OnClick)
            compose.waitUntil(10000) { compose.onAllNodesWithText("لغة التطبيق").fetchSemanticsNodes().isNotEmpty() }
            done.performSemanticsAction(SemanticsActions.OnClick)
            compose.onNodeWithText("القاهرة").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("العشاء").performScrollTo().assertIsDisplayed()
            assertNextPrayerVisible()
            compose.onNodeWithTag("city").performScrollTo()
            savePreview("ar")
            compose.onNodeWithTag("reminderStatus").performScrollTo().assertIsDisplayed()
        } finally {
            if (compose.onAllNodesWithTag("language").fetchSemanticsNodes().isNotEmpty()) {
                language.performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
            }
            original.performSemanticsAction(SemanticsActions.OnClick)
            done.performSemanticsAction(SemanticsActions.OnClick)
        }
        compose.onNodeWithTag("navSebha").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("increment").performScrollTo().assertIsDisplayed()
    }

    private fun assertNextPrayerVisible() {
        val next = compose.onNodeWithTag("nextPrayer")
        next.performScrollTo()
        compose.waitUntil(10000) { next.isDisplayed() }
        next.assertIsDisplayed()
    }

    // Opt-in capture of this activity's Compose content only, never the full display.
    private fun savePreview(language: String) {
        if (InstrumentationRegistry.getArguments().getString("capture") != "true") return
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.cacheDir, "prayers-$language.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
