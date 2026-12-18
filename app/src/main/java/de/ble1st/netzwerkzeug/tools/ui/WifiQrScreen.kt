package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.tools.net.WifiSecurityType
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiQrScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WifiQrViewModel = appViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fisi_tool_wifiqr_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ReportPdfAction(
                        "WLAN-QR ${uiState.ssid}",
                        enabled = uiState.ssid.isNotBlank(),
                    ) { wifiQrReportLines(uiState) }
                },
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(16.dp).fillMaxSize()) {
            OutlinedTextField(
                value = uiState.ssid,
                onValueChange = viewModel::setSsid,
                label = { Text(stringResource(R.string.fisi_wifiqr_ssid)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WifiSecurityType.entries.forEach { type ->
                    FilterChip(
                        selected = uiState.security == type,
                        onClick = { viewModel.setSecurity(type) },
                        label = { Text(type.label) },
                    )
                }
            }
            if (uiState.security != WifiSecurityType.NONE) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = uiState.password,
                    onValueChange = viewModel::setPassword,
                    label = { Text(stringResource(R.string.fisi_wifiqr_password)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(16.dp))
            uiState.qrBitmap?.let { bitmap ->
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.fisi_tool_wifiqr_title),
                    modifier = Modifier.size(256.dp),
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = { shareQrBitmap(context, bitmap) }) {
                    Text(stringResource(R.string.fisi_wifiqr_share))
                }
            }
        }
    }
}

private fun shareQrBitmap(context: Context, bitmap: Bitmap) {
    val dir = File(context.cacheDir, "fisi-qr").apply { mkdirs() }
    val file = File(dir, "wifi-qr-${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, null))
}
