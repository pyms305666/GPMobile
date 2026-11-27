// 播放设置面板：速度倍速 / 主音量 / 节拍器 / 播放倒数
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.pockettab.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pockettab.app.AppViewModel

@Composable
fun PlayerSettingsSheet(viewModel: AppViewModel) {
    ModalBottomSheet(onDismissRequest = { viewModel.showPlayerSettings = false }) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("播放设置", style = MaterialTheme.typography.titleLarge)

            // 速度倍速
            Text("速度 ${viewModel.speedPct}%", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
            FlowRow {
                listOf(50, 75, 100, 125, 150, 200).forEach { pct ->
                    FilterChip(
                        selected = viewModel.speedPct == pct,
                        onClick = { viewModel.applySpeedPct(pct) },
                        label = { Text("$pct%") },
                        modifier = Modifier.padding(end = 8.dp, bottom = 4.dp),
                    )
                }
            }
            Slider(
                value = viewModel.speedPct / 200f,
                onValueChange = {
                    viewModel.applySpeedPct((it * 200).toInt().coerceIn(25, 200))
                },
            )

            // 主音量
            Text("主音量 ${viewModel.masterVolumePct}%", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
            Slider(
                value = viewModel.masterVolumePct / 100f,
                onValueChange = {
                    viewModel.applyMasterVolumePct((it * 100).toInt())
                },
            )

            // 节拍器 / 播放倒数
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Text("节拍器", modifier = Modifier.weight(1f))
                Switch(checked = viewModel.metronomeOn, onCheckedChange = { viewModel.setMetronome(it) })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("播放倒数（count-in）", modifier = Modifier.weight(1f))
                Switch(checked = viewModel.countInOn, onCheckedChange = { viewModel.setCountIn(it) })
            }
        }
    }
}
