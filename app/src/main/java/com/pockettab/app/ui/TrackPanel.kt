// 音轨面板：每条音轨的 独奏 / 静音 / 音量 / 显示隐藏
@file:OptIn(ExperimentalMaterial3Api::class)

package com.pockettab.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pockettab.app.AppViewModel

@Composable
fun TrackPanel(viewModel: AppViewModel) {
    ModalBottomSheet(onDismissRequest = { viewModel.showTrackPanel = false }) {
        Text(
            "音轨",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        LazyColumn(Modifier.heightIn(max = 420.dp)) {
            items(viewModel.trackItems, key = { it.index }) { item ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(
                                item.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                            )
                            // 自动增益标注（吉他/鼓轨初始音量已按比例放大）
                            if (item.gainLabel != null) {
                                Text(
                                    item.gainLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        // 独奏：只响这一轨
                        FilterChip(
                            selected = item.solo,
                            onClick = { viewModel.toggleTrackSolo(item.index) },
                            label = { Text("独奏") },
                            modifier = Modifier.width(72.dp),
                        )
                        // 静音
                        FilterChip(
                            selected = item.muted,
                            onClick = { viewModel.toggleTrackMute(item.index) },
                            label = { Text("静音") },
                            modifier = Modifier.width(72.dp),
                        )
                        // 显示/隐藏该轨
                        IconButton(onClick = { viewModel.toggleTrackVisible(item.index) }) {
                            Icon(
                                if (item.visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (item.visible) "隐藏音轨" else "显示音轨",
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("音量", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = item.volumePct / 100f,
                            onValueChange = { viewModel.setTrackVolume(item.index, (it * 100).toInt()) },
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                        Text("${item.volumePct}%", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
