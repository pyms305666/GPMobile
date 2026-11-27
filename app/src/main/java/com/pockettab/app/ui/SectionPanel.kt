// 选段面板：段落标记快选 + 小节网格点选（起点 / 循环终点）
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.pockettab.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pockettab.app.AppViewModel

@Composable
fun SectionPanel(viewModel: AppViewModel) {
    ModalBottomSheet(onDismissRequest = { viewModel.showSectionPanel = false }) {
        Column(
            Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                // 横屏等矮面板场景下内容整体可滚动，保证小节网格可达
                .verticalScroll(rememberScrollState())
        ) {
            Text("选段播放", style = MaterialTheme.typography.titleLarge)
            Text(
                "点选一个起点小节后「从此处播放」；再点选第二个小节可设为循环区间。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // 段落标记（Intro / Verse / Chorus…）快选
            if (viewModel.sections.isNotEmpty()) {
                Text("段落标记", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    viewModel.sections.forEach { sec ->
                        FilterChip(
                            selected = vmSelectionCovers(viewModel, sec.barIndex),
                            onClick = { viewModel.selectBar(sec.barIndex) },
                            label = { Text("${sec.label} (第${sec.barIndex + 1}小节)") },
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }
            }

            // 操作按钮：常驻在网格上方，大曲谱（百余小节）也不需要滚动就能点
            Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Button(
                    onClick = { viewModel.playFromStartBar() },
                    enabled = viewModel.selStartBar != null,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                ) {
                    Text("从此处播放")
                }
                Button(
                    onClick = { viewModel.applyLoopSelection() },
                    enabled = viewModel.selStartBar != null && viewModel.selEndBar != null,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                ) {
                    Text("设为循环并播放")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { viewModel.resetSelection() }) {
                    Text("清除选择")
                }
                if (viewModel.loopEnabled) {
                    OutlinedButton(onClick = { viewModel.clearLoop() }) {
                        Text("清除循环区间")
                    }
                }
            }

            // 小节网格
            Text("小节", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier.heightIn(max = 260.dp),
            ) {
                items(viewModel.barCount) { bar ->
                    val isStart = viewModel.selStartBar == bar
                    val isEnd = viewModel.selEndBar == bar
                    FilterChip(
                        selected = isStart || isEnd,
                        onClick = { viewModel.selectBar(bar) },
                        label = { Text("${bar + 1}") },
                        modifier = Modifier.padding(2.dp),
                    )
                }
            }
        }
    }
}

/** 段落 chip 的高亮判断：该小节被选中（起点或终点）时高亮 */
private fun vmSelectionCovers(viewModel: AppViewModel, barIndex: Int): Boolean =
    viewModel.selStartBar == barIndex || viewModel.selEndBar == barIndex
