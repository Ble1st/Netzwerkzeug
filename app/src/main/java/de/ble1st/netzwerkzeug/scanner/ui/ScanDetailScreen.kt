package de.ble1st.netzwerkzeug.scanner.ui

import de.ble1st.netzwerkzeug.ui.appViewModel

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.scanner.cv.FilterMode
import de.ble1st.netzwerkzeug.scanner.data.OcrStatus
import de.ble1st.netzwerkzeug.scanner.data.ScannedPageEntity
import android.graphics.BitmapFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanDetailScreen(
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onAddPages: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScanDetailViewModel = appViewModel(),
) {
    val document by viewModel.document.collectAsState()
    val isOcrProcessing = document?.document?.ocrStatus in setOf(OcrStatus.PENDING.name, OcrStatus.RUNNING.name)
    val context = LocalContext.current
    val resources = LocalResources.current
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var pendingDeletePageId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(document?.document?.title.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        viewModel.startAddingPages()
                        onAddPages()
                    }) {
                        Icon(Icons.Filled.AddAPhoto, contentDescription = stringResource(R.string.scanner_detail_add_pages))
                    }
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.scanner_detail_rename))
                    }
                    IconButton(onClick = viewModel::runOcr, enabled = !isOcrProcessing) {
                        if (isOcrProcessing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.TextFields, contentDescription = stringResource(R.string.scanner_detail_run_ocr))
                        }
                    }
                    IconButton(onClick = { viewModel.print(context) }) {
                        Icon(Icons.Filled.Print, contentDescription = stringResource(R.string.scanner_detail_print))
                    }
                    IconButton(onClick = {
                        viewModel.shareUri()?.let { uri ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(shareIntent, resources.getString(R.string.scanner_detail_share_chooser_title)),
                            )
                        }
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.scanner_detail_share))
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.scanner_detail_delete))
                    }
                },
            )
        },
    ) { innerPadding ->
        val pages = document?.pages.orEmpty()
        LazyColumn(
            modifier = Modifier.padding(innerPadding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(pages, key = { it.id }) { page ->
                val index = pages.indexOf(page)
                PageThumbnail(
                    page = page,
                    isFirst = index == 0,
                    isLast = index == pages.lastIndex,
                    onMoveUp = { viewModel.reorderPages(movedIds(pages, page.id, -1)) },
                    onMoveDown = { viewModel.reorderPages(movedIds(pages, page.id, +1)) },
                    onRotate = { viewModel.rotatePage(page.id) },
                    onFilterSelected = { mode -> viewModel.changePageFilter(page.id, mode) },
                    onDelete = { pendingDeletePageId = page.id },
                    onShare = {
                        val uri = viewModel.pageImageUri(page)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/jpeg"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, null))
                    },
                )
            }
        }
    }

    if (showRenameDialog) {
        RenameDialog(
            initialTitle = document?.document?.title.orEmpty(),
            onDismiss = { showRenameDialog = false },
            onConfirm = { title ->
                viewModel.rename(title)
                showRenameDialog = false
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.scanner_detail_delete_confirm_title)) },
            text = { Text(stringResource(R.string.scanner_detail_delete_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.delete(onDeleted)
                }) { Text(stringResource(R.string.scanner_detail_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.scanner_action_cancel)) }
            },
        )
    }

    pendingDeletePageId?.let { pageId ->
        AlertDialog(
            onDismissRequest = { pendingDeletePageId = null },
            title = { Text(stringResource(R.string.scanner_detail_delete_page_confirm_title)) },
            text = { Text(stringResource(R.string.scanner_detail_delete_page_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePage(pageId)
                    pendingDeletePageId = null
                }) { Text(stringResource(R.string.scanner_detail_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePageId = null }) { Text(stringResource(R.string.scanner_action_cancel)) }
            },
        )
    }
}

/** Builds the new full ordering of page ids after moving [pageId] one slot in [direction]
 * (-1 = up, +1 = down) within [pages]' current order — [ScanDetailViewModel.reorderPages] just
 * needs the resulting id list, not the delta itself. */
private fun movedIds(pages: List<ScannedPageEntity>, pageId: Long, direction: Int): List<Long> {
    val ids = pages.map { it.id }.toMutableList()
    val index = ids.indexOf(pageId)
    val target = index + direction
    if (index < 0 || target < 0 || target >= ids.size) return ids
    ids.add(target, ids.removeAt(index))
    return ids
}

@Composable
private fun RenameDialog(initialTitle: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var title by remember { mutableStateOf(initialTitle) }
    LaunchedEffect(initialTitle) { title = initialTitle }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.scanner_detail_rename)) },
        text = {
            OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true)
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(title) }) { Text(stringResource(R.string.scanner_action_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.scanner_action_cancel)) }
        },
    )
}

@Composable
private fun PageThumbnail(
    page: ScannedPageEntity,
    isFirst: Boolean,
    isLast: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRotate: () -> Unit,
    onFilterSelected: (FilterMode) -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
) {
    val bitmap = remember(page.imageFilePath) { BitmapFactory.decodeFile(page.imageFilePath) }
    var showZoom by remember { mutableStateOf(false) }
    if (showZoom && bitmap != null) {
        ZoomableImageDialog(bitmap = bitmap, onDismiss = { showZoom = false })
    }
    Column {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().height(300.dp).clickable { showZoom = true },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            IconButton(onClick = onMoveUp, enabled = !isFirst) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.scanner_pagelist_move_up))
            }
            IconButton(onClick = onMoveDown, enabled = !isLast) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.scanner_pagelist_move_down))
            }
            IconButton(onClick = onRotate) {
                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = stringResource(R.string.scanner_pagelist_rotate))
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.scanner_detail_share_page))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.scanner_pagelist_delete))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterMode.entries.forEach { mode ->
                FilterChip(
                    selected = page.filterMode == mode.name,
                    onClick = { onFilterSelected(mode) },
                    label = { Text(mode.name) },
                )
            }
        }
        val text = page.ocrText
        if (!text.isNullOrBlank()) {
            Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                SelectionContainer {
                    Text(
                        text = text,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}
