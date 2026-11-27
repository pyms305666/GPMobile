// 应用根组件：主页 / 曲谱页切换 + 全局面板 + Snackbar
@file:OptIn(ExperimentalMaterial3Api::class)

package com.pockettab.app.ui

import android.content.res.Configuration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import com.pockettab.app.AppViewModel

@Composable
fun PocketTabApp(
    viewModel: AppViewModel,
    onPickScoreFile: () -> Unit,
    onPickSoundfont: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    // 错误消息统一走 Snackbar 提示
    LaunchedEffect(viewModel.errorMessage) {
        viewModel.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    val isLandscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        if (viewModel.hasScore) {
            ScoreScreen(viewModel, isLandscape, padding)
        } else {
            HomeScreen(viewModel, onPickScoreFile, onPickSoundfont, padding)
        }
    }

    // 底部弹出面板
    if (viewModel.showTrackPanel) TrackPanel(viewModel)
    if (viewModel.showSectionPanel) SectionPanel(viewModel)
    if (viewModel.showPlayerSettings) PlayerSettingsSheet(viewModel)
}
