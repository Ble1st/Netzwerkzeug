package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.PersistableBundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.runtime.remember
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordGeneratorScreen(
    onBack: () -> Unit,
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PasswordGeneratorViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_passwordgen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ReportPdfAction("Passwort-Generator", enabled = true) { passwordGeneratorReportLines(uiState) }
                    IconButton(onClick = onOpenVault) {
                        Icon(Icons.Filled.Key, contentDescription = stringResource(R.string.fisi_tool_vault_title))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(
                        uiState.generatedPassword,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.regenerate() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.fisi_passwordgen_regenerate))
                    }
                    IconButton(onClick = { copyToClipboard(context, uiState.generatedPassword) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.fisi_passwordgen_copy))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            Text(
                "${stringResource(R.string.fisi_passwordgen_length)}: ${uiState.options.length}",
                style = MaterialTheme.typography.bodyMedium,
            )
            // 8…64 in ganzen Schritten: 55 Zwischenschritte.
            val lengthSlider = remember { SliderState(uiState.options.length.toFloat(), 55, 8f..64f) }
            Slider(
                state = lengthSlider,
                onValueChange = {
                    lengthSlider.value = it
                    viewModel.setLength(it.toInt())
                },
            )

            CheckboxRow(
                checked = uiState.options.uppercase,
                onCheckedChange = viewModel::setUppercase,
                label = stringResource(R.string.fisi_passwordgen_uppercase),
            )
            CheckboxRow(
                checked = uiState.options.lowercase,
                onCheckedChange = viewModel::setLowercase,
                label = stringResource(R.string.fisi_passwordgen_lowercase),
            )
            CheckboxRow(
                checked = uiState.options.digits,
                onCheckedChange = viewModel::setDigits,
                label = stringResource(R.string.fisi_passwordgen_digits),
            )
            CheckboxRow(
                checked = uiState.options.symbols,
                onCheckedChange = viewModel::setSymbols,
                label = stringResource(R.string.fisi_passwordgen_symbols),
            )

            Spacer(Modifier.height(16.dp))
            Button(onClick = { viewModel.openSaveDialog() }) {
                Text(stringResource(R.string.fisi_passwordgen_save_to_vault))
            }
        }
    }

    if (uiState.showSaveDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissSaveDialog() },
            title = { Text(stringResource(R.string.fisi_passwordgen_save_to_vault)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = uiState.saveLabel,
                        onValueChange = viewModel::setSaveLabel,
                        label = { Text(stringResource(R.string.fisi_vault_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = uiState.saveUsername,
                        onValueChange = viewModel::setSaveUsername,
                        label = { Text(stringResource(R.string.fisi_vault_username)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmSave() }, enabled = uiState.saveLabel.isNotBlank()) {
                    Text(stringResource(R.string.fisi_action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissSaveDialog() }) {
                    Text(stringResource(R.string.fisi_action_cancel))
                }
            },
        )
    }
}

@Composable
private fun CheckboxRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit, label: String) {
    Row(
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Marks the clip as sensitive (`ClipDescription.EXTRA_IS_SENSITIVE`, available since API 33 —
 * matching this project's minSdk) so clipboard-history/preview features don't surface a copied
 * password in plain text. */
internal fun copyToClipboard(context: android.content.Context, text: String) {
    val clipboardManager = context.getSystemService(ClipboardManager::class.java)
    val clip = ClipData.newPlainText("password", text)
    clip.description.extras = PersistableBundle().apply {
        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
    }
    clipboardManager.setPrimaryClip(clip)
}
