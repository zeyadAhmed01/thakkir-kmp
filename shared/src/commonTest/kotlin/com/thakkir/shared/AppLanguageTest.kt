package com.thakkir.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLanguageTest {
    @Test
    fun firstLaunchUsesDeviceLanguage() {
        assertEquals(AppLanguage.Arabic, AppLanguage.resolve(null, "ar-EG"))
        assertEquals(AppLanguage.Arabic, AppLanguage.resolve(null, "AR_SA"))
        assertEquals(AppLanguage.English, AppLanguage.resolve(null, "en-GB"))
        assertEquals(AppLanguage.English, AppLanguage.resolve(null, "fr"))
    }

    @Test
    fun validUserChoiceTakesPrecedence() {
        assertEquals(AppLanguage.Arabic, AppLanguage.resolve("ar", "en"))
        assertEquals(AppLanguage.English, AppLanguage.resolve("en", "ar"))
        assertEquals(AppLanguage.Arabic, AppLanguage.resolve("unknown", "ar"))
    }

    @Test
    fun languageSetsBothCopyAndDirection() {
        assertEquals("ذَكِّرْ", AppLanguage.Arabic.copy.title)
        assertEquals("Thakkir", AppLanguage.English.copy.title)
        assertTrue(AppLanguage.Arabic.rtl)
        assertFalse(AppLanguage.English.rtl)
    }
}
