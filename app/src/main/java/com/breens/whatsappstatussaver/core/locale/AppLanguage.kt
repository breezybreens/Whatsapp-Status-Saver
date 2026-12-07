package com.breens.whatsappstatussaver.core.locale

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * The languages 2.0 ships in (spec 2.1 R8). [tag] null follows the phone. Names are endonyms,
 * written in their own language, so people can find theirs whatever the app is showing.
 */
enum class AppLanguage(val tag: String?, val endonym: String?) {
    System(null, null),
    English("en", "English"),
    PortugueseBrazil("pt-BR", "Português (Brasil)"),
    Hindi("hi", "हिन्दी"),
    Swahili("sw", "Kiswahili"),
    Spanish("es", "Español"),
    ;

    val analyticsKey: String get() = tag ?: "system"

    companion object {
        /** What the user picked in Settings, or in Android 13+'s per-app language screen. */
        fun current(): AppLanguage {
            val locales = AppCompatDelegate.getApplicationLocales()
            if (locales.isEmpty) return System
            val chosen = locales[0] ?: return System
            return entries.firstOrNull { it.tag == chosen.toLanguageTag() }
                ?: entries.firstOrNull { it.tag != null && it.tag.substringBefore('-') == chosen.language }
                ?: System
        }

        /** Applies [language]; AppCompat recreates the activity and stores it on Android 12 and lower. */
        fun apply(language: AppLanguage) {
            val locales = language.tag?.let(LocaleListCompat::forLanguageTags) ?: LocaleListCompat.getEmptyLocaleList()
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
}
