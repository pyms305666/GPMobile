// 入口 Activity：注册文件选择器，承载 Compose 界面
@file:OptIn(kotlin.contracts.ExperimentalContracts::class, kotlin.ExperimentalUnsignedTypes::class)

package com.pockettab.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.pockettab.app.ui.PocketTabApp
import com.pockettab.app.ui.theme.PocketTabTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    // SAF 系统文件选择器：打开 GP 曲谱文件
    private val openFileLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                persistUriPermission(uri)
                viewModel.openFile(uri)
            }
        }

    // SAF 系统文件选择器：导入本地音源文件（sf2 / sf3）
    private val pickSoundfontLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                persistUriPermission(uri)
                viewModel.importLocalSoundfont(uri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 支持从文件管理器「打开方式」直接进入
        handleViewIntent(intent)
        setContent {
            PocketTabTheme {
                PocketTabApp(
                    viewModel = viewModel,
                    onPickScoreFile = { openFileLauncher.launch(arrayOf("*/*")) },
                    onPickSoundfont = { pickSoundfontLauncher.launch(arrayOf("*/*")) },
                )
            }
        }
    }

    // 应用在前台时再次收到「打开方式」意图
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleViewIntent(intent)
    }

    private fun handleViewIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { persistUriPermission(it); viewModel.openFile(it) }
        }
    }

    // 持久化 SAF 读权限，让「最近打开」以后也能重新打开该文件
    private fun persistUriPermission(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            // 部分文档提供器不支持持久化授权：忽略，本次会话内仍可正常打开
        }
    }
}
