package de.ble1st.netzwerkzeug.tools.ui

import androidx.lifecycle.ViewModel
import de.ble1st.netzwerkzeug.tools.reference.SubnettingQuestion
import de.ble1st.netzwerkzeug.tools.reference.SubnettingTrainerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SubnettingTrainerUiState(
    val question: SubnettingQuestion? = null,
    val userAnswer: String = "",
    val lastAnswerCorrect: Boolean? = null,
    val score: Int = 0,
    val attempts: Int = 0,
)

class SubnettingTrainerViewModel constructor(
    private val repository: SubnettingTrainerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SubnettingTrainerUiState())
    val uiState: StateFlow<SubnettingTrainerUiState> = _uiState.asStateFlow()

    init {
        nextQuestion()
    }

    fun setAnswer(value: String) = _uiState.update { it.copy(userAnswer = value) }

    fun submit() {
        val state = _uiState.value
        val question = state.question ?: return
        val correct = repository.checkAnswer(question, state.userAnswer)
        _uiState.update {
            it.copy(lastAnswerCorrect = correct, score = it.score + if (correct) 1 else 0, attempts = it.attempts + 1)
        }
    }

    fun nextQuestion() {
        _uiState.update { it.copy(question = repository.generateQuestion(), userAnswer = "", lastAnswerCorrect = null) }
    }
}
