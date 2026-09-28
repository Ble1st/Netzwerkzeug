package de.ble1st.netzwerkzeug.scanner.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.scanner.data.OcrLanguageOption

/**
 * Entry screen for the scanner feature: three peer destinations (new scan / printer scan /
 * history). Doesn't need :fisi's grouped-category treatment (CategorySection/ToolRow) — that
 * pattern earns its complexity only once there are several peer destinations (Fisi has ~19);
 * revisit if a settings/language screen etc. is added later.
 *
 * "Neuer Scan" goes straight into the own CameraX/OpenCV flow (capture → corner-adjust →
 * filter-preview) — no ML Kit, the app stays free of Google Play Services. "Drucker-Scan" is a
 * separate, dedicated entry point straight into [NetworkScanScreen] (the eSCL network-scanner
 * flow) rather than requiring the user to first open an empty page list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerHomeScreen(
    onBack: () -> Unit,
    onOpenNewScan: () -> Unit,
    onOpenNetworkScan: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScannerHomeViewModel = appViewModel(),
) {
    var showSettingsDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scanner_home_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.scanner_home_settings))
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ScannerFeatureCard(
                    icon = Icons.Filled.DocumentScanner,
                    title = stringResource(R.string.scanner_home_new_scan_title),
                    subtitle = stringResource(R.string.scanner_home_new_scan_subtitle),
                    onClick = onOpenNewScan,
                )
            }
            item {
                ScannerFeatureCard(
                    icon = Icons.Filled.Print,
                    title = stringResource(R.string.scanner_home_network_scan_title),
                    subtitle = stringResource(R.string.scanner_home_network_scan_subtitle),
                    onClick = onOpenNetworkScan,
                )
            }
            item {
                ScannerFeatureCard(
                    icon = Icons.Filled.History,
                    title = stringResource(R.string.scanner_home_history_title),
                    subtitle = stringResource(R.string.scanner_home_history_subtitle),
                    onClick = onOpenHistory,
                )
            }
        }
    }

    if (showSettingsDialog) {
        val ocrLanguage by viewModel.ocrLanguage.collectAsState()
        OcrLanguageDialog(
            selected = ocrLanguage,
            onSelect = viewModel::setOcrLanguage,
            onDismiss = { showSettingsDialog = false },
        )
    }
}

@Composable
private fun OcrLanguageDialog(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.scanner_home_ocr_language)) },
        text = {
            Column {
                OcrLanguageOption.entries.forEach { option ->
                    FilterChip(
                        selected = selected == option.tesseractCode,
                        onClick = { onSelect(option.tesseractCode) },
                        label = { Text(option.label) },
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.scanner_action_confirm)) }
        },
    )
}

@Composable
private fun ScannerFeatureCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
