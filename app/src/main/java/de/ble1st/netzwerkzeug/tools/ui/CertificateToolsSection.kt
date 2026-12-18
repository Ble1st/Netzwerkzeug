package de.ble1st.netzwerkzeug.tools.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R

/**
 * Zertifikatswerkzeuge jenseits des reinen Erzeugens: PKCS#10-Antrag für eine fremde CA, Import
 * vorhandener Zertifikate/Schlüssel (PEM oder PKCS#12) und Zurückziehungsprüfung über OCSP/CRL.
 */
@Composable
fun CertificateToolsSection(
    uiState: CertificateGeneratorUiState,
    viewModel: CertificateGeneratorViewModel,
) {
    val context = LocalContext.current
    var pemText by remember { mutableStateOf("") }
    var pendingP12 by remember { mutableStateOf<ByteArray?>(null) }

    val p12Picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { selected ->
            context.contentResolver.openInputStream(selected)?.use { pendingP12 = it.readBytes() }
        }
    }

    Spacer(Modifier.height(16.dp))
    HorizontalDivider()
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.fisi_certgen_csr_title), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.fisi_certgen_csr_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    Row {
        Button(onClick = viewModel::generateCsr, enabled = uiState.canGenerate) {
            Text(stringResource(R.string.fisi_certgen_csr_generate))
        }
        uiState.csr?.let { csr ->
            Spacer(Modifier.padding(start = 8.dp))
            TextButton(onClick = {
                sharePemFile(context, "antrag-${uiState.commonName}.csr", csr.csrPem)
            }) {
                Text(stringResource(R.string.fisi_certgen_csr_share))
            }
            TextButton(onClick = {
                sharePemFile(context, "antrag-${uiState.commonName}.key", csr.privateKeyPem)
            }) {
                Text(stringResource(R.string.fisi_certgen_share_key))
            }
        }
    }

    Spacer(Modifier.height(16.dp))
    HorizontalDivider()
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.fisi_certgen_import_title), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.fisi_certgen_import_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = pemText,
        onValueChange = { pemText = it },
        label = { Text(stringResource(R.string.fisi_certgen_import_pem_label)) },
        minLines = 3,
        maxLines = 6,
        modifier = Modifier.fillMaxWidth(),
    )
    Row {
        Button(onClick = { viewModel.importPemText(pemText) }, enabled = pemText.isNotBlank()) {
            Text(stringResource(R.string.fisi_certgen_import_pem_action))
        }
        Spacer(Modifier.padding(start = 8.dp))
        TextButton(onClick = { p12Picker.launch(arrayOf("*/*")) }) {
            Text(stringResource(R.string.fisi_certgen_import_p12_action))
        }
    }

    uiState.importError?.let { error ->
        Spacer(Modifier.height(8.dp))
        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }

    uiState.imported?.let { imported ->
        Spacer(Modifier.height(8.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                val details = imported.details
                Text(details.subject, style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.fisi_certgen_import_issuer, details.issuer),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.fisi_certgen_import_validity, details.validFrom, details.validUntil),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.fisi_certgen_import_key, details.keyInfo, details.signatureAlgorithm),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.fisi_certgen_import_san, details.sans.joinToString().ifBlank { "–" }),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.fisi_certgen_import_sha256, details.sha256Fingerprint),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (imported.privateKeyPem != null) {
                    TextButton(onClick = {
                        sharePemFile(context, "zertifikat.key", imported.privateKeyPem)
                    }) {
                        Text(stringResource(R.string.fisi_certgen_share_key))
                    }
                }
                TextButton(onClick = viewModel::clearImported) {
                    Text(stringResource(R.string.fisi_action_cancel))
                }
            }
        }
    }

    Spacer(Modifier.height(16.dp))
    HorizontalDivider()
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.fisi_certgen_status_title), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.fisi_certgen_status_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = viewModel::checkStatus,
        enabled = !uiState.isCheckingStatus && (uiState.imported != null || uiState.result != null),
    ) {
        Text(stringResource(R.string.fisi_certgen_status_action))
    }
    uiState.status?.let { status ->
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.fisi_certgen_status_result, status.source, status.detail),
            style = MaterialTheme.typography.bodySmall,
        )
    }

    pendingP12?.let { bytes ->
        Pkcs12PasswordDialog(
            onDismiss = { pendingP12 = null },
            onConfirm = { password ->
                viewModel.importPkcs12(bytes, password)
                pendingP12 = null
            },
        )
    }
}
