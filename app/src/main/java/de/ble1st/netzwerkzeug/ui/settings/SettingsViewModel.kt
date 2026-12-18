package de.ble1st.netzwerkzeug.ui.settings

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow

/** Reicht nur die beiden Einstellungen durch, die das Theme und die Sprache beeinflussen. */
class SettingsViewModel constructor(
    private val settings: AppSettingsRepository,
) : ViewModel() {

    val language: StateFlow<AppLanguage> = settings.language
    val theme: StateFlow<AppThemeMode> = settings.theme

    fun setLanguage(value: AppLanguage) = settings.setLanguage(value)

    fun setTheme(value: AppThemeMode) = settings.setTheme(value)
}
