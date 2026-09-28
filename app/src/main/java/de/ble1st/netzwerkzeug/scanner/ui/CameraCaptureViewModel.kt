package de.ble1st.netzwerkzeug.scanner.ui

import android.annotation.SuppressLint
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import de.ble1st.netzwerkzeug.scanner.camera.CameraController
import de.ble1st.netzwerkzeug.scanner.session.ScanSessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CameraCaptureUiState(
    val hasPermission: Boolean = false,
)

class CameraCaptureViewModel constructor(
    // Application-Context aus dem AppGraph, kein Activity-Leak.
    @field:SuppressLint("StaticFieldLeak")
    private val context: Context,
    private val sessionStore: ScanSessionStore,
) : ViewModel() {

    val cameraController = CameraController(context)

    fun onCaptured(bitmap: Bitmap) {
        sessionStore.setPendingCapture(bitmap)
    }

    private val _uiState = MutableStateFlow(CameraCaptureUiState(hasPermission = checkPermission()))
    val uiState: StateFlow<CameraCaptureUiState> = _uiState.asStateFlow()

    fun refreshPermissionState() {
        _uiState.value = _uiState.value.copy(hasPermission = checkPermission())
    }

    private fun checkPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED

    override fun onCleared() {
        cameraController.unbind()
    }
}
