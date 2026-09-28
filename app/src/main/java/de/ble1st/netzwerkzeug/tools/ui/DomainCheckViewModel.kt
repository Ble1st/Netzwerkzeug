package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.net.DEFAULT_DNS_CHECKS
import de.ble1st.netzwerkzeug.tools.net.DnsCheckType
import de.ble1st.netzwerkzeug.tools.net.DnsRecordType
import de.ble1st.netzwerkzeug.tools.net.DomainAnalyzer
import de.ble1st.netzwerkzeug.tools.net.DomainReport
import de.ble1st.netzwerkzeug.tools.net.ResolverComparisonRow
import de.ble1st.netzwerkzeug.tools.net.TlsChainResult
import de.ble1st.netzwerkzeug.tools.net.TlsInspector
import de.ble1st.netzwerkzeug.tools.net.TlsProtocolSupportResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DomainCheckUiState(
    val domain: String = "",
    val selectedChecks: Set<DnsCheckType> = DEFAULT_DNS_CHECKS,
    val includeTlsChain: Boolean = true,
    val includeTlsProtocolMatrix: Boolean = false,
    val includeResolverComparison: Boolean = false,
    val resolverComparisonType: DnsRecordType = DnsRecordType.A,
    val isRunning: Boolean = false,
    val report: DomainReport? = null,
    val tlsResult: TlsChainResult? = null,
    val tlsProtocolSupport: List<TlsProtocolSupportResult>? = null,
    val resolverComparison: List<ResolverComparisonRow>? = null,
) {
    /** Nothing selected at all — Start has nothing to do, so it stays disabled rather than
     * silently doing nothing when tapped. */
    val hasAnyCheckSelected: Boolean
        get() = selectedChecks.isNotEmpty() || includeTlsChain || includeTlsProtocolMatrix || includeResolverComparison
}

class DomainCheckViewModel constructor(
    private val domainAnalyzer: DomainAnalyzer,
    private val tlsInspector: TlsInspector,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DomainCheckUiState())
    val uiState: StateFlow<DomainCheckUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun setDomain(domain: String) {
        _uiState.update { it.copy(domain = domain) }
    }

    fun toggleCheck(type: DnsCheckType) {
        _uiState.update {
            it.copy(selectedChecks = if (type in it.selectedChecks) it.selectedChecks - type else it.selectedChecks + type)
        }
    }

    fun setIncludeTlsChain(enabled: Boolean) {
        _uiState.update { it.copy(includeTlsChain = enabled) }
    }

    fun setIncludeTlsProtocolMatrix(enabled: Boolean) {
        _uiState.update { it.copy(includeTlsProtocolMatrix = enabled) }
    }

    fun setIncludeResolverComparison(enabled: Boolean) {
        _uiState.update { it.copy(includeResolverComparison = enabled) }
    }

    fun setResolverComparisonType(type: DnsRecordType) {
        _uiState.update { it.copy(resolverComparisonType = type) }
    }

    fun start() {
        val state = _uiState.value
        val domain = state.domain.trim()
            .removePrefix("https://").removePrefix("http://").trimEnd('/')
        if (domain.isEmpty() || state.isRunning || !state.hasAnyCheckSelected) return
        _uiState.update {
            it.copy(
                isRunning = true,
                report = null,
                tlsResult = null,
                tlsProtocolSupport = null,
                resolverComparison = null,
            )
        }
        job = viewModelScope.launch {
            val reportDeferred = if (state.selectedChecks.isNotEmpty()) {
                async { domainAnalyzer.analyze(domain, state.selectedChecks) }
            } else {
                null
            }
            val tlsDeferred = if (state.includeTlsChain) async { tlsInspector.inspect(domain) } else null
            val protocolDeferred = if (state.includeTlsProtocolMatrix) {
                async { tlsInspector.inspectProtocolSupport(domain) }
            } else {
                null
            }
            val resolverDeferred = if (state.includeResolverComparison) {
                async { domainAnalyzer.compareAcrossResolvers(domain, state.resolverComparisonType) }
            } else {
                null
            }
            _uiState.update {
                it.copy(
                    report = reportDeferred?.await(),
                    tlsResult = tlsDeferred?.await(),
                    tlsProtocolSupport = protocolDeferred?.await(),
                    resolverComparison = resolverDeferred?.await(),
                    isRunning = false,
                )
            }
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
