package de.ble1st.netzwerkzeug.tools.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import de.ble1st.netzwerkzeug.tools.crypto.CertificateDetails

/**
 * Zertifikatswerkzeuge jenseits des reinen Erzeugens: PKCS#10-Antrag für eine fremde CA, Import
 * vorhandener Zertifikate/Schlüssel (PEM oder PKCS#12) und Zurückziehungsprüfung über OCSP/CRL.
 */
@Composable
fun CertificateToolsSection(
    uiState: CertificateGeneratorUiState,
    viewModel: CertificateGeneratorViewModel,
) {
    CsrSection(uiState = uiState, viewModel = viewModel)
    Divider()
    ImportSection(uiState = uiState, viewModel = viewModel)
    Divider()
    StatusSection(uiState = uiState, viewModel = viewModel)
}

@Composable
private fun Divider() {
    Spacer(Modifier.height(16.dp))
    HorizontalDivider()
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SectionHeader(title: String, hint: String) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(
        hint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun CsrSection(uiState: CertificateGeneratorUiState, viewModel: CertificateGeneratorViewModel) {
    val context = LocalContext.current
    SectionHeader(
        stringResource(R.string.fisi_certgen_csr_title),
        stringResource(R.string.fisi_certgen_csr_hint),
    )
    Row {
        Button(onClick = viewModel::generateCsr, enabled = uiState.canGenerate) {
            Text(stringResource(R.string.fisi_certgen_csr_generate))
        }
        uiState.csr?.let { csr ->
            val name = uiState.commonName
            TextButton(onClick = { sharePemFile(context, "antrag-$name.csr", csr.csrPem) }) {
                Text(stringResource(R.string.fisi_certgen_csr_share))
            }
            TextButton(onClick = { sharePemFile(context, "antrag-$name.key", csr.privateKeyPem) }) {
                Text(stringResource(R.string.fisi_certgen_share_key))
            }
        }
    }
}

@Composable
private fun ImportSection(uiState: CertificateGeneratorUiState, viewModel: CertificateGeneratorViewModel) {
    val context = LocalContext.current
    var pemText by remember { mutableStateOf("") }
    var pendingP12 by remember { mutableStateOf<ByteArray?>(null) }
    val p12Picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { selected ->
            context.contentResolver.openInputStream(selected)?.use { pendingP12 = it.readBytes() }
        }
    }

    SectionHeader(
        stringResource(R.string.fisi_certgen_import_title),
        stringResource(R.string.fisi_certgen_import_hint),
    )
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
        ImportedDetails(
            details = imported.details,
            onShareKey = imported.privateKeyPem?.let { key ->
                { sharePemFile(context, "zertifikat.key", key) }
            },
            onClear = viewModel::clearImported,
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

@Composable
private fun ImportedDetails(details: CertificateDetails, onShareKey: (() -> Unit)?, onClear: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(details.subject, style = MaterialTheme.typography.bodyMedium)
            DetailLine(R.string.fisi_certgen_import_issuer, details.issuer)
            DetailLine(R.string.fisi_certgen_import_validity, details.validFrom, details.validUntil)
            DetailLine(R.string.fisi_certgen_import_key, details.keyInfo, details.signatureAlgorithm)
            DetailLine(R.string.fisi_certgen_import_san, details.sans.joinToString().ifBlank { "–" })
            DetailLine(R.string.fisi_certgen_import_sha256, details.sha256Fingerprint)
            onShareKey?.let { share ->
                TextButton(onClick = share) { Text(stringResource(R.string.fisi_certgen_share_key)) }
            }
            TextButton(onClick = onClear) { Text(stringResource(R.string.fisi_action_cancel)) }
        }
    }
}

@Composable
private fun DetailLine(@StringRes titleRes: Int, vararg values: String) {
    Text(stringResource(titleRes, *values), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun StatusSection(uiState: CertificateGeneratorUiState, viewModel: CertificateGeneratorViewModel) {
    SectionHeader(
        stringResource(R.string.fisi_certgen_status_title),
        stringResource(R.string.fisi_certgen_status_hint),
    )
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
}
