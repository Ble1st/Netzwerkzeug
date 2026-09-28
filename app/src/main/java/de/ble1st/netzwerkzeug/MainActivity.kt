package de.ble1st.netzwerkzeug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.ui.nav.AppNavHost
import de.ble1st.netzwerkzeug.ui.theme.NetzwerkzeugTheme

/**
 * Einzige Activity. Bewusst ohne FLAG_SECURE: Screenshots von Diagnose-Ergebnissen sind
 * erwünscht (PLAN.md, Leitplanken).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        TLog.d(TAG, "onCreate, restored=${savedInstanceState != null}")
        setContent {
            NetzwerkzeugTheme {
                AppNavHost()
            }
        }
    }

    private companion object {
        const val TAG = "MainActivity"
    }
}
