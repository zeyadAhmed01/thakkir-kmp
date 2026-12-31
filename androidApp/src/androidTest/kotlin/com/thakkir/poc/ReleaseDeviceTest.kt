package com.thakkir.poc

import android.graphics.Bitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ReleaseDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app get() = compose.activity.application as ThakkirApplication
    private val args get() = InstrumentationRegistry.getArguments()

    private fun present(tag: String) {
        compose.waitUntil(15000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tap(tag: String) {
        present(tag)
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun picture(tag: String, dialog: Boolean = false) {
        if (args.getString("capture") != "true") return
        if (dialog) compose.waitUntil(10000) { compose.onAllNodes(isDialog()).fetchSemanticsNodes().size == 1 }
        compose.waitForIdle()
        val root = if (dialog) compose.onNode(isDialog()) else compose.onRoot()
        val image = root.captureToImage().asAndroidBitmap()
        File(app.cacheDir, "phase5-$tag.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun offlineNoticesAndReaderControls() {
        tap("settingsTab")
        compose.onNodeWithTag("about").performScrollTo().performClick()
        present("license-sources")
        picture("about", true)
        val notices = mapOf(
            "sources" to "Aishatu98", "tanzil" to "Tanzil Project", "thakkir" to "Thakkir contributors",
            "modules" to "androidx.activity", "Apache-2.0" to "Apache License",
            "adhan-kotlin" to "Permission is hereby granted", "hadith-api" to "public domain",
        )
        for ((id, sample) in notices) {
            compose.onNodeWithTag("license-$id").performScrollTo().performClick()
            compose.waitUntil(15000) {
                compose.onAllNodesWithText(sample, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("notice").assertIsDisplayed()
            if (id == "tanzil") picture("notice", true)
            tap("closePage")
            present("license-$id")
        }
        tap("closePage")
        tap("quran")
        present("search")
        val labeled = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)
        compose.onNodeWithTag("search").assert(labeled)
    }
}
