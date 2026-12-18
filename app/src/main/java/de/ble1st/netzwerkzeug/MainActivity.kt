package de.ble1st.netzwerkzeug

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.ui.AppViewModelFactory
import de.ble1st.netzwerkzeug.ui.nav.AppNavHost
import de.ble1st.netzwerkzeug.ui.settings.AppThemeMode
import de.ble1st.netzwerkzeug.ui.settings.LocaleController
import de.ble1st.netzwerkzeug.ui.settings.SettingsViewModel
import de.ble1st.netzwerkzeug.ui.theme.NetzwerkzeugTheme
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Einzige Activity. Bewusst ohne FLAG_SECURE: Screenshots von Diagnose-Ergebnissen sind
 * erwünscht (PLAN.md, Leitplanken).
 */
class MainActivity : ComponentActivity() {

    /** Die gewählte App-Sprache muss vor dem Laden der Ressourcen greifen. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleController.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        TLog.d(TAG, "onCreate, restored=${savedInstanceState != null}")
        setContent {
            val settings: SettingsViewModel = viewModel(factory = AppViewModelFactory)
            val themeMode by settings.theme.collectAsState()
            val darkTheme = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            NetzwerkzeugTheme(darkTheme = darkTheme) {
                AppNavHost()
            }
        }
    }

    private companion object {
        const val TAG = "MainActivity"
    }
}
