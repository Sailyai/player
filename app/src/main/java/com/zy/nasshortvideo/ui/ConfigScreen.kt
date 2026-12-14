package com.zy.nasshortvideo.ui

import android.content.Context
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.zy.nasshortvideo.ConfigStore
import com.zy.nasshortvideo.NasConfig
import com.zy.nasshortvideo.SavedConfigEntry
import com.zy.nasshortvideo.SavedConfigsStore
import com.zy.nasshortvideo.smb.SmbClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 配色与主题持久化已抽到 UiTheme.kt，与目录面板共用同一套（日夜模式保持一致）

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
    autoErrorMessage: String? = null,
    onSave: (NasConfig) -> Unit,
    onBack: () -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    // 日间/夜间模式（右上角切换，持久化保存）
    var isDark by rememberSaveable { mutableStateOf(ThemeStore.load(context)) }
    val colors = if (isDark) DarkColors else LightColors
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
    var showVideos by remember { mutableStateOf(initial.showVideos) }
    var defaultMuted by remember { mutableStateOf(initial.defaultMuted) }
    var recursive by remember { mutableStateOf(initial.recursive) }
    var localTreeUri by remember { mutableStateOf(initial.localTreeUri) }
    var localDisplayPath by remember { mutableStateOf(initial.localDisplayPath) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    // 密码明文切换（方便核对是否输错）
    var showPassword by remember { mutableStateOf(false) }
    var showBrowser by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showLoadDialog by remember { mutableStateOf(false) }
    // 载入列表中的"修改"弹窗状态
    var editingEntry by remember { mutableStateOf<SavedConfigEntry?>(null) }
    var displayedAutoError by remember(autoErrorMessage) { mutableStateOf(autoErrorMessage) }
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

    /** 统计本机文件夹里的视频/图片数量（根据"包含子文件夹"开关决定是否递归） */
    fun countLocalMedia(): Pair<Int, Int> {
        val uri = Uri.parse(localTreeUri)
        val root = DocumentFile.fromTreeUri(context, uri) ?: return 0 to 0
        var videos = 0
        var images = 0
        fun collect(dir: DocumentFile) {
            for (f in dir.listFiles()) {
                if (f.isDirectory) {
                    if (recursive) collect(f)
                } else {
                    val name = f.name ?: ""
                    if (showVideos && SmbClient.isVideoFile(name)) videos++
                    else if (showImages && SmbClient.isImageFile(name)) images++
                }
            }
        }
        collect(root)
        return videos to images
    }

    CompositionLocalProvider(LocalConfigColors provides colors) {
    Scaffold(
        containerColor = colors.bg,
        topBar = {
            TopAppBar(
                title = { Text("设置", fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = colors.textPrimary
                        )
                    }
                },
                actions = {
                    // 日间/夜间模式切换
                    IconButton(onClick = {
                        isDark = !isDark
                        ThemeStore.save(context, isDark)
                    }) {
                        Icon(
                            if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = if (isDark) "切换日间模式" else "切换夜间模式",
                            tint = colors.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.cardBg,
                    titleContentColor = colors.textPrimary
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
            // 自动连接失败提示
            displayedAutoError?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF3D1C1C),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = Color(0xFFEF5350),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            msg,
                            color = Color(0xFFFFCDD2),
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { displayedAutoError = null }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Filled.Close, "关闭", tint = Color.Gray, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            SectionTitle("视频来源")
            TabRow(
                selectedTabIndex = if (sourceType == "smb") 0 else 1,
                containerColor = colors.cardBg,
                contentColor = colors.textPrimary,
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
                    selectedContentColor = colors.textPrimary,
                    unselectedContentColor = colors.textSecondary
                )
                Tab(
                    selected = sourceType == "local",
                    onClick = { sourceType = "local"; testResult = null },
                    text = { Text("本机文件夹", fontSize = 14.sp) },
                    selectedContentColor = colors.textPrimary,
                    unselectedContentColor = colors.textSecondary
                )
            }

            if (sourceType == "smb") {
                SectionCard(title = "NAS 连接（SMB 协议）") {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it; testResult = null },
                        label = { Text("NAS 地址") },
                        placeholder = { Text("示例：192.168.1.100") },
                        supportingText = { Text("填 NAS 的 IP 地址或主机名") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = darkFieldColors()
                    )

                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter { c -> c.isDigit() }; testResult = null },
                        label = { Text("SMB 端口") },
                        placeholder = { Text("示例：445") },
                        supportingText = { Text("默认就是 445，一般不用改") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = darkFieldColors()
                    )

                    OutlinedTextField(
                        value = share,
                        onValueChange = { share = it; testResult = null },
                        label = { Text("共享文件夹名称") },
                        placeholder = { Text("示例：videos") },
                        supportingText = {
                            Text("只填被共享文件夹的名称，不要填完整路径（填 D:\\videos 是错的）")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = darkFieldColors()
                    )

                    OutlinedTextField(
                        value = path,
                        onValueChange = { path = it; testResult = null },
                        label = { Text("视频目录") },
                        placeholder = { Text("示例：2024") },
                        supportingText = { Text("共享文件夹里的子目录；留空表示直接播共享根目录") },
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
                        label = { Text("用户名") },
                        placeholder = { Text("示例：zhangyong") },
                        supportingText = { Text("Windows 登录账号；匿名访问填 guest") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = darkFieldColors()
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; testResult = null },
                        label = { Text("密码") },
                        placeholder = { Text("示例：该账号的登录密码") },
                        supportingText = { Text("匿名访问留空") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                    tint = colors.textSecondary
                                )
                            }
                        },
                        colors = darkFieldColors()
                    )

                    OutlinedTextField(
                        value = domain,
                        onValueChange = { domain = it; testResult = null },
                        label = { Text("域") },
                        placeholder = { Text("示例：WORKGROUP") },
                        supportingText = { Text("绝大多数情况留空；加入了域且用域账号登录时才填") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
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
                color = colors.cardBg,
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
                        Text("随机播放", color = colors.textPrimary, fontSize = 15.sp)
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
                            Text("显示图片", color = colors.textPrimary, fontSize = 15.sp)
                            Text(
                                "将文件夹中的图片一并显示",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = showImages,
                            onCheckedChange = { showImages = it },
                            colors = switchColors()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("显示视频", color = colors.textPrimary, fontSize = 15.sp)
                            Text(
                                "关闭并开启显示图片时，只检索图片",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = showVideos,
                            onCheckedChange = { showVideos = it },
                            colors = switchColors()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("默认静音", color = colors.textPrimary, fontSize = 15.sp)
                            Text(
                                "进入播放时默认静音",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = defaultMuted,
                            onCheckedChange = { newVal ->
                                defaultMuted = newVal
                                // 开关即保存：开启保存默认静音，关闭保存默认关闭
                                ConfigStore.save(
                                    context,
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
                                        showImages = showImages,
                                        showVideos = showVideos,
                                        recursive = recursive,
                                        defaultMuted = newVal
                                    )
                                )
                            },
                            colors = switchColors()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("包含子文件夹", color = colors.textPrimary, fontSize = 15.sp)
                            Text(
                                "把子文件夹中的视频/图片也加入播放列表",
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = recursive,
                            onCheckedChange = { recursive = it },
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
                                val (v, i) = withContext(Dispatchers.IO) { countLocalMedia() }
                                testResult = buildString {
                                    append("✓ 找到 ")
                                    val parts = mutableListOf<String>()
                                    if (showVideos) parts.add("$v 个视频")
                                    if (showImages) parts.add("$i 个图片")
                                    append(parts.joinToString("、").ifEmpty { "0 个媒体文件" })
                                }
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
                                    randomMode = randomMode,
                                    showImages = showImages,
                                    showVideos = showVideos,
                                    recursive = recursive
                                )
                                val result = withContext(Dispatchers.IO) {
                                    val c = SmbClient(cfg)
                                    try {
                                        val files = c.listMediaFiles(showImages, recursive, showVideos)
                                        val v = files.count { !it.isImage }
                                        val i = files.count { it.isImage }
                                        buildString {
                                            append("✓ 连接成功，找到 ")
                                            val parts = mutableListOf<String>()
                                            if (showVideos) parts.add("$v 个视频")
                                            if (showImages) parts.add("$i 个图片")
                                            append(parts.joinToString("、").ifEmpty { "0 个媒体文件" })
                                        }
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
                                showImages = showImages,
                                showVideos = showVideos,
                                recursive = recursive,
                                defaultMuted = defaultMuted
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

            // 保存 / 载入配置
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { showSaveDialog = true },
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4CAF50).copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("保存配置", color = Color(0xFF4CAF50))
                }
                OutlinedButton(
                    onClick = { showLoadDialog = true },
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Accent.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("载入配置", color = Accent)
                }
            }

            Spacer(Modifier.height(4.dp))

            // 崩溃日志（排查闪退用；有记录时才显示）
            val crashFiles = remember { com.zy.nasshortvideo.CrashLogger.list(context) }
            if (crashFiles.isNotEmpty()) {
                var showCrash by remember { mutableStateOf(false) }
                OutlinedButton(
                    onClick = { showCrash = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFB74D))
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("查看崩溃日志（${crashFiles.size}）")
                }
                if (showCrash) {
                    AlertDialog(
                        onDismissRequest = { showCrash = false },
                        title = { Text("崩溃日志", fontSize = 16.sp) },
                        text = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 380.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    runCatching { crashFiles.first().readText() }.getOrDefault("读取失败"),
                                    color = colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showCrash = false }) {
                                Text("关闭", color = Accent)
                            }
                        },
                        containerColor = colors.cardBg,
                        titleContentColor = colors.textPrimary,
                        textContentColor = colors.textPrimary
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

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
    }

    // 保存配置对话框
    if (showSaveDialog) {
        SaveConfigDialog(
            onConfirm = { name ->
                val cfg = NasConfig(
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
                    showImages = showImages,
                    showVideos = showVideos,
                    recursive = recursive,
                    defaultMuted = defaultMuted
                )
                SavedConfigsStore.save(context, name, cfg)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false }
        )
    }

    // 载入配置对话框
    if (showLoadDialog) {
        LoadConfigDialog(
            onApply = { entry ->
                val cfg = entry.config
                host = cfg.host
                port = cfg.port.toString()
                share = cfg.share
                path = cfg.path
                username = cfg.username
                password = cfg.password
                domain = cfg.domain
                randomMode = cfg.randomMode
                sourceType = cfg.sourceType
                localTreeUri = cfg.localTreeUri
                localDisplayPath = cfg.localDisplayPath
                showImages = cfg.showImages
                showVideos = cfg.showVideos
                recursive = cfg.recursive
                defaultMuted = cfg.defaultMuted
                testResult = null
                displayedAutoError = null
                showLoadDialog = false
                // 直接开始播放
                onSave(cfg)
            },
            onModify = { entry ->
                editingEntry = entry
                showLoadDialog = false
            },
            onDelete = { entry ->
                SavedConfigsStore.delete(context, entry.id)
            },
            onDismiss = { showLoadDialog = false }
        )
    }

    // 修改已保存的配置
    editingEntry?.let { entry ->
        val editCfg = entry.config
        // 先把当前表单填充为该配置数据
        LaunchedEffect(entry) {
            host = editCfg.host
            port = editCfg.port.toString()
            share = editCfg.share
            path = editCfg.path
            username = editCfg.username
            password = editCfg.password
            domain = editCfg.domain
            randomMode = editCfg.randomMode
            sourceType = editCfg.sourceType
            localTreeUri = editCfg.localTreeUri
            localDisplayPath = editCfg.localDisplayPath
            showImages = editCfg.showImages
            showVideos = editCfg.showVideos
            recursive = editCfg.recursive
            defaultMuted = editCfg.defaultMuted
            testResult = null
            displayedAutoError = null
        }
        EditSavedConfigDialog(
            initial = entry,
            onSave = { newName, newCfg ->
                SavedConfigsStore.update(context, entry.id, newName, newCfg)
                editingEntry = null
            },
            onDismiss = { editingEntry = null }
        )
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
    val colors = LocalConfigColors.current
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
        Text(text, color = colors.textSecondary, fontSize = 13.sp)
    }
}

/** 卡片容器：标题 + 表单内容 */
@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalConfigColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.cardBg, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, color = colors.textSecondary, fontSize = 13.sp)
        content()
    }
}

@Composable
private fun switchColors(): SwitchColors {
    val colors = LocalConfigColors.current
    return SwitchDefaults.colors(
        checkedThumbColor = colors.textPrimary,
        checkedTrackColor = Accent,
        uncheckedThumbColor = colors.uncheckedThumb,
        uncheckedTrackColor = colors.uncheckedTrack
    )
}

@Composable
private fun darkFieldColors(): TextFieldColors {
    val colors = LocalConfigColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedBorderColor = Accent,
        unfocusedBorderColor = colors.border,
        focusedLabelColor = Accent,
        unfocusedLabelColor = colors.textSecondary,
        cursorColor = Accent,
        focusedPlaceholderColor = colors.textHint,
        unfocusedPlaceholderColor = colors.textHint,
        focusedContainerColor = colors.fieldBg,
        unfocusedContainerColor = colors.fieldBg
    )
}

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
    val colors = LocalConfigColors.current

    // 计算上级目录；单层目录或无分隔符时返回空串（回到共享根目录），修复无法返回空目录的问题
    fun parentOf(p: String): String {
        val idx = p.lastIndexOf('/')
        return if (idx < 0) "" else p.substring(0, idx).trimEnd('/')
    }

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
                                        currentPath = parentOf(currentPath)
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("返回上级", color = colors.textSecondary, fontSize = 14.sp)
                            }
                        }
                    }
                    if (dirs.orEmpty().isEmpty()) {
                        item {
                            Text(
                                "此目录下没有子目录",
                                color = colors.textSecondary,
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
                            Text(d, color = colors.textPrimary, fontSize = 14.sp, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(currentPath) }) { Text("选定此目录", color = Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = colors.textSecondary) }
        },
        containerColor = colors.cardBg,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary
    )
}

// ---------- 保存 / 载入配置 对话框 ----------

/** 保存配置对话框：输入配置名称 */
@Composable
private fun SaveConfigDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalConfigColors.current
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("保存配置", fontSize = 16.sp) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("配置名称") },
                placeholder = { Text("如：客厅NAS、书房本地") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = darkFieldColors()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) { Text("保存", color = Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = colors.textSecondary) }
        },
        containerColor = colors.cardBg,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary
    )
}

/** 载入配置对话框：显示已保存的配置列表 */
@Composable
private fun LoadConfigDialog(
    onApply: (SavedConfigEntry) -> Unit,
    onModify: (SavedConfigEntry) -> Unit,
    onDelete: (SavedConfigEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalConfigColors.current
    val context = LocalContext.current
    var savedList by remember { mutableStateOf(SavedConfigsStore.loadAll(context)) }
    // 删除确认状态
    var deleteTarget by remember { mutableStateOf<SavedConfigEntry?>(null) }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("确认删除", fontSize = 16.sp) },
            text = { Text("确定要删除配置「${deleteTarget!!.name}」吗？", fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(deleteTarget!!)
                    savedList = SavedConfigsStore.loadAll(context)
                    deleteTarget = null
                }) { Text("删除", color = Color(0xFFEF5350)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消", color = colors.textSecondary) }
            },
            containerColor = colors.cardBg,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textPrimary
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("已保存的配置", fontSize = 16.sp) },
        text = {
            if (savedList.isEmpty()) {
                Text("暂无保存的配置", color = colors.textSecondary, fontSize = 14.sp)
            } else {
                LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                ) {
                    items(savedList.size) { i ->
                        val entry = savedList[i]
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.fieldBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Text(
                                    entry.name,
                                    color = colors.textPrimary,
                                    fontSize = 15.sp
                                )
                                Text(
                                    entry.config.getDisplayName(),
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { onApply(entry); }) {
                                        Text("应用", color = Accent, fontSize = 13.sp)
                                    }
                                    TextButton(onClick = { onModify(entry) }) {
                                        Text("修改", color = Color(0xFFFFB74D), fontSize = 13.sp)
                                    }
                                    TextButton(onClick = { deleteTarget = entry }) {
                                        Text("删除", color = Color(0xFFEF5350), fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭", color = colors.textSecondary) }
        },
        containerColor = colors.cardBg,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary
    )
}

/** 修改已保存配置对话框：允许修改名称和配置参数 */
@Composable
private fun EditSavedConfigDialog(
    initial: SavedConfigEntry,
    onSave: (String, NasConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalConfigColors.current
    var editName by remember { mutableStateOf(initial.name) }
    val editConfig = initial.config
    var editHost by remember { mutableStateOf(editConfig.host) }
    var editPort by remember { mutableStateOf(editConfig.port.toString()) }
    var editShare by remember { mutableStateOf(editConfig.share) }
    var editPath by remember { mutableStateOf(editConfig.path) }
    var editUsername by remember { mutableStateOf(editConfig.username) }
    var editPassword by remember { mutableStateOf(editConfig.password) }
    var editDomain by remember { mutableStateOf(editConfig.domain) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改配置", fontSize = 16.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text("配置名称") },
                    placeholder = { Text("示例：客厅 NAS") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = darkFieldColors()
                )
                OutlinedTextField(
                    value = editHost,
                    onValueChange = { editHost = it },
                    label = { Text("NAS 地址") },
                    placeholder = { Text("示例：192.168.1.100") },
                    supportingText = { Text("NAS 的 IP 地址或主机名") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = darkFieldColors()
                )
                OutlinedTextField(
                    value = editPort,
                    onValueChange = { editPort = it.filter { c -> c.isDigit() } },
                    label = { Text("SMB 端口") },
                    placeholder = { Text("示例：445") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = darkFieldColors()
                )
                OutlinedTextField(
                    value = editShare,
                    onValueChange = { editShare = it },
                    label = { Text("共享文件夹名称") },
                    placeholder = { Text("示例：videos") },
                    supportingText = { Text("只填文件夹名称，不要填完整路径") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = darkFieldColors()
                )
                OutlinedTextField(
                    value = editPath,
                    onValueChange = { editPath = it },
                    label = { Text("视频目录") },
                    placeholder = { Text("示例：2024") },
                    supportingText = { Text("留空表示直接播共享根目录") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = darkFieldColors()
                )
                OutlinedTextField(
                    value = editUsername,
                    onValueChange = { editUsername = it },
                    label = { Text("用户名") },
                    placeholder = { Text("示例：zhangyong") },
                    supportingText = { Text("Windows 登录账号；匿名访问填 guest") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = darkFieldColors()
                )
                OutlinedTextField(
                    value = editPassword,
                    onValueChange = { editPassword = it },
                    label = { Text("密码") },
                    placeholder = { Text("示例：该账号的登录密码") },
                    supportingText = { Text("匿名访问留空") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = darkFieldColors()
                )
                OutlinedTextField(
                    value = editDomain,
                    onValueChange = { editDomain = it },
                    label = { Text("域") },
                    placeholder = { Text("示例：WORKGROUP") },
                    supportingText = { Text("绝大多数情况留空") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = darkFieldColors()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (editName.isNotBlank()) {
                        onSave(editName.trim(), NasConfig(
                            host = editHost.trim(),
                            port = editPort.toIntOrNull() ?: 445,
                            share = editShare.trim(),
                            path = editPath.trim(),
                            username = editUsername.trim(),
                            password = editPassword,
                            domain = editDomain.trim(),
                            randomMode = editConfig.randomMode,
                            sourceType = editConfig.sourceType,
                            localTreeUri = editConfig.localTreeUri,
                            localDisplayPath = editConfig.localDisplayPath,
                            showImages = editConfig.showImages,
                            showVideos = editConfig.showVideos,
                            recursive = editConfig.recursive,
                            defaultMuted = editConfig.defaultMuted
                        ))
                    }
                },
                enabled = editName.isNotBlank()
            ) { Text("保存修改", color = Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = colors.textSecondary) }
        },
        containerColor = colors.cardBg,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary
    )
}
