// 曲谱页：alphaTab 渲染区 + 播放控制条（横竖屏两套布局）
@file:OptIn(kotlin.contracts.ExperimentalContracts::class, kotlin.ExperimentalUnsignedTypes::class)

package com.pockettab.app.ui

import alphaTab.AlphaTabView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Start
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pockettab.app.AppViewModel

@Composable
fun ScoreScreen(
    viewModel: AppViewModel,
    isLandscape: Boolean,
    padding: PaddingValues,
) {
    Column(
        Modifier
            .padding(padding)
            .fillMaxSize()
    ) {
        // 竖屏显示标题栏；横屏隐藏，把纵向空间留给曲谱
        if (!isLandscape) {
            TopBarRow(viewModel)
        }

        // alphaTab 自定义 View 嵌入 Compose
        AndroidView(
            factory = { context ->
                AlphaTabView(context, null).also { viewModel.attachAlphaTabView(it) }
            },
            onRelease = { viewModel.detachAlphaTabView(it) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        if (isLandscape) {
            LandscapeControls(viewModel)
        } else {
            PortraitControls(viewModel)
        }
    }
}

@Composable
private fun TopBarRow(viewModel: AppViewModel) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { viewModel.closeScore() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
        }
        Text(
            viewModel.scoreTitle ?: "",
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 竖屏：两行控制条（功能行 + 播放行） */
@Composable
private fun PortraitControls(viewModel: AppViewModel) {
    Column(Modifier.fillMaxWidth()) {
        // 第一行：速度 / 音轨 / 选段 / 循环
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { viewModel.showPlayerSettings = true }) {
                Icon(Icons.Filled.Speed, contentDescription = null)
                Text("  ${viewModel.speedPct}%")
            }
            TextButton(onClick = { viewModel.showTrackPanel = true }) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null)
                Text("  音轨")
            }
            TextButton(onClick = { viewModel.showSectionPanel = true }) {
                Icon(Icons.Filled.Start, contentDescription = null)
                Text("  选段")
            }
            TextButton(onClick = { viewModel.toggleLoop() }) {
                Icon(
                    Icons.Filled.Repeat,
                    contentDescription = null,
                    tint = if (viewModel.loopEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                )
                Text("  循环")
            }
        }

        // 第二行：回开头 / 播放暂停 / 停止 + 进度条 + 时间
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { viewModel.seekTo(0f) }) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "回到开头")
            }
            IconButton(
                onClick = { viewModel.playPause() },
                enabled = viewModel.playerReady,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    if (viewModel.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (viewModel.isPlaying) "暂停" else "播放",
                    modifier = Modifier.size(40.dp),
                )
            }
            IconButton(onClick = { viewModel.stop() }) {
                Icon(Icons.Filled.Stop, contentDescription = "停止")
            }

            ProgressSlider(viewModel, Modifier.weight(1f))

            Text(
                formatTime(viewModel.positionMs) + " / " + formatTime(viewModel.durationMs),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

/** 横屏：单行紧凑控制条 */
@Composable
private fun LandscapeControls(viewModel: AppViewModel) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { viewModel.closeScore() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
        }
        IconButton(onClick = { viewModel.seekTo(0f) }) {
            Icon(Icons.Filled.SkipPrevious, contentDescription = "回到开头")
        }
        IconButton(
            onClick = { viewModel.playPause() },
            enabled = viewModel.playerReady,
            modifier = Modifier.size(52.dp),
        ) {
            Icon(
                if (viewModel.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (viewModel.isPlaying) "暂停" else "播放",
                modifier = Modifier.size(36.dp),
            )
        }
        IconButton(onClick = { viewModel.stop() }) {
            Icon(Icons.Filled.Stop, contentDescription = "停止")
        }

        ProgressSlider(viewModel, Modifier.weight(1f))

        Text(
            formatTime(viewModel.positionMs) + " / " + formatTime(viewModel.durationMs),
            style = MaterialTheme.typography.labelSmall,
        )

        IconButton(onClick = { viewModel.showPlayerSettings = true }) {
            Icon(Icons.Filled.Speed, contentDescription = "速度与音量")
        }
        IconButton(onClick = { viewModel.showTrackPanel = true }) {
            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "音轨")
        }
        IconButton(onClick = { viewModel.showSectionPanel = true }) {
            Icon(Icons.Filled.Start, contentDescription = "选段")
        }
        IconButton(onClick = { viewModel.toggleLoop() }) {
            Icon(
                Icons.Filled.Repeat,
                contentDescription = "循环",
                tint = if (viewModel.loopEnabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** 进度条：拖动中仅更新本地值，松手才真正 seek（避免高频 seek 卡顿） */
@Composable
private fun ProgressSlider(viewModel: AppViewModel, modifier: Modifier) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    Slider(
        value = if (dragging) dragValue else viewModel.positionMs.toFloat(),
        onValueChange = {
            dragging = true
            dragValue = it
        },
        onValueChangeFinished = {
            dragging = false
            viewModel.seekTo(dragValue)
        },
        valueRange = 0f..viewModel.durationMs.toFloat().coerceAtLeast(1f),
        modifier = modifier.padding(horizontal = 4.dp),
    )
}

/** 毫秒 → m:ss */
private fun formatTime(ms: Double): String {
    val totalSeconds = (ms / 1000).toInt()
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
