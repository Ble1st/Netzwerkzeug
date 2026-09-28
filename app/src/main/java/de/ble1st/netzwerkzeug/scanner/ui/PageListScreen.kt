package de.ble1st.netzwerkzeug.scanner.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.scanner.data.PdfQuality
import de.ble1st.netzwerkzeug.scanner.session.CapturedPage

/** The in-progress session: reorder/delete pages, add another, or finish into an exported document. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageListScreen(
    onBack: () -> Unit,
    onAddPage: () -> Unit,
    onOpenNetworkScan: () -> Unit,
    onFinished: (documentId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PageListViewModel = appViewModel(),
) {
    val pages by viewModel.pages.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val quality by viewModel.quality.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(pluralStringResource(R.plurals.scanner_pagelist_title, pages.size, pages.size)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
        floatingActionButton = {
            if (pages.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.finish(onFinished) },
                    icon = {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Check, contentDescription = null)
                        }
                    },
                    text = { Text(stringResource(if (isSaving) R.string.scanner_pagelist_saving else R.string.scanner_pagelist_finish)) },
                )
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            // Kept at the top, always visible, rather than pinned to the bottom of the column —
            // a bottom-pinned button there previously ended up sitting right behind the system
            // navigation bar on gesture-nav devices, effectively invisible/untappable. The FAB
            // below (system-inset-aware by construction) is the right place for a bottom action;
            // this one isn't, so it moved.
            Button(
                onClick = onAddPage,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Filled.AddAPhoto, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.scanner_pagelist_add_page))
            }
            OutlinedButton(
                onClick = onOpenNetworkScan,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Filled.Print, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.scanner_pagelist_add_network_scan))
            }
            if (pages.isNotEmpty()) {
                QualitySelector(
                    selected = quality,
                    onSelect = viewModel::selectQuality,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (pages.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.scanner_pagelist_empty))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(pages) { index, page ->
                        PageRow(
                            index = index,
                            page = page,
                            isFirst = index == 0,
                            isLast = index == pages.lastIndex,
                            onMoveUp = { viewModel.moveUp(page.id) },
                            onMoveDown = { viewModel.moveDown(page.id) },
                            onDelete = { viewModel.removePage(page.id) },
                            onRotate = { viewModel.rotatePage(page.id, 90) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QualitySelector(selected: PdfQuality, onSelect: (PdfQuality) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(stringResource(R.string.scanner_pagelist_quality_title), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            PdfQuality.entries.forEach { option ->
                FilterChip(
                    selected = selected == option,
                    onClick = { onSelect(option) },
                    label = { Text(qualityLabel(option)) },
                )
            }
        }
    }
}

@Composable
private fun qualityLabel(quality: PdfQuality): String = when (quality) {
    PdfQuality.HIGH -> stringResource(R.string.scanner_pagelist_quality_high)
    PdfQuality.MEDIUM -> stringResource(R.string.scanner_pagelist_quality_medium)
    PdfQuality.SMALL -> stringResource(R.string.scanner_pagelist_quality_small)
}

@Composable
private fun PageRow(
    index: Int,
    page: CapturedPage,
    isFirst: Boolean,
    isLast: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onRotate: () -> Unit,
) {
    var showZoom by remember { mutableStateOf(false) }
    if (showZoom) {
        // Full-resolution decode only happens on demand, when the user actually opens the zoom
        // dialog — the thumbnail below never needs more than a downsampled copy.
        val fullBitmap = remember(page.imageFile.path) { BitmapFactory.decodeFile(page.imageFile.path) }
        fullBitmap?.let { ZoomableImageDialog(bitmap = it, onDismiss = { showZoom = false }) }
    }

    val density = LocalDensity.current
    val thumbnail = remember(page.imageFile.path) {
        val thumbnailPx = with(density) { 64.dp.roundToPx() }
        decodeSampledBitmap(page.imageFile, thumbnailPx, thumbnailPx)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            thumbnail?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showZoom = true },
                )
            }
            Text(
                stringResource(R.string.scanner_pagelist_page_number, index + 1),
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            IconButton(onClick = onRotate) {
                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = stringResource(R.string.scanner_pagelist_rotate))
            }
            IconButton(onClick = onMoveUp, enabled = !isFirst) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.scanner_pagelist_move_up))
            }
            IconButton(onClick = onMoveDown, enabled = !isLast) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.scanner_pagelist_move_down))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.scanner_pagelist_delete))
            }
        }
    }
}
