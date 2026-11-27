// 主页：打开文件 / 内置示例 / 音源管理 / 最近打开
@file:OptIn(ExperimentalMaterial3Api::class)

package com.pockettab.app.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pockettab.app.AppViewModel
import com.pockettab.app.data.SoundfontSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: AppViewModel,
    onPickScoreFile: () -> Unit,
    onPickSoundfont: () -> Unit,
    padding: androidx.compose.foundation.layout.PaddingValues,
) {
    Column(
        modifier = Modifier
            .padding(padding)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Icon(
            Icons.Filled.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.height(64.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text("PocketTab", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Guitar Pro 曲谱阅读与播放",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))

        Button(
            onClick = onPickScoreFile,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("打开 GP 曲谱文件")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { viewModel.openDemoScore() },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text("打开内置示例")
        }

        Spacer(Modifier.height(28.dp))
        SoundfontCard(viewModel, onPickSoundfont)

        Spacer(Modifier.height(28.dp))
        if (viewModel.recents.isNotEmpty()) {
            Text(
                "最近打开",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth(),
            )
            viewModel.recents.forEach { item ->
                ListItem(
                    headlineContent = { Text(item.name, maxLines = 1) },
                    supportingContent = {
                        Text(
                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                                .format(Date(item.time))
                        )
                    },
                    trailingContent = {
                        IconButton(onClick = { viewModel.removeRecent(item) }) {
                            Icon(Icons.Filled.Close, contentDescription = "删除记录")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.openFile(Uri.parse(item.uri)) },
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "核心由 alphaTab (MPL-2.0) 驱动 · 音源：sonivox (Apache-2.0)、" +
                "GeneralUser GS (© S. Christian Collins)、MS Basic / MuseScore General (MuseScore)、" +
                "FluidR3 (Frank Wen, CC)",
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 音源选择卡片：四个内置音源 + 自定义导入，切换立即生效 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundfontCard(viewModel: AppViewModel, onPickSoundfont: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("音源", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "当前：${viewModel.soundfontSource.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "内置四个音源可随时切换（GeneralUser GS 约 30MB、MS Basic 约 40MB、" +
                    "FluidR3 约 148MB，吉他与鼓组音色依次更丰满），切换后立即生效。" +
                    "也可以导入自己的 sf2/sf3/zip 音源文件。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoundfontSource.entries.forEach { source ->
                    FilterChip(
                        selected = viewModel.soundfontSource == source,
                        enabled = source != SoundfontSource.LOCAL_FILE || viewModel.hasLocalSoundfont,
                        onClick = { viewModel.chooseSoundfontSource(source) },
                        label = { Text(source.label) },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onPickSoundfont) { Text("导入自定义音源（sf2/sf3/zip）") }
        }
    }
}
