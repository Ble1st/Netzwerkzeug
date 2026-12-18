package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.tools.reference.CommandEntry
import de.ble1st.netzwerkzeug.tools.reference.CommandOs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandReferenceScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CommandReferenceViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_commands_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ReportPdfAction(
                        "Befehlsreferenz",
                        enabled = uiState.results.isNotEmpty(),
                    ) { commandReferenceReportLines(uiState) }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            OutlinedTextField(
                value = uiState.query,
                onValueChange = viewModel::setQuery,
                label = { Text(stringResource(R.string.fisi_commands_search_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = uiState.osFilter == null,
                    onClick = { viewModel.setOsFilter(null) },
                    label = { Text(stringResource(R.string.fisi_commands_filter_all)) },
                )
                FilterChip(
                    selected = uiState.osFilter == CommandOs.WINDOWS,
                    onClick = { viewModel.setOsFilter(CommandOs.WINDOWS) },
                    label = { Text(stringResource(R.string.fisi_commands_filter_windows)) },
                )
                FilterChip(
                    selected = uiState.osFilter == CommandOs.LINUX,
                    onClick = { viewModel.setOsFilter(CommandOs.LINUX) },
                    label = { Text(stringResource(R.string.fisi_commands_filter_linux)) },
                )
            }
            Spacer(Modifier.height(12.dp))
            if (uiState.results.isEmpty()) {
                Text(
                    stringResource(R.string.fisi_commands_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(uiState.results, key = { it.command }) { entry ->
                        CommandCard(entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandCard(entry: CommandEntry) {
    var expanded by remember(entry.command) { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    entry.command,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    entry.os.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                entry.category.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(entry.purpose, style = MaterialTheme.typography.bodyMedium)
            if (expanded) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "${stringResource(R.string.fisi_commands_syntax_label)}: ${entry.syntax}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${stringResource(R.string.fisi_commands_example_label)}: ${entry.example}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
