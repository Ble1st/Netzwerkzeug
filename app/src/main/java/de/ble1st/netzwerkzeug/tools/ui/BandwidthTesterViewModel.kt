package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.BandwidthSample
import de.ble1st.netzwerkzeug.tools.net.BandwidthTester
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import de.ble1st.netzwerkzeug.log.TLog

private const val LOG_TAG = "BandwidthTesterViewModel"

data class BandwidthUiState(
    // Both speedtest.tele2.net and speed.cloudflare.com's own ?bytes= endpoint failed on the
    // test device's mobile connection specifically (worked fine via native ping / plain requests
    // without the size parameter) — consistent with a carrier-side traffic-shaping proxy
    // pattern-matching known "speedtest" hostnames/query signatures, not an app or DNS bug.
    // Switched the default to a real ~140 MB Linux kernel tarball on kernel.org: a large file on
    // a completely ordinary, non-speedtest-branded domain, HTTPS reachability verified directly
    // (curl, 200 OK, content-length: 140064536). Still just a plain text field, so any reachable
    // URL — including one on the local network — works too.
    val url: String = "https://cdn.kernel.org/pub/linux/kernel/v6.x/linux-6.6.tar.xz",
    val isRunning: Boolean = false,
    val latestSample: BandwidthSample? = null,
    val error: String? = null,
)

class BandwidthTesterViewModel constructor(
    private val bandwidthTester: BandwidthTester,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BandwidthUiState())
    val uiState: StateFlow<BandwidthUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun setUrl(url: String) {
        _uiState.update { it.copy(url = url) }
    }

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    fun start() {
        val url = _uiState.value.url.trim()
        if (url.isEmpty() || _uiState.value.isRunning) return
        _uiState.update { it.copy(isRunning = true, latestSample = null, error = null) }
        job = viewModelScope.launch {
            try {
                bandwidthTester.downloadTest(url).collect { sample ->
                    _uiState.update { it.copy(latestSample = sample) }
                }
            } catch (e: Exception) {
                TLog.e(LOG_TAG, "Bandbreitentest fehlgeschlagen für %s".format(url), e)
                _uiState.update { it.copy(error = e.message ?: e.javaClass.simpleName) }
            }
            _uiState.update { it.copy(isRunning = false) }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _uiState.update { it.copy(isRunning = false) }
    }

    override fun onCleared() {
        job?.cancel()
    }
}
