package de.ble1st.netzwerkzeug.scanner.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.scanner.cv.FilterMode
import de.ble1st.netzwerkzeug.scanner.cv.ImageFilters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Route-level entry point: reads the pending corrected page from the shared [ScanSessionStore]
 * and hands it to [FilterPreviewContent]. Falls back to [onBack] if it's missing (see
 * [CornerAdjustScreen]'s equivalent fallback for why).
 */
@Composable
fun FilterPreviewScreen(
    onBack: () -> Unit,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FilterPreviewViewModel = appViewModel(),
) {
    val bitmap by viewModel.pendingCorrected.collectAsState()
    val current = bitmap
    if (current == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    FilterPreviewContent(
        correctedBitmap = current,
        onBack = onBack,
        onConfirm = { filtered, mode ->
            viewModel.onConfirmed(filtered, mode)
            onConfirmed()
        },
        modifier = modifier,
    )
}

/** Shown after perspective correction: lets the user flip between [FilterMode]s before the page is accepted into the session. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterPreviewContent(
    correctedBitmap: Bitmap,
    onBack: () -> Unit,
    onConfirm: (Bitmap, FilterMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedMode by remember(correctedBitmap) { mutableStateOf(FilterMode.DOCUMENT_BW) }
    var previewBitmap by remember(correctedBitmap) { mutableStateOf(correctedBitmap) }
    var isProcessing by remember { mutableStateOf(false) }

    LaunchedEffect(correctedBitmap, selectedMode) {
        isProcessing = true
        previewBitmap = withContext(Dispatchers.Default) { ImageFilters.apply(correctedBitmap, selectedMode) }
        isProcessing = false
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scanner_filter_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onConfirm(previewBitmap, selectedMode) }) {
                Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.scanner_filter_confirm))
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                if (isProcessing) CircularProgressIndicator()
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(FilterMode.entries) { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        label = { Text(filterModeLabel(mode)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun filterModeLabel(mode: FilterMode): String = when (mode) {
    FilterMode.PHOTO -> stringResource(R.string.scanner_filter_photo)
    FilterMode.DOCUMENT_BW -> stringResource(R.string.scanner_filter_document)
    FilterMode.GRAYSCALE -> stringResource(R.string.scanner_filter_grayscale)
    FilterMode.WHITEBOARD -> stringResource(R.string.scanner_filter_whiteboard)
}
