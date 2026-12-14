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
import com.zy.nasshortvideo.smb.NasFile
import com.zy.nasshortvideo.smb.SmbClientHolder
import com.zy.nasshortvideo.ui.ConfigScreen
import com.zy.nasshortvideo.ui.PlayerScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 崩溃堆栈落盘：目录切换偶发闪退时用于定位（无 adb 环境也能取到）
        CrashLogger.install(this)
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

            // 后台预扫描结果流：tryAutoPlay 通过后由后台协程持续往里塞文件，
            // 播放页订阅后第一帧文件往往早已就绪，无需等内部扫描完整
            val preScannedFiles = remember { MutableStateFlow<List<NasFile>>(emptyList()) }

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
                        // 切到新 config：先让 holder 准备好（必要时重建连接），再触发播放页重建
                        if (newCfg.sourceType != "local") {
                            SmbClientHolder.getOrCreate(newCfg)
                        }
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
                // 当前生效的 config 一旦变化（启动 / 设置保存），就启动/重启后台预扫描
                LaunchedEffect(cfg) {
                    preScannedFiles.value = emptyList()
                    if (cfg.sourceType == "local") return@LaunchedEffect
                    val client = SmbClientHolder.current() ?: return@LaunchedEffect
                    withContext(Dispatchers.IO) {
                        runCatching {
                            if (cfg.randomMode) {
                                // 随机模式：扫完一次性洗牌推送（避免过程中顺序闪烁）
                                val all = ArrayList<NasFile>()
                                client.listMediaFilesIncremental(
                                    cfg.showImages, cfg.showVideos, cfg.recursive
                                ) { batch -> all.addAll(batch) }
                                if (all.isNotEmpty()) preScannedFiles.value = all.shuffled()
                            } else {
                                // 顺序模式：增量推送，第一批到了就开播
                                client.listMediaFilesIncremental(
                                    cfg.showImages, cfg.showVideos, cfg.recursive
                                ) { batch ->
                                    if (batch.isNotEmpty()) {
                                        preScannedFiles.value = preScannedFiles.value + batch
                                    }
                                }
                            }
                        }
                    }
                }

                // 播放页 + 设置浮层：进入设置不销毁播放页，未修改配置返回后可直接恢复播放
                Box(Modifier.fillMaxSize()) {
                    key(cfg) {
                        PlayerScreen(
                            activity = this@MainActivity,
                            config = cfg,
                            settingsOpen = settingsOpen,
                            preScannedFiles = preScannedFiles,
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
                                // 关键：config 变了，先让 holder 切换/重建连接，再触发播放页重建
                                if (newCfg.sourceType != "local") {
                                    SmbClientHolder.getOrCreate(newCfg)
                                }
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
        SmbClientHolder.invalidate()
        finishAffinity()
        Runtime.getRuntime().exit(0)
    }

    /** 后台线程连接：本地直接返回，SMB 复用 SmbClientHolder 全局连接（不断开供播放页复用） */
    private suspend fun tryAutoPlay(config: NasConfig): Result<NasConfig> = withContext(Dispatchers.IO) {
        if (config.sourceType == "local") {
            // 本地模式直接返回
            Result.success(config)
        } else {
            val client = SmbClientHolder.getOrCreate(config)
            try {
                client.testConnection()
                Result.success(config)
            } catch (e: Exception) {
                // 连接失败：清理缓存让下次重试
                SmbClientHolder.invalidate()
                Result.failure(Exception("SMB连接失败: ${e.message ?: "未知错误"}，请检查配置"))
            }
            // 不在 finally 中 close：连接保留给播放页复用
        }
    }
}
