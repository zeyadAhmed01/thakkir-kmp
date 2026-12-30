package com.thakkir.shared

internal data class SebhaText(
    val heading: String,
    val language: String,
    val tap: String,
    val reset: String,
    val confirm: String,
    val cancel: String,
    val error: String,
    val retry: String,
)

internal val AppLanguage.sebha: SebhaText
    get() = when (this) {
        AppLanguage.English -> SebhaText(
            "Sebha", "Language", "Tap to count", "Reset",
            "Reset the count to zero?", "Cancel",
            "Couldn’t access your saved count.", "Try again",
        )
        AppLanguage.Arabic -> SebhaText(
            "المسبحة", "اللغة", "اضغط للتسبيح", "تصفير",
            "هل تريد تصفير العداد؟", "إلغاء",
            "تعذّر الوصول إلى العدد المحفوظ.", "إعادة المحاولة",
        )
    }

internal fun AppLanguage.formatCount(value: Long): String {
    val digits = value.toString()
    if (!rtl) return digits
    return buildString { for (digit in digits) append('٠' + (digit - '0')) }
}

// A completed ring stays illuminated until the next tap. The total never wraps.
internal const val BEADS = 33
internal fun litBeads(count: Long): Int =
    if (count == 0L) 0 else ((count - 1) % BEADS).toInt() + 1
