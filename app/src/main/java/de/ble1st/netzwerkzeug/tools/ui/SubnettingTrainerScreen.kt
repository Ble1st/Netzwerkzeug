package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubnettingTrainerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SubnettingTrainerViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_subnettrainer_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ReportPdfAction(
                        "Subnetting-Trainer",
                        enabled = uiState.attempts > 0,
                    ) { subnettingTrainerReportLines(uiState) }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            Text(
                stringResource(R.string.fisi_subnettrainer_score, uiState.score, uiState.attempts),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            uiState.question?.let { question ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(question.prompt, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = uiState.userAnswer,
                onValueChange = viewModel::setAnswer,
                label = { Text(stringResource(R.string.fisi_subnettrainer_answer)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row {
                Button(onClick = viewModel::submit, enabled = uiState.userAnswer.isNotBlank()) {
                    Text(stringResource(R.string.fisi_subnettrainer_check))
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = viewModel::nextQuestion) {
                    Text(stringResource(R.string.fisi_subnettrainer_next))
                }
            }
            Spacer(Modifier.height(16.dp))
            when (uiState.lastAnswerCorrect) {
                true -> Text(stringResource(R.string.fisi_subnettrainer_correct), color = MaterialTheme.colorScheme.primary)
                false -> Text(
                    stringResource(R.string.fisi_subnettrainer_incorrect, uiState.question?.correctAnswer.orEmpty()),
                    color = MaterialTheme.colorScheme.error,
                )
                null -> Unit
            }
        }
    }
}
