package com.zy.nasshortvideo.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.zy.nasshortvideo.NasConfig
import com.zy.nasshortvideo.smb.SmbClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 主题色（品牌紫）
private val Accent = Color(0xFF6C5CE7)
private val Bg = Color(0xFF121212)
private val CardBg = Color(0xFF1C1C1E)
private val FieldBg = Color(0xFF232326)

/**
 * 设置页：
 * - 选择视频来源：SMB 远程 或 本机文件夹
 * - SMB：填 NAS 地址 / 账号 / 共享名 / 目录路径（可远程浏览）
 * - 本机：通过系统文件选择器挑选手机本地文件夹
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigScreen(
    initial: NasConfig,
    onSave: (NasConfig) -> Unit,
    onBack: () -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    var sourceType by remember { mutableStateOf(initial.sourceType) }
    var host by remember { mutableStateOf(initial.host) }
    var port by remember { mutableStateOf(initial.port.toString()) }
    var share by remember { mutableStateOf(initial.share) }
    var path by remember { mutableStateOf(initial.path) }
    var username by remember { mutableStateOf(initial.username) }
    var password by remember { mutableStateOf(initial.password) }
    var domain by remember { mutableStateOf(initial.domain) }
    var randomMode by remember { mutableStateOf(initial.randomMode) }
    var showImages by remember { mutableStateOf(initial.showImages) }
    var localTreeUri by remember { mutableStateOf(initial.localTreeUri) }
    var localDisplayPath by remember { mutableStateOf(initial.localDisplayPath) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var showBrowser by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 本机文件夹选择（SAF，无需存储权限，授权可持久化）
    val localPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            localTreeUri = uri.toString()
            localDisplayPath = DocumentFile.fromTreeUri(context, uri)?.name ?: "所选文件夹"
            testResult = null
        }
    }

    /** 统计本机文件夹里的视频数量 */
    fun countLocalVideos(): Int {
        val uri = Uri.parse(localTreeUri)
        val root = DocumentFile.fromTreeUri(context, uri) ?: return 0
        return root.listFiles().count { it.isFile && SmbClient.isVideoFile(it.name ?: "") }
    }

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = { Text("设置", fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CardBg,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionTitle("视频来源")
            TabRow(
                selectedTabIndex = if (sourceType == "smb") 0 else 1,
                containerColor = CardBg,
                contentColor = Color.White,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = with(TabRowDefaults) {
                            Modifier.tabIndicatorOffset(tabPositions[if (sourceType == "smb") 0 else 1])
                        },
                        color = Accent
                    )
                }
            ) {
                Tab(
                    selected = sourceType == "smb",
                    onClick = { sourceType = "smb"; testResult = null },
                    text = { Text("SMB 远程", fontSize = 14.sp) },
                    selectedContentColor = Color.White,
                    unselectedContentColor = Color.Gray
                )
                Tab(
                    selected = sourceType == "local",
                    onClick = { sourceType = "local"; testResult = null },
                    text = { Text("本机文件夹", fontSize = 14.sp) },
                    selectedContentColor = Color.White,
                    unselectedContentColor = Color.Gray
                )
            }

            if (sourceType == "smb") {
                SectionCard(title = "NAS 连接（SMB 协议）") {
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
                        colors = darkFieldColors(),
                        trailingIcon = {
                            IconButton(onClick = { showBrowser = true }) {
                                Icon(
                                    Icons.Filled.Folder,
                                    contentDescription = "浏览远程目录",
                                    tint = Accent
                                )
                            }
                        }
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
                }
            } else {
                SectionCard(title = "本机文件夹") {
                    OutlinedButton(
                        onClick = { localPicker.launch(null) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent)
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("选择本机文件夹", fontSize = 15.sp)
                    }

                    OutlinedTextField(
                        value = localDisplayPath,
                        onValueChange = {},
                        label = { Text("已选文件夹") },
                        placeholder = { Text("尚未选择，点击上方按钮挑选") },
                        modifier = Modifier.fillMaxWidth(),
                        readOnly = true,
                        singleLine = true,
                        colors = darkFieldColors(),
                        trailingIcon = {
                            if (localTreeUri.isNotBlank()) {
                                Icon(
                                    Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = Color(0xFF4CAF50)
                                )
                            }
                        }
                    )
                }
            }

            SectionTitle("播放设置")
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CardBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("随机播放", color = Color.White, fontSize = 15.sp)
                        Switch(
                            checked = randomMode,
                            onCheckedChange = { randomMode = it },
                            colors = switchColors()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("显示图片", color = Color.White, fontSize = 15.sp)
                            Text(
                                "将文件夹中的图片一并显示",
                                color = Color.Gray,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = showImages,
                            onCheckedChange = { showImages = it },
                            colors = switchColors()
                        )
                    }
                }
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
                // 测试按钮
                OutlinedButton(
                    onClick = {
                        if (sourceType == "local") {
                            if (localTreeUri.isBlank()) {
                                testResult = "请先选择本机文件夹"
                                return@OutlinedButton
                            }
                            testing = true
                            testResult = null
                            scope.launch {
                                val count = withContext(Dispatchers.IO) { countLocalVideos() }
                                testResult = "✓ 找到 $count 个视频"
                                testing = false
                            }
                        } else {
                            if (host.isBlank() || share.isBlank()) {
                                testResult = "请先填写 NAS 地址和共享名称"
                                return@OutlinedButton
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
                                    val c = SmbClient(cfg)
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
                        }
                    },
                    enabled = !testing,
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Accent.copy(alpha = 0.6f))
                ) {
                    Text(if (testing) "测试中..." else "测试", color = Accent)
                }

                // 开始播放按钮
                Button(
                    onClick = {
                        if (sourceType == "local") {
                            if (localTreeUri.isBlank()) {
                                testResult = "请先选择本机文件夹"
                                return@Button
                            }
                        } else {
                            if (host.isBlank() || share.isBlank()) {
                                testResult = "请先填写 NAS 地址和共享名称"
                                return@Button
                            }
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
                                randomMode = randomMode,
                                sourceType = sourceType,
                                localTreeUri = localTreeUri,
                                localDisplayPath = localDisplayPath,
                                showImages = showImages
                            )
                        )
                    },
                    enabled = !testing,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) {
                    Text("开始播放")
                }
            }

            Spacer(Modifier.height(4.dp))

            // 退出应用
            OutlinedButton(
                onClick = onExit,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF5350))
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("退出应用")
            }
        }
    }

    if (showBrowser) {
        DirBrowserDialog(
            host = host.trim(),
            port = port.toIntOrNull() ?: 445,
            share = share.trim(),
            username = username.trim(),
            password = password,
            domain = domain.trim(),
            initialPath = path.trim(),
            onConfirm = {
                path = it
                showBrowser = false
                testResult = null
            },
            onDismiss = { showBrowser = false }
        )
    }
}

/** 分区小标题：左侧紫色竖条 + 文字 */
@Composable
private fun SectionTitle(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(14.dp)
                .background(Accent, RoundedCornerShape(2.dp))
        )
        Text(text, color = Color(0xFFB0B0B0), fontSize = 13.sp)
    }
}

/** 卡片容器：标题 + 表单内容 */
@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardBg, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = Color.Gray, fontSize = 13.sp)
        content()
    }
}

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = Accent,
    uncheckedThumbColor = Color.Gray,
    uncheckedTrackColor = Color(0xFF3A3A3C)
)

@Composable
private fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Accent,
    unfocusedBorderColor = Color(0xFF444444),
    focusedLabelColor = Accent,
    unfocusedLabelColor = Color.Gray,
    cursorColor = Accent,
    focusedPlaceholderColor = Color(0xFF666666),
    unfocusedPlaceholderColor = Color(0xFF666666),
    focusedContainerColor = FieldBg,
    unfocusedContainerColor = FieldBg
)

/**
 * 远程目录浏览对话框：逐级进入 NAS 共享里的子目录，选中后回填
 */
@Composable
fun DirBrowserDialog(
    host: String,
    port: Int,
    share: String,
    username: String,
    password: String,
    domain: String,
    initialPath: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var currentPath by remember { mutableStateOf(initialPath.trimStart('/')) }
    var dirs by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    // 进入/返回目录时重新加载
    LaunchedEffect(currentPath) {
        dirs = null
        error = null
        val result = withContext(Dispatchers.IO) {
            val cfg = NasConfig(
                host = host, port = port, share = share, path = currentPath,
                username = username, password = password, domain = domain
            )
            val c = SmbClient(cfg)
            try {
                Result.success(c.listDirs(currentPath))
            } catch (e: Exception) {
                Result.failure<List<String>>(e)
            } finally {
                c.close()
            }
        }
        result.fold(
            onSuccess = { dirs = it },
            onFailure = { error = it.message ?: "读取目录失败" }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("选择视频目录", fontSize = 16.sp)
                Text(
                    if (currentPath.isBlank()) "/（共享根）" else "/$currentPath",
                    fontSize = 12.sp,
                    color = Accent
                )
            }
        },
        text = {
            when {
                error != null -> Text(error ?: "", color = Color(0xFFEF5350), fontSize = 13.sp)
                dirs == null -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("读取目录中...", fontSize = 13.sp)
                }
                else -> LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    if (currentPath.isNotBlank()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentPath = currentPath.substringBeforeLast('/').trimEnd('/')
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    tint = Color.Gray,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("返回上级", color = Color.Gray, fontSize = 14.sp)
                            }
                        }
                    }
                    if (dirs.orEmpty().isEmpty()) {
                        item {
                            Text(
                                "此目录下没有子目录",
                                color = Color.Gray,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    }
                    items(dirs.orEmpty()) { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { currentPath = if (currentPath.isBlank()) d else "$currentPath/$d" }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Folder,
                                contentDescription = null,
                                tint = Color(0xFFFFB74D),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(d, color = Color.White, fontSize = 14.sp, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(currentPath) }) { Text("选定此目录", color = Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = Color.Gray) }
        },
        containerColor = CardBg,
        titleContentColor = Color.White,
        textContentColor = Color.White
    )
}
