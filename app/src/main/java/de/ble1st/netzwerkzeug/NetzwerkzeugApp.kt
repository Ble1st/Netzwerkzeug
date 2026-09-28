package de.ble1st.netzwerkzeug

import android.app.Application
import android.os.StrictMode
import de.ble1st.netzwerkzeug.log.LifecycleLogger
import de.ble1st.netzwerkzeug.log.LogSystem
import de.ble1st.netzwerkzeug.log.TLog
import kotlin.concurrent.thread

class NetzwerkzeugApp : Application() {
    override fun onCreate() {
        super.onCreate()
        LogSystem.init(this)
        registerActivityLifecycleCallbacks(LifecycleLogger)
        if (BuildConfig.DEBUG) enableStrictMode()
        AppGraph.init(this)
        // Verschlüsselte Datenbank im Hintergrund öffnen (Keystore + SQLCipher-KDF), damit der erste
        // Screen mit DB-Zugriff nicht auf dem Main-Thread wartet.
        thread(name = "db-warmup") {
            runCatching { AppGraph.get().database.openHelper.writableDatabase }
                .onFailure { TLog.e(TAG, "Datenbank konnte nicht geöffnet werden", it) }
        }
        TLog.i(TAG, "Application.onCreate abgeschlossen")
    }

    /** Nur im Debug-Build: meldet Verstöße als Log-Zeile, nicht als Absturz. */
    private fun enableStrictMode() {
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectUnsafeIntentLaunch()
                .detectLeakedClosableObjects()
                .detectActivityLeaks()
                .detectContentUriWithoutPermission()
                .penaltyListener(mainExecutor) { v -> TLog.w("StrictMode", "VM-Verstoß: ${v.javaClass.simpleName}", v) }
                .build(),
        )
        TLog.d(TAG, "StrictMode (VM) aktiv")
    }

    private companion object {
        const val TAG = "App"
    }
}
