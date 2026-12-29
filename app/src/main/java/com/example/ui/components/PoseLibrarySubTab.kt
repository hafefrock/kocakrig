package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.SavedPose
import com.example.ui.theme.TextSecondary

@Composable
internal fun PoseLibrarySubTab(
    poses: List<SavedPose>,
    chName: String,
    onSave: () -> Unit,
    onApply: (SavedPose) -> Unit,
    onDelete: (String) -> Unit,
) {
    StudioChip(
        label = "+ Simpan pose $chName",
        selected = true,
        onClick = onSave,
        modifier = Modifier.fillMaxWidth(),
        tag = "save_pose_button",
    )

    if (poses.isEmpty()) {
        Text(
            text = "Belum ada pose tersimpan. Atur sendi dan raut wajah tokoh, lalu simpan.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        poses.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rowItems.forEach { item ->
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StudioChip(
                            label = item.name,
                            selected = false,
                            onClick = { onApply(item) },
                            modifier = Modifier.weight(1f),
                            tag = "pose_${item.id}",
                        )
                        IconButton(onClick = { onDelete(item.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus ${item.name}",
                                tint = TextSecondary,
                            )
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Column(modifier = Modifier.weight(1f)) {}
                }
            }
        }
    }
}
