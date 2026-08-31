package com.zy.nasshortvideo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.zy.nasshortvideo.smb.SmbClient
import com.zy.nasshortvideo.ui.ConfigScreen
import com.zy.nasshortvideo.ui.PlayerScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var config by remember { mutableStateOf(ConfigStore.load(this)) }
            var currentConfig by remember { mutableStateOf<NasConfig?>(null) }
            // 标记是否进入过播放页：决定设置页返回箭头是回播放页还是退出应用
            var playerWasOpen by remember { mutableStateOf(false) }
            // 设置浮层：进入设置不销毁播放页，未修改返回后可直接恢复播放
            var settingsOpen by remember { mutableStateOf(false) }
            // 自动连接时传过来的错误信息（SMB连接失败时）
            var autoError by remember { mutableStateOf<String?>(null) }
            // 是否正在自动尝试连接
            var autoConnecting by remember { mutableStateOf(true) }

            // 启动时自动尝试加载上次配置
            LaunchedEffect(Unit) {
                val savedConfig = config
                if (!savedConfig.isComplete) {
                    autoConnecting = false
                    return@LaunchedEffect
                }
                val result = tryAutoPlay(savedConfig)
                autoConnecting = false
                result.fold(
                    onSuccess = { cfg ->
                        playerWasOpen = true
                        currentConfig = cfg
                    },
                    onFailure = { e ->
                        autoError = e.message
                    }
                )
            }

            if (autoConnecting) {
                // 自动连接中：显示加载动画
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.White
                    )
                }
                return@setContent
            }

            val cfg = currentConfig
            if (cfg == null) {
                ConfigScreen(
                    initial = config,
                    autoErrorMessage = autoError,
                    onSave = { newCfg ->
                        config = newCfg
                        ConfigStore.save(this, newCfg)
                        playerWasOpen = true
                        currentConfig = newCfg
                    },
                    onBack = {
                        // 已进入过播放页则返回播放；否则直接退出
                        if (playerWasOpen) currentConfig = config
                        else finish()
                    },
                    onExit = { exitApp() }
                )
            } else {
                // 播放页 + 设置浮层：进入设置不销毁播放页，未修改配置返回后可直接恢复播放
                Box(Modifier.fillMaxSize()) {
                    key(cfg) {
                        PlayerScreen(
                            activity = this@MainActivity,
                            config = cfg,
                            settingsOpen = settingsOpen,
                            onOpenConfig = { settingsOpen = true },
                            onExit = { exitApp() }
                        )
                    }
                    if (settingsOpen) {
                        ConfigScreen(
                            initial = config,
                            autoErrorMessage = null,
                            onSave = { newCfg ->
                                config = newCfg
                                ConfigStore.save(this@MainActivity, newCfg)
                                settingsOpen = false
                                // 配置确实变化时 key(cfg) 会触发播放页重建并重新加载
                                currentConfig = newCfg
                            },
                            onBack = { settingsOpen = false },
                            onExit = { exitApp() }
                        )
                    }
                }
            }
        }
    }

    /** 完全关闭应用（结束进程，而非切到后台） */
    private fun exitApp() {
        finishAffinity()
        Runtime.getRuntime().exit(0)
    }

    /** 后台线程连接：本地直接返回，SMB测试连接 */
    private suspend fun tryAutoPlay(config: NasConfig): Result<NasConfig> = withContext(Dispatchers.IO) {
        if (config.sourceType == "local") {
            // 本地模式直接返回
            Result.success(config)
        } else {
            val client = SmbClient(config)
            try {
                client.testConnection()
                Result.success(config)
            } catch (e: Exception) {
                Result.failure(Exception("SMB连接失败: ${e.message ?: "未知错误"}，请检查配置"))
            } finally {
                client.close()
            }
        }
    }
}
