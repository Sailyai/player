package com.zy.nasshortvideo.ui

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.zy.nasshortvideo.NasConfig
import com.zy.nasshortvideo.player.PlaylistManager
import com.zy.nasshortvideo.player.SmbDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 主题色（与设置页一致）
private val Accent = Color(0xFF6C5CE7)

/**
 * 短视频式播放页：
 * - VerticalPager 上下滑切换（上滑下一个，下滑上一个）
 * - 点击画面 播放/暂停
 * - 顶部：来源 + 视频数 + 静音 + 设置 + 退出
 * - 底部：文件名 + 进度/时长 + 序号 + 随机/顺序切换
 * - 沉浸式全屏
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerScreen(
    activity: ComponentActivity,
    config: NasConfig,
    onOpenConfig: () -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var randomMode by remember { mutableStateOf(config.randomMode) }
    val isLocal = config.sourceType == "local"
    val playlist = remember { PlaylistManager(config, context) }

    // 沉浸式全屏：隐藏状态栏和导航栏（滑动可临时唤出），离开播放页时恢复
    DisposableEffect(Unit) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // 初始加载（SMB 阻塞 IO 需在后台线程执行）
    LaunchedEffect(Unit) {
        loading = true
        loadError = null
        val result = withContext(Dispatchers.IO) { playlist.load() }
        result.fold(
            onSuccess = { loading = false },
            onFailure = { e ->
                loadError = e.message?.let { "${e.javaClass.simpleName}: $it" }
                    ?: "${e.javaClass.simpleName}"
                loading = false
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose { playlist.close() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when {
            loading -> Box(Modifier.fillMaxSize()) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White
                )
                ExitButton(onExit, Modifier.align(Alignment.TopEnd))
            }

            loadError != null -> Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    Icons.Filled.Warning,
                    contentDescription = null,
                    tint = Color(0xFFEF5350),
                    modifier = Modifier.size(48.dp)
                )
                Text(loadError ?: "", color = Color.White, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onOpenConfig) { Text("返回设置") }
                    OutlinedButton(onClick = onExit) { Text("退出", color = Color.White) }
                }
            }

            playlist.size > 0 -> {
                val pagerState = rememberPagerState(
                    initialPage = 0,
                    initialPageOffsetFraction = 0f
                ) { playlist.size }

                // 单播放器实例：翻页换 MediaItem
                val player = remember {
                    val factory = if (isLocal) {
                        androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context)
                    } else {
                        androidx.media3.exoplayer.source.DefaultMediaSourceFactory(
                            SmbDataSource.Factory { playlist.client!! }
                        )
                    }
                    ExoPlayer.Builder(context)
                        .setMediaSourceFactory(factory)
                        .build()
                        .apply {
                            repeatMode = Player.REPEAT_MODE_OFF
                            playWhenReady = true
                        }
                }

                var playerError by remember { mutableStateOf<String?>(null) }
                var muted by remember { mutableStateOf(false) }
                var positionMs by remember { mutableStateOf(0L) }
                var durationMs by remember { mutableStateOf(0L) }
                // 点按提示图标：tapShowsPause = true 显示暂停图标，false 显示播放图标
                var showTapIcon by remember { mutableStateOf(false) }
                var tapShowsPause by remember { mutableStateOf(false) }

                DisposableEffect(player) {
                    val listener = object : Player.Listener {
                        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                            playerError = buildString {
                                append("播放错误: ")
                                append(error.errorCodeName)
                                error.message?.let { append("\n").append(it) }
                                error.cause?.message?.let { append("\n原因: ").append(it) }
                            }
                        }
                    }
                    player.addListener(listener)
                    onDispose {
                        player.removeListener(listener)
                        player.release()
                    }
                }

                // 播放进度 / 时长轮询
                LaunchedEffect(player) {
                    while (true) {
                        delay(500)
                        val d = player.duration
                        if (d > 0 && d != C.TIME_UNSET) durationMs = d
                        positionMs = player.currentPosition.coerceAtLeast(0)
                    }
                }

                // 点按提示图标自动消失
                LaunchedEffect(showTapIcon) {
                    if (showTapIcon) {
                        delay(900)
                        showTapIcon = false
                    }
                }

                // 翻页监听：换源播放
                LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) {
                    snapshotFlow { pagerState.currentPage }
                        .collect { page ->
                            playerError = null
                            val f = playlist.getForPage(page) ?: return@collect
                            val uri = if (isLocal) {
                                android.net.Uri.parse(f.path)
                            } else {
                                android.net.Uri.parse("nassmb://share/${f.path}")
                            }
                            player.setMediaItem(MediaItem.fromUri(uri))
                            player.prepare()
                            player.play()
                        }
                }

                // 播完自动下一个
                val scope = rememberCoroutineScope()
                LaunchedEffect(player) {
                    while (true) {
                        delay(500)
                        if (player.playbackState == Player.STATE_ENDED) {
                            // 如果当前页不是最后一页，滑到下一页
                            if (pagerState.currentPage < playlist.size - 1) {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            } else {
                                // 循环：回到 0（随机模式下重新洗牌）
                                if (randomMode) {
                                    playlist.setRandomMode(true)
                                }
                                scope.launch {
                                    pagerState.animateScrollToPage(0)
                                }
                            }
                            // 等 animate 完成避免重复触发
                            delay(1000)
                        }
                    }
                }

                /** 点按画面：播放/暂停切换 */
                fun togglePlayPause() {
                    val wasPlaying = player.isPlaying
                    if (wasPlaying) player.pause() else player.play()
                    tapShowsPause = !wasPlaying
                    showTapIcon = true
                }

                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    VideoPage(
                        player = player,
                        isActive = pagerState.currentPage == page,
                        onTap = ::togglePlayPause
                    )
                }

                // 播放器错误浮层
                playerError?.let { err ->
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                            .background(Color(0xCC000000), MaterialTheme.shapes.medium)
                            .padding(16.dp)
                            .clickableNoRipple { playerError = null },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = Color(0xFFEF5350),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(err, color = Color.White, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                playerError = null
                                player.prepare()
                                player.play()
                            }) { Text("重试") }
                            OutlinedButton(onClick = onOpenConfig) { Text("返回设置", color = Color.White) }
                            OutlinedButton(onClick = onExit) { Text("退出", color = Color.White) }
                        }
                        Text("点击空白处关闭", color = Color.Gray, fontSize = 10.sp)
                    }
                }

                // 点按播放/暂停提示图标
                if (showTapIcon) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(72.dp)
                            .background(Color(0x66000000), RoundedCornerShape(36.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (tapShowsPause) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                // 顶部信息条（渐变遮罩保证可读性）
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xB3000000), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 左侧：来源 + 视频数
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Accent.copy(alpha = 0.85f)
                            ) {
                                Text(
                                    if (isLocal) "本机文件夹" else "SMB 远程",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                "已加载 ${playlist.size} 个视频",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp
                            )
                        }
                        // 右侧：静音 / 设置 / 退出
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = {
                                muted = !muted
                                player.volume = if (muted) 0f else 1f
                            }) {
                                Icon(
                                    if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (muted) "取消静音" else "静音",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = onOpenConfig) {
                                Icon(
                                    Icons.Filled.Settings,
                                    contentDescription = "设置",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = onExit) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "退出",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                // 底部：文件名 + 进度/时长 + 序号 + 随机/顺序
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xB3000000))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val cur = playlist.getForPage(pagerState.currentPage)
                    Text(
                        cur?.name ?: "",
                        color = Color.White,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center
                    )
                    // 进度条
                    val progress = if (durationMs > 0) {
                        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                    } else 0f
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = Accent,
                        trackColor = Color(0x33FFFFFF)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${formatTime(positionMs)} / ${formatTime(durationMs)}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${(pagerState.currentPage % playlist.size) + 1} / ${playlist.size}",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                            FilterChip(
                                selected = randomMode,
                                onClick = {
                                    randomMode = !randomMode
                                    playlist.setRandomMode(randomMode)
                                },
                                label = {
                                    Text(
                                        if (randomMode) "随机" else "顺序",
                                        fontSize = 12.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0x33000000),
                                    selectedContainerColor = Accent.copy(alpha = 0.8f),
                                    labelColor = Color.White,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            else -> Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("目录里没有视频文件", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onOpenConfig) { Text("返回设置") }
                    OutlinedButton(onClick = onExit) { Text("退出", color = Color.White) }
                }
            }
        }
    }
}

/** 无波纹点击 */
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    pointerInput(onClick) { detectTapGestures { onClick() } }

/** 右上角退出按钮（加载中/异常状态用） */
@Composable
private fun BoxScope.ExitButton(onExit: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onExit, modifier = modifier.padding(8.dp)) {
        Icon(
            Icons.Filled.Close,
            contentDescription = "退出",
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
    }
}

/** 毫秒 → mm:ss 或 h:mm:ss */
private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/**
 * 单页视频渲染：AndroidView 复用同一个 ExoPlayer
 * 非当前页不渲染视频画面（避免闪烁）
 */
@Composable
fun VideoPage(
    player: ExoPlayer,
    isActive: Boolean,
    onTap: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { onTap() } }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            },
            update = { view ->
                if (isActive) {
                    if (view.player != player) view.player = player
                    view.visibility = android.view.View.VISIBLE
                } else {
                    // 非当前页：隐藏
                    view.visibility = android.view.View.INVISIBLE
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
