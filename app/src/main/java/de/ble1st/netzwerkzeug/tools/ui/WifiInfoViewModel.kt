package de.ble1st.netzwerkzeug.tools.ui

import android.annotation.SuppressLint
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.WifiConnectionInfo
import de.ble1st.netzwerkzeug.tools.net.WifiInfoProvider
import de.ble1st.netzwerkzeug.tools.net.WifiNetwork
import de.ble1st.netzwerkzeug.tools.net.WifiScanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class WifiSortMode { SIGNAL, FREQUENCY }

data class WifiInfoUiState(
    val hasPermission: Boolean = false,
    val connectionInfo: WifiConnectionInfo? = null,
    val networks: List<WifiNetwork> = emptyList(),
    val sortMode: WifiSortMode = WifiSortMode.SIGNAL,
)

class WifiInfoViewModel constructor(
    // Application-Context aus dem AppGraph, kein Activity-Leak.
    @field:SuppressLint("StaticFieldLeak")
    private val context: Context,
    private val wifiScanner: WifiScanner,
    wifiInfoProvider: WifiInfoProvider,
) : ViewModel() {

    private val hasPermission = MutableStateFlow(checkPermission())
    private val sortMode = MutableStateFlow(WifiSortMode.SIGNAL)

    val uiState: StateFlow<WifiInfoUiState> = combine(
        hasPermission,
        wifiInfoProvider.observe(),
        wifiScanner.observeScans(),
        sortMode,
    ) { granted, connectionInfo, networks, sort ->
        WifiInfoUiState(
            hasPermission = granted,
            connectionInfo = connectionInfo,
            networks = sortNetworks(networks, sort),
            sortMode = sort,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WifiInfoUiState(hasPermission = hasPermission.value),
    )

    private fun sortNetworks(networks: List<WifiNetwork>, sort: WifiSortMode): List<WifiNetwork> = when (sort) {
        WifiSortMode.SIGNAL -> networks.sortedByDescending { it.rssiDbm }
        WifiSortMode.FREQUENCY -> networks.sortedBy { it.frequencyMhz }
    }

    fun setSortMode(mode: WifiSortMode) {
        sortMode.value = mode
    }

    fun refreshScan() {
        wifiScanner.requestScan()
    }

    fun refreshPermissionState() {
        val granted = checkPermission()
        hasPermission.value = granted
        if (granted) refreshScan()
    }

    private fun checkPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
}
