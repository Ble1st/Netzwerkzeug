package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.ble1st.netzwerkzeug.tools.crypto.PasswordGenerator
import de.ble1st.netzwerkzeug.tools.crypto.PasswordOptions
import de.ble1st.netzwerkzeug.tools.data.VaultRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PasswordGeneratorUiState(
    val options: PasswordOptions = PasswordOptions(),
    val generatedPassword: String = "",
    val showSaveDialog: Boolean = false,
    val saveLabel: String = "",
    val saveUsername: String = "",
)

/** Regenerates live on every option change — same "no Start button, recompute on every input"
 * pattern as [SubnetCalculatorViewModel], since this is pure local generation. Saving to the
 * vault is the only suspending/I-O path here, via [VaultRepository]. */
class PasswordGeneratorViewModel constructor(
    private val generator: PasswordGenerator,
    private val vaultRepository: VaultRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PasswordGeneratorUiState())
    val uiState: StateFlow<PasswordGeneratorUiState> = _uiState.asStateFlow()

    init {
        regenerate()
    }

    fun setLength(length: Int) = updateOptions { copy(length = length) }
    fun setUppercase(value: Boolean) = updateOptions { copy(uppercase = value) }
    fun setLowercase(value: Boolean) = updateOptions { copy(lowercase = value) }
    fun setDigits(value: Boolean) = updateOptions { copy(digits = value) }
    fun setSymbols(value: Boolean) = updateOptions { copy(symbols = value) }

    private inline fun updateOptions(update: PasswordOptions.() -> PasswordOptions) {
        _uiState.update { it.copy(options = it.options.update()) }
        regenerate()
    }

    fun regenerate() {
        _uiState.update { it.copy(generatedPassword = generator.generate(it.options)) }
    }

    fun openSaveDialog() {
        _uiState.update { it.copy(showSaveDialog = true, saveLabel = "", saveUsername = "") }
    }

    fun dismissSaveDialog() {
        _uiState.update { it.copy(showSaveDialog = false) }
    }

    fun setSaveLabel(value: String) {
        _uiState.update { it.copy(saveLabel = value) }
    }

    fun setSaveUsername(value: String) {
        _uiState.update { it.copy(saveUsername = value) }
    }

    fun confirmSave() {
        val state = _uiState.value
        if (state.saveLabel.isBlank()) return
        viewModelScope.launch {
            vaultRepository.addEntry(state.saveLabel, state.saveUsername, state.generatedPassword)
            _uiState.update { it.copy(showSaveDialog = false) }
        }
    }
}
