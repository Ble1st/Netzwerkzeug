package de.ble1st.netzwerkzeug.scanner.ui

import androidx.compose.runtime.mutableIntStateOf
import de.ble1st.netzwerkzeug.ui.appViewModel

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.res.stringResource
import de.ble1st.netzwerkzeug.R
import de.ble1st.netzwerkzeug.scanner.cv.DocumentEdgeDetector
import de.ble1st.netzwerkzeug.scanner.cv.Quad
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val HANDLE_RADIUS_PX = 28f
private const val HANDLE_TOUCH_SLOP_PX = 96f

/**
 * Route-level entry point: reads the pending capture from the active [ScanSessionStore] (shared
 * across the capture -> corner-adjust -> filter-preview screens, see [CameraCaptureViewModel])
 * and hands it to [CornerAdjustContent]. Falls back to [onBack] if there's no pending capture —
 * e.g. process death mid-flow — the same way the DVD player bails out of its player route when
 * its held [android.hardware.usb.UsbDevice] is missing.
 */
@Composable
fun CornerAdjustScreen(
    onBack: () -> Unit,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CornerAdjustViewModel = appViewModel(),
) {
    val bitmap by viewModel.pendingCapture.collectAsState()
    val current = bitmap
    if (current == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    CornerAdjustContent(
        bitmap = current,
        onBack = onBack,
        onConfirm = { quad -> viewModel.onCornersConfirmed(current, quad, onConfirmed) },
        modifier = modifier,
    )
}

/**
 * Lets the user fine-tune (or, if detection failed, fully define) the document's four corners
 * before perspective correction. Corners are seeded from [DocumentEdgeDetector], falling back to
 * the full frame — the manual-adjust fallback the plan calls for is just "detection already
 * defaults to something draggable", not a separate mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CornerAdjustContent(
    bitmap: Bitmap,
    onBack: () -> Unit,
    onConfirm: (Quad) -> Unit,
    modifier: Modifier = Modifier,
) {
    var corners by remember(bitmap) { mutableStateOf<List<PointF>?>(null) }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    val debugContext = LocalContext.current

    LaunchedEffect(bitmap) {
        // Temporary while detection accuracy is being diagnosed against real photos rather than
        // guessed at (see connectias-scanner-architecture memory) — saves the exact raw capture
        // the detector saw, since it's otherwise never persisted anywhere. Remove once detection
        // is confirmed working.
        withContext(Dispatchers.IO) {
            runCatching {
                java.io.File(debugContext.cacheDir, "debug-last-capture.jpg").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)
                }
            }
        }
        corners = withContext(Dispatchers.Default) {
            (DocumentEdgeDetector.findDocumentQuad(bitmap) ?: Quad.fullFrame(bitmap.width, bitmap.height)).toList()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scanner_corner_adjust_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
        floatingActionButton = {
            corners?.let { current ->
                FloatingActionButton(onClick = { onConfirm(Quad.fromUnorderedPoints(current)) }) {
                    Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.scanner_corner_adjust_confirm))
                }
            }
        },
    ) { innerPadding ->
        val currentCorners = corners
        if (currentCorners == null) {
            Box(Modifier.padding(innerPadding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val density = LocalDensity.current
        BoxWithConstraints(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            val boxWidthPx = with(density) { maxWidth.toPx() }
            val boxHeightPx = with(density) { maxHeight.toPx() }
            val scale = minOf(boxWidthPx / bitmap.width, boxHeightPx / bitmap.height)
            val offsetX = (boxWidthPx - bitmap.width * scale) / 2f
            val offsetY = (boxHeightPx - bitmap.height * scale) / 2f

            fun toScreen(p: PointF) = Offset(offsetX + p.x * scale, offsetY + p.y * scale)
            fun toBitmap(o: Offset) = PointF(
                ((o.x - offsetX) / scale).coerceIn(0f, bitmap.width.toFloat()),
                ((o.y - offsetY) / scale).coerceIn(0f, bitmap.height.toFloat()),
            )

            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    // Keyed on the bitmap only (not on the corners themselves) so an in-progress
                    // drag isn't torn down and restarted every time a corner moves.
                    .pointerInput(bitmap) {
                        detectDragGestures(
                            onDragStart = { start ->
                                draggedIndex = corners.orEmpty().withIndex()
                                    .map { (i, p) -> i to (toScreen(p) - start).getDistance() }
                                    .filter { it.second < HANDLE_TOUCH_SLOP_PX }
                                    .minByOrNull { it.second }
                                    ?.first ?: -1
                            },
                            onDragEnd = { draggedIndex = -1 },
                            onDragCancel = { draggedIndex = -1 },
                        ) { change, _ ->
                            val index = draggedIndex
                            if (index >= 0) {
                                change.consume()
                                corners = corners.orEmpty().toMutableList().also {
                                    it[index] = toBitmap(change.position)
                                }
                            }
                        }
                    },
            ) {
                val screenPoints = currentCorners.map { toScreen(it) }
                val path = Path().apply {
                    moveTo(screenPoints[0].x, screenPoints[0].y)
                    for (i in 1 until screenPoints.size) lineTo(screenPoints[i].x, screenPoints[i].y)
                    close()
                }
                drawPath(path, color = Color(0xFF00E5FF), style = Stroke(width = 4f))
                screenPoints.forEach { drawCircle(color = Color(0xFF00E5FF), radius = HANDLE_RADIUS_PX, center = it) }
            }
        }
    }
}
