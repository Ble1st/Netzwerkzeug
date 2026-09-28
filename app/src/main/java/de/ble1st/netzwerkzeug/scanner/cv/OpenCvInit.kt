package de.ble1st.netzwerkzeug.scanner.cv

import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import de.ble1st.netzwerkzeug.log.TLog

private const val LOG_TAG = "OpenCvInit"

/**
 * OpenCV's Maven Central AAR (4.9+) ships its native libs statically bundled — no separate
 * "OpenCV Manager" app needed — but still requires this one-time [OpenCVLoader.initLocal] call
 * before any `org.opencv.*` class touches native code.
 */
internal object OpenCvInit {
    @Volatile
    private var initialized = false

    @Synchronized
    fun ensureInitialized() {
        if (initialized) return
        initialized = if (OpenCVLoader.initLocal()) {
            TLog.i(LOG_TAG, "OpenCV %s loaded".format(Core.VERSION))
            true
        } else {
            TLog.e(LOG_TAG, "OpenCV initialization failed")
            false
        }
    }
}
