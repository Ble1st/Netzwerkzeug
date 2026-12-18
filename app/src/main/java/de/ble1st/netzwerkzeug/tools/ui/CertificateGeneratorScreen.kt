package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.tools.crypto.CertKeyAlgorithm
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CertificateGeneratorScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CertificateGeneratorViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_certgen_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ReportPdfAction(
                        "Zertifikat ${uiState.commonName}",
                        enabled = uiState.commonName.isNotBlank(),
                    ) { certificateGeneratorReportLines(uiState) }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            OutlinedTextField(
                value = uiState.commonName,
                onValueChange = viewModel::setCommonName,
                label = { Text(stringResource(R.string.fisi_certgen_common_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.sansText,
                onValueChange = viewModel::setSansText,
                label = { Text(stringResource(R.string.fisi_certgen_sans)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.validityDaysText,
                onValueChange = viewModel::setValidityDaysText,
                label = { Text(stringResource(R.string.fisi_certgen_validity_days)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.fisi_certgen_key_algorithm), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CertKeyAlgorithm.entries.forEach { algorithm ->
                    FilterChip(
                        selected = uiState.keyAlgorithm == algorithm,
                        onClick = { viewModel.setKeyAlgorithm(algorithm) },
                        label = { Text(algorithm.label) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            RootCaSection(uiState = uiState, viewModel = viewModel, context = context)
            CertificateToolsSection(uiState = uiState, viewModel = viewModel)

            Spacer(Modifier.height(16.dp))
            Button(onClick = { viewModel.generate() }, enabled = uiState.canGenerate) {
                Text(stringResource(R.string.fisi_certgen_generate))
            }

            uiState.error?.let { error ->
                Spacer(Modifier.height(8.dp))
                Text(error, color = MaterialTheme.colorScheme.error)
            }

            uiState.result?.let { result ->
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.fisi_certgen_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(stringResource(R.string.fisi_certgen_cert_label), style = MaterialTheme.typography.titleSmall)
                        Text(
                            result.certPem,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { sharePemFile(context, "certificate.crt", result.certPem) }) {
                            Text(stringResource(R.string.fisi_certgen_share_cert))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(stringResource(R.string.fisi_certgen_key_label), style = MaterialTheme.typography.titleSmall)
                        Text(
                            result.privateKeyPem,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { sharePemFile(context, "private.key", result.privateKeyPem) }) {
                            Text(stringResource(R.string.fisi_certgen_share_key))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                var showP12Dialog by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { showP12Dialog = true }) {
                    Text(stringResource(R.string.fisi_certgen_export_p12))
                }
                if (showP12Dialog) {
                    Pkcs12PasswordDialog(
                        onDismiss = { showP12Dialog = false },
                        onConfirm = { password ->
                            showP12Dialog = false
                            viewModel.exportPkcs12(password)?.let { bytes ->
                                shareBytes(context, "certificate.p12", "application/x-pkcs12", bytes)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RootCaSection(
    uiState: CertificateGeneratorUiState,
    viewModel: CertificateGeneratorViewModel,
    context: Context,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(stringResource(R.string.fisi_certgen_ca_title), style = MaterialTheme.typography.titleSmall)
            val caRoot = uiState.caRoot
            if (caRoot == null) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = uiState.rootCaCommonName,
                    onValueChange = viewModel::setRootCaCommonName,
                    label = { Text(stringResource(R.string.fisi_certgen_ca_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = viewModel::createRootCa,
                    enabled = !uiState.isCreatingRootCa && uiState.rootCaCommonName.isNotBlank(),
                ) {
                    Text(stringResource(R.string.fisi_certgen_ca_create))
                }
            } else {
                Spacer(Modifier.height(4.dp))
                Text(caRoot.commonName, style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.fisi_certgen_ca_sign_toggle), modifier = Modifier.weight(1f))
                    Switch(checked = uiState.signWithCa, onCheckedChange = viewModel::setSignWithCa)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { sharePemFile(context, "root-ca.crt", caRoot.certPem) }) {
                        Text(stringResource(R.string.fisi_certgen_ca_export))
                    }
                    OutlinedButton(onClick = viewModel::deleteRootCa) {
                        Text(stringResource(R.string.fisi_certgen_ca_delete))
                    }
                }
            }
        }
    }
}

@Composable
internal fun Pkcs12PasswordDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fisi_certgen_p12_password_title)) },
        text = {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.fisi_certgen_p12_password_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(password) }, enabled = password.isNotEmpty()) {
                Text(stringResource(R.string.fisi_certgen_export_p12))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.fisi_action_cancel)) }
        },
    )
}

/** Writes [content] into `cacheDir/fisi-certs/[fileName]` and hands it to the system share sheet
 * via the app FileProvider — the private-key PEM
 * necessarily sits in plaintext in this cache file until the user shares or the app clears its
 * cache, same tradeoff the scanner module accepts for its PDF exports. */
internal fun sharePemFile(context: Context, fileName: String, content: String) {
    val dir = File(context.cacheDir, "fisi-certs").apply { mkdirs() }
    val file = File(dir, fileName)
    file.writeText(content)
    shareFile(context, file, "application/x-pem-file")
}

/** Byte-writing counterpart of [sharePem], for the binary PKCS#12 keystore export. */
private fun shareBytes(context: Context, fileName: String, mimeType: String, bytes: ByteArray) {
    val dir = File(context.cacheDir, "fisi-certs").apply { mkdirs() }
    val file = File(dir, fileName)
    file.writeBytes(bytes)
    shareFile(context, file, mimeType)
}

private fun shareFile(context: Context, file: File, mimeType: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, null))
}
