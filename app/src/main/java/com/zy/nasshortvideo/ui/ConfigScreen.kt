package com.zy.nasshortvideo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zy.nasshortvideo.NasConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * NAS 配置页：填 NAS 地址 / 账号 / 共享名 / 目录路径
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigScreen(
    initial: NasConfig,
    onSave: (NasConfig) -> Unit,
    onExit: () -> Unit
) {
    var host by remember { mutableStateOf(initial.host) }
    var port by remember { mutableStateOf(initial.port.toString()) }
    var share by remember { mutableStateOf(initial.share) }
    var path by remember { mutableStateOf(initial.path) }
    var username by remember { mutableStateOf(initial.username) }
    var password by remember { mutableStateOf(initial.password) }
    var domain by remember { mutableStateOf(initial.domain) }
    var randomMode by remember { mutableStateOf(initial.randomMode) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("NAS 短视频 · 设置", fontSize = 18.sp) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1C1C1E)
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF121212))
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "连接绿联 NAS（SMB 协议）",
                color = Color.Gray,
                fontSize = 13.sp
            )

            OutlinedTextField(
                value = host,
                onValueChange = { host = it; testResult = null },
                label = { Text("NAS IP 地址") },
                placeholder = { Text("如 192.168.1.100") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = darkFieldColors()
            )

            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter { c -> c.isDigit() }; testResult = null },
                label = { Text("SMB 端口") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = darkFieldColors()
            )

            OutlinedTextField(
                value = share,
                onValueChange = { share = it; testResult = null },
                label = { Text("共享名称") },
                placeholder = { Text("如 media、video、多媒体") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = darkFieldColors()
            )

            OutlinedTextField(
                value = path,
                onValueChange = { path = it; testResult = null },
                label = { Text("视频目录（相对共享根，可留空）") },
                placeholder = { Text("如 movies/2024") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = darkFieldColors()
            )

            OutlinedTextField(
                value = username,
                onValueChange = { username = it; testResult = null },
                label = { Text("用户名（匿名填 guest）") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = darkFieldColors()
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; testResult = null },
                label = { Text("密码（匿名留空）") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = darkFieldColors()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("随机播放", color = Color.White, fontSize = 15.sp)
                Switch(
                    checked = randomMode,
                    onCheckedChange = { randomMode = it }
                )
            }

            testResult?.let {
                Text(
                    it,
                    color = if (it.startsWith("✓")) Color(0xFF4CAF50) else Color(0xFFEF5350),
                    fontSize = 13.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        if (host.isBlank() || share.isBlank()) {
                            testResult = "请先填写 NAS 地址和共享名称"
                            return@Button
                        }
                        testing = true
                        testResult = null
                        scope.launch {
                            val cfg = NasConfig(
                                host = host.trim(),
                                port = port.toIntOrNull() ?: 445,
                                share = share.trim(),
                                path = path.trim(),
                                username = username.trim(),
                                password = password,
                                domain = domain.trim(),
                                randomMode = randomMode
                            )
                            val result = withContext(Dispatchers.IO) {
                                val c = com.zy.nasshortvideo.smb.SmbClient(cfg)
                                try {
                                    c.testConnection()
                                    val count = c.listVideoFiles().size
                                    "✓ 连接成功，找到 $count 个视频"
                                } catch (e: Exception) {
                                    "✗ ${e.message ?: "连接失败"}"
                                } finally {
                                    c.close()
                                }
                            }
                            testResult = result
                            testing = false
                        }
                    },
                    enabled = !testing,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (testing) "测试中..." else "测试连接")
                }

                Button(
                    onClick = {
                        if (host.isBlank() || share.isBlank()) {
                            testResult = "请先填写 NAS 地址和共享名称"
                            return@Button
                        }
                        onSave(
                            NasConfig(
                                host = host.trim(),
                                port = port.toIntOrNull() ?: 445,
                                share = share.trim(),
                                path = path.trim(),
                                username = username.trim(),
                                password = password,
                                domain = domain.trim(),
                                randomMode = randomMode
                            )
                        )
                    },
                    enabled = !testing,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6C5CE7))
                ) {
                    Text("开始播放")
                }
            }

            TextButton(onClick = onExit) {
                Text("退出", color = Color.Gray)
            }
        }
    }
}

@Composable
private fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Color(0xFF6C5CE7),
    unfocusedBorderColor = Color(0xFF444444),
    focusedLabelColor = Color(0xFF6C5CE7),
    unfocusedLabelColor = Color.Gray,
    cursorColor = Color(0xFF6C5CE7),
    focusedPlaceholderColor = Color(0xFF666666),
    unfocusedPlaceholderColor = Color(0xFF666666)
)
