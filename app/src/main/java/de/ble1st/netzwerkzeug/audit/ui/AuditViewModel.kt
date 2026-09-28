package de.ble1st.netzwerkzeug.audit.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.audit.AuditCheck
import de.ble1st.netzwerkzeug.audit.AuditEngine
import de.ble1st.netzwerkzeug.audit.AuditEvent
import de.ble1st.netzwerkzeug.audit.AuditPorts
import de.ble1st.netzwerkzeug.audit.AuditReport
import de.ble1st.netzwerkzeug.audit.AuditRepository
import de.ble1st.netzwerkzeug.audit.AuditTarget
import de.ble1st.netzwerkzeug.audit.Authorization
import de.ble1st.netzwerkzeug.audit.Finding
import de.ble1st.netzwerkzeug.audit.PortProfile
import de.ble1st.netzwerkzeug.audit.SavedAudit
import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuditUiState(
    val target: String = "",
    val checks: Set<AuditCheck> = AuditCheck.entries.toSet(),
    val profile: PortProfile = PortProfile.SERVER,
    val customPorts: String = "",
    val running: Boolean = false,
    val phase: String? = null,
    val progress: String? = null,
    val liveFindings: List<Finding> = emptyList(),
    val report: AuditReport? = null,
    val error: String? = null,
    /** Offener Erlaubnis-Dialog für dieses (bereits geparste) Ziel. */
    val pendingAuthorizationFor: String? = null,
)

class AuditViewModel(
    private val engine: AuditEngine,
    private val repository: AuditRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AuditUiState())
    val state: StateFlow<AuditUiState> = _state.asStateFlow()

    val history: StateFlow<List<SavedAudit>> =
        repository.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var job: Job? = null

    fun setTarget(value: String) = _state.update { it.copy(target = value, error = null) }
    fun toggleCheck(check: AuditCheck) = _state.update {
        it.copy(checks = if (check in it.checks) it.checks - check else it.checks + check)
    }
    fun setProfile(profile: PortProfile) = _state.update { it.copy(profile = profile) }
    fun setCustomPorts(value: String) = _state.update { it.copy(customPorts = value) }

    /** Schritt 1: Eingaben prüfen, dann den Erlaubnis-Dialog öffnen. Gestartet wird erst in [confirmAndStart]. */
    fun requestStart() {
        val s = _state.value
        if (s.running) return
        val host = try {
            AuditTarget.parse(s.target).first
        } catch (e: IllegalArgumentException) {
            _state.update { it.copy(error = e.message) }
            return
        }
        if (s.checks.isEmpty()) {
            _state.update { it.copy(error = "Mindestens einen Prüfbereich wählen") }
            return
        }
        if (resolvePorts(s) == null) return
        TLog.i(TAG, "Erlaubnis-Dialog für $host geöffnet")
        _state.update { it.copy(pendingAuthorizationFor = host, error = null) }
    }

    fun dismissAuthorization() {
        TLog.i(TAG, "Erlaubnis-Dialog abgebrochen für ${_state.value.pendingAuthorizationFor}")
        _state.update { it.copy(pendingAuthorizationFor = null) }
    }

    /** Schritt 2: nur mit bestätigter Erlaubnis. */
    fun confirmAndStart(basis: String) {
        val s = _state.value
        val host = s.pendingAuthorizationFor ?: return
        val ports = resolvePorts(s) ?: return
        val auth = Authorization(host, basis.trim(), System.currentTimeMillis())
        TLog.i(TAG, "Erlaubnis bestätigt: ziel=$host grundlage=\"${auth.basis}\"")
        _state.update {
            it.copy(pendingAuthorizationFor = null, running = true, phase = null, progress = null, liveFindings = emptyList(), report = null, error = null)
        }
        job = viewModelScope.launch {
            engine.run(s.target, s.checks, ports, auth)
                .catch { e ->
                    TLog.e(TAG, "Sicherheits-Check fehlgeschlagen", e)
                    _state.update { it.copy(error = e.message ?: e.javaClass.simpleName) }
                }
                .collect { event ->
                    when (event) {
                        is AuditEvent.Phase -> _state.update { it.copy(phase = event.text, progress = null) }
                        is AuditEvent.Progress -> _state.update { it.copy(progress = event.text) }
                        is AuditEvent.FindingAdded -> _state.update { it.copy(liveFindings = it.liveFindings + event.finding) }
                        is AuditEvent.Done -> {
                            _state.update { it.copy(report = event.report) }
                            repository.save(event.report)
                        }
                    }
                }
            _state.update { it.copy(running = false, phase = null, progress = null) }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.update { it.copy(running = false, phase = null, progress = null) }
    }

    fun showSaved(saved: SavedAudit) = _state.update { it.copy(report = saved.report, liveFindings = emptyList(), target = saved.report.target) }
    fun deleteSaved(saved: SavedAudit) { viewModelScope.launch { repository.delete(saved.id) } }
    fun closeReport() = _state.update { it.copy(report = null, liveFindings = emptyList()) }

    private fun resolvePorts(s: AuditUiState): List<Int>? = when (s.profile) {
        PortProfile.SERVER -> AuditPorts.SERVER_PORTS
        PortProfile.WEB -> AuditPorts.WEB_PORTS
        PortProfile.CUSTOM -> parsePortList(s.customPorts).also { ports ->
            if (ports == null) _state.update { it.copy(error = "Portliste ungültig (z. B. 22, 80, 8000-8010; höchstens $MAX_CUSTOM_PORTS Ports)") }
        }
    }

    companion object {
        private const val TAG = "AuditVM"
        const val MAX_CUSTOM_PORTS = 1024

        /** „22, 80, 8000-8010“ → sortierte Liste; null bei Fehlern oder mehr als [MAX_CUSTOM_PORTS]. */
        fun parsePortList(text: String): List<Int>? {
            val result = sortedSetOf<Int>()
            for (part in text.split(',', ' ', ';').map { it.trim() }.filter { it.isNotEmpty() }) {
                if ('-' in part) {
                    val (a, b) = part.split('-', limit = 2).map { it.trim().toIntOrNull() ?: return null }
                    if (a !in 1..65535 || b !in 1..65535 || b < a) return null
                    if (b - a + 1 + result.size > MAX_CUSTOM_PORTS) return null
                    result.addAll(a..b)
                } else {
                    val p = part.toIntOrNull() ?: return null
                    if (p !in 1..65535) return null
                    result += p
                }
                if (result.size > MAX_CUSTOM_PORTS) return null
            }
            return result.toList().ifEmpty { null }
        }
    }
}
