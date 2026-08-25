package com.zy.nasshortvideo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.zy.nasshortvideo.smb.SmbClient
import com.zy.nasshortvideo.ui.ConfigScreen
import com.zy.nasshortvideo.ui.PlayerScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var config by remember { mutableStateOf(ConfigStore.load(this)) }
            var currentConfig by remember { mutableStateOf<NasConfig?>(null) }

            val cfg = currentConfig
            if (cfg == null) {
                ConfigScreen(
                    initial = config,
                    onSave = { newCfg ->
                        config = newCfg
                        ConfigStore.save(this, newCfg)
                        currentConfig = newCfg
                    },
                    onExit = { finish() }
                )
            } else {
                PlayerScreen(
                    activity = this,
                    config = cfg,
                    onOpenConfig = { currentConfig = null }
                )
            }
        }
    }
}
