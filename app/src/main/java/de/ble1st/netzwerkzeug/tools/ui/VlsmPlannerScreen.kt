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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.tools.net.VlsmAllocation

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VlsmPlannerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VlsmPlannerViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_vlsm_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = { ReportPdfAction("VLSM ${uiState.baseIp}/${uiState.basePrefixText}", enabled = uiState.allocations != null) { vlsmReportLines(uiState) } },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            Row {
                OutlinedTextField(
                    value = uiState.baseIp,
                    onValueChange = viewModel::setBaseIp,
                    label = { Text(stringResource(R.string.fisi_vlsm_base_ip)) },
                    singleLine = true,
                    modifier = Modifier.weight(2f),
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = uiState.basePrefixText,
                    onValueChange = viewModel::setBasePrefixText,
                    label = { Text(stringResource(R.string.fisi_vlsm_base_prefix)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.requirementsText,
                onValueChange = viewModel::setRequirementsText,
                label = { Text(stringResource(R.string.fisi_vlsm_requirements)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = viewModel::plan) { Text(stringResource(R.string.fisi_action_start)) }
            Spacer(Modifier.height(16.dp))

            uiState.error?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error)
            }
            uiState.allocations?.let { allocations ->
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(allocations) { allocation -> AllocationCard(allocation) }
                }
            }
        }
    }
}

@Composable
private fun AllocationCard(allocation: VlsmAllocation) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(allocation.label, style = MaterialTheme.typography.titleSmall)
            Text(
                "${allocation.networkAddress}/${allocation.prefixLength}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "${allocation.firstUsableHost ?: "–"} – ${allocation.lastUsableHost ?: "–"} " +
                    "(${allocation.usableHostCount} nutzbar)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
