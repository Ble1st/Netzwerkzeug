package de.ble1st.netzwerkzeug.tools.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.ble1st.netzwerkzeug.tools.data.SavedTarget

/** Favorites row shared by Ping/PortScan/WakeOnLan — same target shape, same UX, so one composable
 * for all three rather than three near-identical ones. */
@Composable
fun SavedTargetsRow(
    targets: List<SavedTarget>,
    onSelect: (SavedTarget) -> Unit,
    onDelete: (SavedTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (targets.isEmpty()) return
    LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(targets, key = { it.id }) { target ->
            InputChip(
                selected = false,
                onClick = { onSelect(target) },
                label = { Text(target.label) },
                trailingIcon = {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(InputChipDefaults.IconSize).clickable { onDelete(target) },
                    )
                },
            )
        }
    }
}
