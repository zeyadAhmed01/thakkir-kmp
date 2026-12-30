package com.thakkir.shared

enum class AppLanguage(val tag: String, val nativeName: String, val glyph: String, val rtl: Boolean) {
    Arabic("ar", "العربية", "ع", true),
    English("en", "English", "A", false);

    companion object {
        fun resolve(saved: String?, device: String): AppLanguage {
            fun match(value: String?) = entries.firstOrNull {
                it.tag == value?.substringBefore('-')?.substringBefore('_')?.lowercase()
            }
            return match(saved) ?: match(device) ?: English
        }
    }
}

internal data class LanguageCopy(
    val title: String,
    val subtitle: String,
    val heading: String,
    val hint: String,
    val privacy: String,
)

internal val AppLanguage.copy: LanguageCopy
    get() = when (this) {
        AppLanguage.Arabic -> LanguageCopy(
            "ذَكِّرْ", "رفيقك اليومي للذِّكر", "لغة التطبيق",
            "يمكنك تغيير اللغة في أي وقت.", "بياناتك تبقى على جهازك",
        )
        AppLanguage.English -> LanguageCopy(
            "Thakkir", "Your daily companion for dhikr", "App language",
            "You can change your language at any time.", "Your data stays on this device",
        )
    }
