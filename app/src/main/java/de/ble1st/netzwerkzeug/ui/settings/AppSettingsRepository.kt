package de.ble1st.netzwerkzeug.ui.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Systemsprache bedeutet: leere Locale-Liste, Android entscheidet. */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    GERMAN("de"),
    ENGLISH("en"),
}

enum class AppThemeMode { SYSTEM, LIGHT, DARK }

/**
 * Sprache und Design liegen in SharedPreferences statt in DataStore (eine Abhängigkeit weniger,
 * wie bei [de.ble1st.netzwerkzeug.scanner.data.ScannerSettingsRepository]). Die Sprache wird
 * zusätzlich über [applyLanguage] an das System gemeldet, damit sie auch in den
 * Android-Einstellungen unter „App-Sprachen“ steht.
 */
class AppSettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(readLanguage(appContext))
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _theme = MutableStateFlow(readTheme(appContext))
    val theme: StateFlow<AppThemeMode> = _theme.asStateFlow()

    fun setLanguage(value: AppLanguage) {
        prefs.edit { putString(KEY_LANGUAGE, value.tag) }
        _language.value = value
        applyLanguage(appContext, value)
    }

    fun setTheme(value: AppThemeMode) {
        prefs.edit { putString(KEY_THEME, value.name) }
        _theme.value = value
    }

    companion object {
        private const val PREFS = "app_settings"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme"

        fun storedLanguageTag(context: Context): String =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANGUAGE, "").orEmpty()

        fun readLanguage(context: Context): AppLanguage {
            val tag = storedLanguageTag(context)
            return AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.SYSTEM
        }

        fun readTheme(context: Context): AppThemeMode {
            val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_THEME, null)
            return AppThemeMode.entries.firstOrNull { it.name == name } ?: AppThemeMode.SYSTEM
        }

        /** Meldet die Sprache an das System (ab Android 13). Ohne diese Meldung greift nur die
         *  Überschreibung im Context, die App-Sprache stünde dann nicht in den Systemeinstellungen. */
        fun applyLanguage(context: Context, language: AppLanguage) {
            runCatching {
                val manager = context.getSystemService(android.app.LocaleManager::class.java) ?: return
                val locales = if (language.tag.isEmpty()) {
                    android.os.LocaleList.getEmptyLocaleList()
                } else {
                    android.os.LocaleList.forLanguageTags(language.tag)
                }
                manager.applicationLocales = locales
            }
        }
    }
}
