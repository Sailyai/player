package com.zy.nasshortvideo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.zy.nasshortvideo.ui.ConfigScreen
import com.zy.nasshortvideo.ui.PlayerScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var config by remember { mutableStateOf(ConfigStore.load(this)) }
            var currentConfig by remember { mutableStateOf<NasConfig?>(null) }
            // 标记是否进入过播放页：决定设置页返回箭头是回播放页还是退出应用
            var playerWasOpen by remember { mutableStateOf(false) }

            val cfg = currentConfig
            if (cfg == null) {
                ConfigScreen(
                    initial = config,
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
                    onExit = { finish() }
                )
            } else {
                PlayerScreen(
                    activity = this,
                    config = cfg,
                    onOpenConfig = { currentConfig = null },
                    onExit = { finish() }
                )
            }
        }
    }
}
