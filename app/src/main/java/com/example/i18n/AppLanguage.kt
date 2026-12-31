package com.example.i18n

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val isRtl: Boolean
) {
    EN("en", "English", false),
    HI("hi", "हिन्दी", false),
    OR("or", "ଓଡ଼ିଆ", false),
    AR("ar", "العربية", true),
    ES("es", "Español", false);

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: EN
    }
}
