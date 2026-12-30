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
class LanguageScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun switchesLanguageAndMirrorsLayout() {
        compose.waitUntil(15000) { compose.onAllNodesWithTag("increment").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("language").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(10000) { compose.onAllNodesWithText("English").fetchSemanticsNodes().isNotEmpty() }
        val english = compose.onNodeWithText("English")
        val arabic = compose.onNodeWithText("العربية")
        val selected = compose.onNode(isSelected()).fetchSemanticsNode().id
        val original = if (english.fetchSemanticsNode().id == selected) english else arabic
        try {
            english.performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("App language").fetchSemanticsNodes().isNotEmpty() }
            english.assertIsSelected()
            arabic.assertIsNotSelected()
            compose.onNodeWithText("Thakkir").assertIsDisplayed()
            val left = headingCenter("App language")
            savePreview("en")

            arabic.performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("لغة التطبيق").fetchSemanticsNodes().isNotEmpty() }
            arabic.assertIsSelected()
            english.assertIsNotSelected()
            compose.onNodeWithText("ذَكِّرْ").assertIsDisplayed()
            val right = headingCenter("لغة التطبيق")
            val center = compose.onRoot().fetchSemanticsNode().boundsInRoot.center.x
            assertTrue("Heading should move to the opposite edge", left < center && right > center)
            savePreview("ar")

            compose.activityRule.scenario.recreate()
            compose.onNodeWithText("لغة التطبيق").assertIsDisplayed()
            arabic.assertIsSelected()
        } finally {
            original.performSemanticsAction(SemanticsActions.OnClick)
            compose.waitUntil(10000) { original.fetchSemanticsNode().id == compose.onNode(isSelected()).fetchSemanticsNode().id }
            compose.onNodeWithTag("done").performClick()
        }
    }

    private fun headingCenter(text: String) =
        compose.onNodeWithText(text).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.center.x

    // Opt-in capture of this activity's Compose content only, never the full display.
    private fun savePreview(language: String) {
        if (InstrumentationRegistry.getArguments().getString("capture") != "true") return
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.cacheDir, "language-$language.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
