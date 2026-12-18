package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.tools.data.VaultEntry
import de.ble1st.netzwerkzeug.tools.data.VaultFields
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VaultViewModel = appViewModel(),
) {
    val entries by viewModel.entries.collectAsState()
    val revealed by viewModel.revealed.collectAsState()
    val backupError by viewModel.backupError.collectAsState()
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }
    var pendingEdit by remember { mutableStateOf<VaultEntry?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingImportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var importedCount by remember { mutableStateOf<Int?>(null) }
    val context = LocalContext.current

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { context.contentResolver.openInputStream(it)?.use { input -> pendingImportBytes = input.readBytes() } }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_vault_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ReportPdfAction("Passwort-Vault", enabled = true) { vaultReportLines(entries) }
                    IconButton(onClick = { showExportDialog = true }) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = stringResource(R.string.fisi_vault_backup_export))
                    }
                    IconButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = stringResource(R.string.fisi_vault_backup_import))
                    }
                },
            )
        },
    ) { innerPadding ->
        if (entries.isEmpty()) {
            Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
                Text(
                    stringResource(R.string.fisi_vault_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(entries, key = { it.id }) { entry ->
                    VaultEntryCard(
                        entry = entry,
                        revealedPassword = revealed?.takeIf { it.entryId == entry.id }?.password,
                        onToggleReveal = {
                            if (revealed?.entryId == entry.id) viewModel.hideRevealed() else viewModel.reveal(entry.id)
                        },
                        onCopy = { password -> copyToClipboard(context, password) },
                        onDelete = { pendingDeleteId = entry.id },
                        onEdit = { pendingEdit = entry },
                    )
                }
            }
        }
    }

    val deleteId = pendingDeleteId
    if (deleteId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.fisi_vault_delete_title)) },
            text = { Text(stringResource(R.string.fisi_vault_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(deleteId)
                    pendingDeleteId = null
                }) {
                    Text(stringResource(R.string.fisi_vault_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(stringResource(R.string.fisi_action_cancel))
                }
            },
        )
    }

    pendingEdit?.let { entry ->
        EditEntryDialog(
            entry = entry,
            onDismiss = { pendingEdit = null },
            onConfirm = { label, username, password, fields ->
                viewModel.update(entry.id, label, username, password.ifBlank { null }, fields)
                pendingEdit = null
            },
        )
    }

    if (showExportDialog) {
        BackupPassphraseDialog(
            titleRes = R.string.fisi_vault_backup_export,
            onDismiss = { showExportDialog = false },
            onConfirm = { passphrase ->
                showExportDialog = false
                viewModel.exportBackup(passphrase) { bytes ->
                    val dir = File(context.cacheDir, "fisi-vault-backups").apply { mkdirs() }
                    val file = File(dir, "netzwerkzeug-vault-${System.currentTimeMillis()}.vaultbackup")
                    file.writeBytes(bytes)
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/octet-stream"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, null))
                }
            },
        )
    }

    val importBytes = pendingImportBytes
    if (importBytes != null) {
        BackupPassphraseDialog(
            titleRes = R.string.fisi_vault_backup_import,
            onDismiss = { pendingImportBytes = null },
            onConfirm = { passphrase ->
                viewModel.importBackup(importBytes, passphrase) { count ->
                    importedCount = count
                    pendingImportBytes = null
                }
            },
        )
    }

    importedCount?.let { count ->
        AlertDialog(
            onDismissRequest = { importedCount = null },
            title = { Text(stringResource(R.string.fisi_vault_backup_import)) },
            text = { Text(pluralStringResource(R.plurals.fisi_vault_backup_imported_count, count, count)) },
            confirmButton = {
                TextButton(onClick = { importedCount = null }) { Text(stringResource(R.string.fisi_action_cancel)) }
            },
        )
    }

    backupError?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::clearBackupError,
            title = { Text(stringResource(R.string.fisi_vault_backup_error_title)) },
            text = { Text(error) },
            confirmButton = {
                TextButton(onClick = viewModel::clearBackupError) { Text(stringResource(R.string.fisi_action_cancel)) }
            },
        )
    }
}

@Composable
private fun BackupPassphraseDialog(titleRes: Int, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it },
                label = { Text(stringResource(R.string.fisi_vault_backup_passphrase)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(passphrase) }, enabled = passphrase.isNotEmpty()) {
                Text(stringResource(titleRes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.fisi_action_cancel)) }
        },
    )
}

@Composable
private fun EditEntryDialog(
    entry: VaultEntry,
    onDismiss: () -> Unit,
    onConfirm: (label: String, username: String, password: String, fields: VaultFields) -> Unit,
) {
    var label by remember { mutableStateOf(entry.label) }
    var username by remember { mutableStateOf(entry.username) }
    var password by remember { mutableStateOf("") }
    var url by remember { mutableStateOf(entry.url) }
    var notes by remember { mutableStateOf(entry.notes) }
    var category by remember { mutableStateOf(entry.category) }
    var expiresDays by remember { mutableStateOf(remainingDaysText(entry.expiresAtMillis)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fisi_vault_edit_title)) },
        text = {
            Column {
                CredentialFields(
                    label = label,
                    onLabelChange = { label = it },
                    username = username,
                    onUsernameChange = { username = it },
                    password = password,
                    onPasswordChange = { password = it },
                )
                DetailFields(
                    url = url,
                    onUrlChange = { url = it },
                    category = category,
                    onCategoryChange = { category = it },
                    expiresDays = expiresDays,
                    onExpiresDaysChange = { expiresDays = it },
                    notes = notes,
                    onNotesChange = { notes = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val expiresAt = expiresDays.trim().toLongOrNull()?.takeIf { it > 0 }
                        ?.let { System.currentTimeMillis() + it * MILLIS_PER_DAY } ?: 0L
                    onConfirm(label, username, password, VaultFields(url, notes, category, expiresAt))
                },
                enabled = label.isNotBlank(),
            ) {
                Text(stringResource(R.string.fisi_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.fisi_action_cancel)) }
        },
    )
}

/** Restlaufzeit in Tagen als Text für das Feld; leer, wenn kein Ablaufdatum gesetzt ist. */
private fun remainingDaysText(expiresAtMillis: Long): String = if (expiresAtMillis <= 0L) {
    ""
} else {
    ((expiresAtMillis - System.currentTimeMillis()) / MILLIS_PER_DAY).coerceAtLeast(0).toString()
}

private const val MILLIS_PER_DAY = 86_400_000L

@Composable
private fun CredentialFields(
    label: String,
    onLabelChange: (String) -> Unit,
    username: String,
    onUsernameChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = label,
        onValueChange = onLabelChange,
        label = { Text(stringResource(R.string.fisi_vault_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = username,
        onValueChange = onUsernameChange,
        label = { Text(stringResource(R.string.fisi_vault_username)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = password,
        onValueChange = onPasswordChange,
        label = { Text(stringResource(R.string.fisi_vault_edit_password_hint)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DetailFields(
    url: String,
    onUrlChange: (String) -> Unit,
    category: String,
    onCategoryChange: (String) -> Unit,
    expiresDays: String,
    onExpiresDaysChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = url,
        onValueChange = onUrlChange,
        label = { Text(stringResource(R.string.fisi_vault_url)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = category,
        onValueChange = onCategoryChange,
        label = { Text(stringResource(R.string.fisi_vault_category)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = expiresDays,
        onValueChange = onExpiresDaysChange,
        label = { Text(stringResource(R.string.fisi_vault_expires_days)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = notes,
        onValueChange = onNotesChange,
        label = { Text(stringResource(R.string.fisi_vault_notes)) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun VaultEntryCard(
    entry: VaultEntry,
    revealedPassword: String?,
    onToggleReveal: () -> Unit,
    onCopy: (String) -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.label, style = MaterialTheme.typography.titleSmall)
                    if (entry.username.isNotBlank()) {
                        Text(
                            entry.username,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (entry.url.isNotBlank()) {
                        Text(
                            entry.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val details = listOfNotNull(
                        entry.category.ifBlank { null },
                        expiryLabel(entry.expiresAtMillis),
                    )
                    if (details.isNotEmpty()) {
                        Text(
                            details.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (entry.notes.isNotBlank()) {
                        Text(
                            entry.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onToggleReveal) {
                    Icon(
                        if (revealedPassword != null) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = stringResource(R.string.fisi_vault_reveal),
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.fisi_vault_edit_title))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.fisi_vault_delete_confirm))
                }
            }
            if (revealedPassword != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(
                        revealedPassword,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onCopy(revealedPassword) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.fisi_passwordgen_copy))
                    }
                }
            }
        }
    }
}

/** Ablaufzeile für die Karte; `null`, wenn kein Ablaufdatum gesetzt ist. */
@Composable
private fun expiryLabel(expiresAtMillis: Long): String? {
    if (expiresAtMillis <= 0L) return null
    val days = (expiresAtMillis - System.currentTimeMillis()) / 86_400_000L
    return if (days < 0) {
        stringResource(R.string.fisi_vault_expired)
    } else {
        pluralStringResource(R.plurals.fisi_vault_expires_in_days, days.toInt(), days)
    }
}
