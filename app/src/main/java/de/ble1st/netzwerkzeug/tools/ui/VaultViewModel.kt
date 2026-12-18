package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.data.VaultEntry
import de.ble1st.netzwerkzeug.tools.data.VaultRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Only ever holds one entry's plaintext at a time, and only while the user is actively looking
 * at it — never persisted in this state beyond the current screen session. */
data class RevealedPassword(val entryId: Long, val password: String)

class VaultViewModel constructor(
    private val repository: VaultRepository,
) : ViewModel() {

    val entries: StateFlow<List<VaultEntry>> = repository.observeEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _revealed = MutableStateFlow<RevealedPassword?>(null)
    val revealed: StateFlow<RevealedPassword?> = _revealed.asStateFlow()

    fun reveal(id: Long) {
        viewModelScope.launch {
            val password = repository.revealPassword(id)
            _revealed.value = password?.let { RevealedPassword(id, it) }
        }
    }

    fun hideRevealed() {
        _revealed.value = null
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            repository.deleteEntry(id)
            if (_revealed.value?.entryId == id) _revealed.value = null
        }
    }

    fun update(
        id: Long,
        label: String,
        username: String,
        password: String?,
        url: String = "",
        notes: String = "",
        category: String = "",
        expiresAtMillis: Long = 0,
    ) {
        viewModelScope.launch {
            repository.updateEntry(id, label, username, password, url, notes, category, expiresAtMillis)
            if (_revealed.value?.entryId == id) _revealed.value = null
        }
    }

    private val _backupError = MutableStateFlow<String?>(null)
    val backupError: StateFlow<String?> = _backupError.asStateFlow()

    fun clearBackupError() {
        _backupError.value = null
    }

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    fun exportBackup(passphrase: String, onExported: (ByteArray) -> Unit) {
        viewModelScope.launch {
            try {
                onExported(repository.exportEncrypted(passphrase.toCharArray()))
            } catch (e: Exception) {
                _backupError.value = e.message ?: e.javaClass.simpleName
            }
        }
    }

    fun importBackup(bytes: ByteArray, passphrase: String, onImported: (Int) -> Unit) {
        viewModelScope.launch {
            try {
                onImported(repository.importEncrypted(bytes, passphrase.toCharArray()))
            } catch (e: Exception) {
                _backupError.value = e.message ?: e.javaClass.simpleName
            }
        }
    }
}
