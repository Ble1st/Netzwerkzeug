package de.ble1st.netzwerkzeug.ui.settings

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * Setzt die in den Einstellungen gewählte Sprache auf den Context, bevor Ressourcen geladen
 * werden. Nötig zusätzlich zur Systemmeldung über [AppSettingsRepository.applyLanguage]: so gilt
 * die Wahl auch dann, wenn das System die App-Sprache (noch) nicht anwendet.
 */
object LocaleController {

    fun wrap(context: Context): Context {
        val tag = AppSettingsRepository.storedLanguageTag(context)
        if (tag.isEmpty()) return context
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList(locale))
        return context.createConfigurationContext(config)
    }
}
