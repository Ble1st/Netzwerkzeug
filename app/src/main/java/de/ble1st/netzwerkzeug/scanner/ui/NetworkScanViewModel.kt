package de.ble1st.netzwerkzeug.scanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.scanner.cv.FilterMode
import de.ble1st.netzwerkzeug.scanner.network.DiscoveredScanner
import de.ble1st.netzwerkzeug.scanner.network.EsclClient
import de.ble1st.netzwerkzeug.scanner.network.EsclDiscovery
import de.ble1st.netzwerkzeug.scanner.network.EsclError
import de.ble1st.netzwerkzeug.scanner.network.ScanColorMode
import de.ble1st.netzwerkzeug.scanner.network.ScanSource
import de.ble1st.netzwerkzeug.scanner.network.ScannerCapabilities
import de.ble1st.netzwerkzeug.scanner.session.ScanSessionStore
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import de.ble1st.netzwerkzeug.log.TLog

private const val LOG_TAG = "NetworkScanViewModel"

data class NetworkScanUiState(
    val isDiscovering: Boolean = false,
    val discovered: List<DiscoveredScanner> = emptyList(),
    val selected: DiscoveredScanner? = null,
    val isLoadingCapabilities: Boolean = false,
    val capabilities: ScannerCapabilities? = null,
    val source: ScanSource = ScanSource.FLATBED,
    val colorMode: ScanColorMode = ScanColorMode.COLOR,
    val isScanning: Boolean = false,
    /** Cancel requested; the device is being given time to bring its mechanism to rest. */
    val isCancelling: Boolean = false,
    val pagesScanned: Int = 0,
    val errorMessage: String? = null,
    val manualIpError: String? = null,
)

class NetworkScanViewModel constructor(
    private val discovery: EsclDiscovery,
    private val esclClient: EsclClient,
    private val sessionStore: ScanSessionStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NetworkScanUiState())
    val uiState: StateFlow<NetworkScanUiState> = _uiState.asStateFlow()

    private val _scanCompleted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val scanCompleted: SharedFlow<Unit> = _scanCompleted.asSharedFlow()

    private var scanJob: Job? = null

    init {
        startDiscovery()
    }

    fun startDiscovery() {
        if (_uiState.value.isDiscovering) return
        _uiState.value = _uiState.value.copy(isDiscovering = true, discovered = emptyList())
        viewModelScope.launch {
            discovery.discover().collect { scanner ->
                _uiState.value = _uiState.value.copy(discovered = mergeDiscovered(_uiState.value.discovered, scanner))
            }
            _uiState.value = _uiState.value.copy(isDiscovering = false)
        }
    }

    /**
     * De-duplicates by host, preferring the non-TLS entry whenever a device advertises both
     * `_uscan._tcp` and `_uscans._tcp` — [EsclClient] does no certificate trust-on-first-use, so a
     * device's self-signed TLS certificate would otherwise always fail with an untrusted-cert
     * error even though the same device is reachable over plain HTTP.
     */
    private fun mergeDiscovered(current: List<DiscoveredScanner>, found: DiscoveredScanner): List<DiscoveredScanner> {
        val existingIndex = current.indexOfFirst { it.host == found.host }
        return when {
            existingIndex < 0 -> current + found
            !found.useTls && current[existingIndex].useTls -> current.toMutableList().apply { this[existingIndex] = found }
            else -> current
        }
    }

    fun addManualScanner(ipAddress: String, port: Int) {
        viewModelScope.launch {
            val address = withContext(Dispatchers.IO) {
                runCatching { InetAddress.getByName(ipAddress.trim()) }.getOrNull()
            }
            if (address == null) {
                _uiState.value = _uiState.value.copy(manualIpError = "Ungültige IP-Adresse")
                return@launch
            }
            _uiState.value = _uiState.value.copy(manualIpError = null)
            selectScanner(DiscoveredScanner(name = ipAddress.trim(), host = address, port = port))
        }
    }

    fun selectScanner(scanner: DiscoveredScanner) {
        _uiState.value = _uiState.value.copy(
            selected = scanner,
            capabilities = null,
            isLoadingCapabilities = true,
            errorMessage = null,
        )
        viewModelScope.launch {
            esclClient.fetchCapabilities(scanner).fold(
                onSuccess = { caps ->
                    val source = when {
                        caps.supportsFlatbed -> ScanSource.FLATBED
                        caps.supportsFeeder -> ScanSource.FEEDER
                        else -> ScanSource.FLATBED
                    }
                    val colorMode = if (ScanColorMode.COLOR in caps.supportedColorModes) {
                        ScanColorMode.COLOR
                    } else {
                        caps.supportedColorModes.firstOrNull() ?: ScanColorMode.COLOR
                    }
                    _uiState.value = _uiState.value.copy(
                        capabilities = caps,
                        source = source,
                        colorMode = colorMode,
                        isLoadingCapabilities = false,
                    )
                },
                onFailure = {
                    TLog.w(LOG_TAG, "Capabilities-Abfrage fehlgeschlagen", it)
                    _uiState.value = _uiState.value.copy(
                        errorMessage = errorMessageFor(it),
                        isLoadingCapabilities = false,
                    )
                },
            )
        }
    }

    fun deselectScanner() {
        // Goes through cancelScan so a running job is wound down the safe way rather than being
        // torn off the moment the user navigates away.
        cancelScan()
        _uiState.value = _uiState.value.copy(
            selected = null,
            capabilities = null,
            pagesScanned = 0,
            errorMessage = null,
        )
    }

    fun selectSource(source: ScanSource) {
        _uiState.value = _uiState.value.copy(source = source)
    }

    fun selectColorMode(colorMode: ScanColorMode) {
        _uiState.value = _uiState.value.copy(colorMode = colorMode)
    }

    fun startScan() {
        val state = _uiState.value
        val scanner = state.selected ?: return
        if (state.isScanning || state.isCancelling) return
        // The client builds its request strictly from the selected source's advertised
        // capabilities, so a scan without them would mean guessing settings at the device.
        val capabilities = state.capabilities ?: run {
            _uiState.value = state.copy(errorMessage = "Gerätefähigkeiten noch nicht geladen.")
            return
        }
        _uiState.value = state.copy(isScanning = true, pagesScanned = 0, errorMessage = null)
        scanJob = viewModelScope.launch {
            val filter = filterFor(state.colorMode)
            val result = esclClient.scanDocuments(
                scanner = scanner,
                capabilities = capabilities,
                source = state.source,
                colorMode = state.colorMode,
                onPage = { bitmap ->
                    sessionStore.commitPendingPage(bitmap, filter)
                    _uiState.value = _uiState.value.copy(pagesScanned = _uiState.value.pagesScanned + 1)
                },
            )
            result.fold(
                onSuccess = {
                    TLog.i(LOG_TAG, "Netzwerk-Scan erfolgreich abgeschlossen")
                    _scanCompleted.tryEmit(Unit)
                },
                onFailure = {
                    TLog.w(LOG_TAG, "Netzwerk-Scan fehlgeschlagen", it)
                    _uiState.value = _uiState.value.copy(errorMessage = errorMessageFor(it))
                },
            )
            _uiState.value = _uiState.value.copy(isScanning = false)
        }
    }

    /**
     * Black-and-white is requested from the device as 8-bit grey and thresholded here — see
     * [de.ble1st.netzwerkzeug.scanner.network.EsclXml.buildScanSettingsXml] for why a 1-bit request
     * is not sent to the device.
     */
    private fun filterFor(colorMode: ScanColorMode): FilterMode = when (colorMode) {
        ScanColorMode.COLOR -> FilterMode.PHOTO
        ScanColorMode.GRAYSCALE -> FilterMode.GRAYSCALE
        ScanColorMode.BLACK_AND_WHITE -> FilterMode.DOCUMENT_BW
    }

    /**
     * Requests cancellation and waits for the client to release the device-side job. That release
     * deliberately waits for the scan mechanism to come to rest before sending its cancel, so the
     * UI stays in a "cancelling" state until the job coroutine has actually finished rather than
     * pretending the device is free the moment the button is pressed.
     */
    fun cancelScan() {
        val job = scanJob ?: return
        if (_uiState.value.isCancelling) return
        _uiState.value = _uiState.value.copy(isCancelling = true)
        job.cancel()
        viewModelScope.launch {
            job.join()
            scanJob = null
            _uiState.value = _uiState.value.copy(isScanning = false, isCancelling = false)
        }
    }

    private fun errorMessageFor(t: Throwable): String = (t as? EsclError)?.message ?: "Unbekannter Fehler beim Netzwerk-Scan"

    override fun onCleared() {
        scanJob?.cancel()
    }
}
