package com.filelens.commander.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.com.filelens.R

@Composable
fun SelectionBar(
    selectedCount: Int,
    canCompare: Boolean,
    onClear: () -> Unit,
    onCompare: () -> Unit,
    canSingleRename: Boolean = false,
    onSingleRename: () -> Unit = {},
    canBatchRename: Boolean = false,
    onBatchRename: () -> Unit = {},
    canMoveToVault: Boolean = false,
    onMoveToVault: () -> Unit = {},
    canShare: Boolean = false,
    onShare: () -> Unit = {},
    canDelete: Boolean = false,
    onDelete: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Slide-in pill: gives the user a visible action surface the moment they
    // long-press an item. On phones it is the only touch path to actions on
    // the selection, so the common ones (share, delete, rename) live here.
    // Icon buttons keep five actions on one row of a narrow screen; each has a
    // content description for TalkBack.
    AnimatedVisibility(
        visible = selectedCount > 0,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_clear_selection), tint = MaterialTheme.colorScheme.primary)
            }
            Text(
                text = pluralStringResource(R.plurals.plural_selected_count, selectedCount, selectedCount),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (canShare) {
                SelectionAction(Icons.Filled.Share, stringResource(R.string.action_share), onShare)
            }
            if (canDelete) {
                SelectionAction(Icons.Filled.Delete, stringResource(R.string.action_delete), onDelete)
            }
            if (canSingleRename || canBatchRename) {
                SelectionAction(Icons.Filled.DriveFileRenameOutline, stringResource(R.string.action_rename)) {
                    if (canBatchRename) onBatchRename() else onSingleRename()
                }
            }
            if (canMoveToVault) {
                SelectionAction(Icons.Filled.Lock, stringResource(R.string.selection_action_vault), onMoveToVault)
            }
            if (canCompare) {
                SelectionAction(Icons.Filled.Compare, stringResource(R.string.action_compare), onCompare)
            } else if (!canBatchRename && !canSingleRename && !canShare && !canDelete) {
                Text(
                    text = stringResource(R.string.selection_hint_select_two),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SelectionAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
    }
}
