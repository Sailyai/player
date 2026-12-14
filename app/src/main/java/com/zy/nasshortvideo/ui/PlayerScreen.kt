package com.zy.nasshortvideo.ui

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.zy.nasshortvideo.ConfigStore
import com.zy.nasshortvideo.NasConfig
import com.zy.nasshortvideo.R
import com.zy.nasshortvideo.player.PlaylistManager
import com.zy.nasshortvideo.player.SmbDataSource
import com.zy.nasshortvideo.smb.NasFile
import com.zy.nasshortvideo.smb.SmbClient
import com.zy.nasshortvideo.smb.SmbClientHolder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 主题色来自 UiTheme.kt（与设置页、目录面板共用同一套）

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
    onExit: () -> Unit,
    settingsOpen: Boolean = false, // 设置浮层打开时为 true，暂停播放；关闭后无更改则恢复
    /** 可选：MainActivity 后台预扫描结果（splash 期间就开始列目录，首批到时 UI 立即拿到第一个视频） */
    preScannedFiles: StateFlow<List<NasFile>>? = null
) {
    val context = LocalContext.current
    val view = LocalView.current

    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var randomMode by remember { mutableStateOf(config.randomMode) }
    val isLocal = config.sourceType == "local"
    // SMB 模式注入 MainActivity 已预热的共享连接，避免进入播放页时再走一次 TCP+认证+共享挂载
    val playlist = remember(config) {
        PlaylistManager(
            config,
            context,
            smbClient = if (isLocal) null else SmbClientHolder.current()
        )
    }

    // 全屏切换状态（实际方向判断在播放器分支内实时读取资源方向）
    var isFullscreen by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(true) }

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

    // 初始加载（SMB 阻塞 IO 需在后台线程执行；增量加载边扫边出，UI 无需等全量扫描完成）
    LaunchedEffect(Unit) {
        loading = true
        loadError = null
        val result = withContext(Dispatchers.IO) { playlist.loadIncremental() }
        result.fold(
            onSuccess = { loading = false },
            onFailure = { e ->
                // 增量已扫出部分文件：保留可播放内容，不视为失败
                if (playlist.size == 0) {
                    loadError = e.message?.let { "${e.javaClass.simpleName}: $it" }
                        ?: "${e.javaClass.simpleName}"
                }
                loading = false
            }
        )
    }

    // 接收 MainActivity 后台预扫描结果（去重追加；与本地扫描并行运行也安全，addFiles 会去重）。
    // 冷启动 splash 期间第一批往往已到达，UI 切到播放页时第一个视频文件已就绪
    LaunchedEffect(preScannedFiles) {
        preScannedFiles?.collect { files ->
            if (files.isNotEmpty()) playlist.addFiles(files)
        }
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
            // 首个目录尚未扫出任何文件：先显示 UI（进度 + 设置/退出按键），视频到了再切走
            loading && playlist.size == 0 -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = Color.White)
                Spacer(Modifier.height(16.dp))
                Text("正在加载视频列表...", color = Color.White, fontSize = 14.sp)
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onOpenConfig) { Text("设置") }
                    OutlinedButton(onClick = onExit) { Text("退出", color = Color.White) }
                }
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
                // 关键：订阅播放列表，使本分支在列表变化（切目录、增量扫描）时重建。
                // 此前没有订阅，size 虽是实时读取，但变化不会触发重组，
                // 导致 Pager 的 pageCount 与真实列表长度长期不同步 → 越界闪退。
                val filesState by playlist.files.collectAsState()
                val playlistSize = filesState.size

                val pagerState = rememberPagerState(
                    initialPage = 0,
                    initialPageOffsetFraction = 0f
                ) { playlistSize }

                // 列表长度变化时把 pager 收到合法页，防止越界。
                // 必须放在组合期之外（LaunchedEffect），否则会触发重组循环。
                LaunchedEffect(playlistSize) {
                    if (playlistSize > 0 && pagerState.currentPage >= playlistSize) {
                        pagerState.scrollToPage(playlistSize - 1)
                    }
                }
                var mediaMaps by remember {
                    mutableStateOf(buildMediaIndexMaps(playlist.files.value))
                }

                /** 按当前播放列表快照重建映射 */
                fun buildMediaMaps(): MediaIndexMaps = buildMediaIndexMaps(playlist.files.value)

                // 单播放器实例 + 整表预置：一次 prepare，翻页用 seekTo 秒切（相邻项 ExoPlayer 自动预加载）
                val player = remember {
                    val p2m = mediaMaps.pageToMedia

                    val factory = if (isLocal) {
                        androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context)
                    } else {
                        androidx.media3.exoplayer.source.DefaultMediaSourceFactory(
                            SmbDataSource.Factory { playlist.client!! }
                        )
                    }
                    // 更大缓存窗口：SMB 慢网下减少 rebuffer，播放更顺滑
                    val loadControl = DefaultLoadControl.Builder()
                        .setBufferDurationsMs(
                            DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
                            90_000,
                            DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS,
                            DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
                        )
                        .build()
                    val items = ArrayList<MediaItem>()
                    for (page in 0 until playlistSize) {
                        val f = playlist.getForPage(page) ?: continue
                        if (f.isImage) continue
                        val uri = if (isLocal) android.net.Uri.parse(f.path)
                                  else android.net.Uri.parse("nassmb://share/${f.path}")
                        items.add(MediaItem.fromUri(uri))
                    }
                    ExoPlayer.Builder(context)
                        .setMediaSourceFactory(factory)
                        .setLoadControl(loadControl)
                        .build()
                        .apply {
                            repeatMode = Player.REPEAT_MODE_OFF
                            volume = if (config.defaultMuted) 0f else 1f // 默认静音开关
                            playWhenReady = true
                            if (items.isNotEmpty()) {
                                setMediaItems(items, p2m[0] ?: 0, 0L)
                                prepare()
                                if (playlist.getForPage(0)?.isImage != true) play()
                            }
                        }
                }

                val scope = rememberCoroutineScope()

                // 设置浮层：记录打开前是否在播放，关闭时（无更改）恢复播放
                var wasPlayingBeforeSettings by remember { mutableStateOf(false) }
                LaunchedEffect(settingsOpen) {
                    if (settingsOpen) {
                        wasPlayingBeforeSettings = player.isPlaying
                        player.pause()
                    } else if (wasPlayingBeforeSettings) {
                        player.play()
                        wasPlayingBeforeSettings = false
                    }
                }

                /** 全屏切换：实时读取当前资源方向（横屏→横屏，竖屏→保持竖屏不旋转） */
                fun toggleFullscreen() {
                    isFullscreen = !isFullscreen
                    if (isFullscreen) {
                        val cur = playlist.getForPage(pagerState.currentPage)
                        val landscape = if (cur?.isImage == true) {
                            isLandscape // 图片方向由加载回调更新
                        } else {
                            val v = player.videoSize
                            if (v.width > 0 && v.height > 0) isVideoLandscape(v)
                            else isLandscape
                        }
                        activity.requestedOrientation = if (landscape) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT // 竖屏资源不旋转
                        }
                    } else {
                        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                }

                // 全屏播放时按系统返回键 → 退出全屏（而非退出应用）
                BackHandler(enabled = isFullscreen) {
                    toggleFullscreen()
                }

                /** 随机/顺序切换或列表循环时重建播放器列表，跟随最新顺序 */
                fun rebuildPlayerPlaylist(targetPage: Int = pagerState.currentPage) {
                    val maps = buildMediaMaps()
                    mediaMaps = maps
                    val p2m = maps.pageToMedia
                    val items = ArrayList<MediaItem>()
                    // 必须用实时长度：本函数常在切换目录之后立刻调用，
                    // 组合期的 playlistSize 是旧快照，会让时间线与真实列表错位。
                    for (page in 0 until playlist.size) {
                        val f = playlist.getForPage(page) ?: continue
                        if (f.isImage) continue
                        val uri = if (isLocal) android.net.Uri.parse(f.path)
                                  else android.net.Uri.parse("nassmb://share/${f.path}")
                        items.add(MediaItem.fromUri(uri))
                    }
                    if (items.isEmpty()) return
                    // 注意必须用 targetPage 判断：切目录后 pagerState.currentPage 可能还是旧页，
                    // 用旧页会误判图片页/视频页，导致该播放时暂停或该暂停时播放
                    val isImagePage = playlist.getForPage(targetPage)?.isImage == true
                    // 媒体索引必须落在 items 范围内，否则 ExoPlayer 会抛
                    // IllegalArgumentException 直接闪退（切目录后映射与列表可能短暂不一致）
                    val mediaIdx = (p2m[targetPage] ?: 0).coerceIn(0, items.size - 1)
                    player.setMediaItems(items, mediaIdx, 0L)
                    player.prepare()
                    if (isImagePage) player.pause() else player.play()
                }

                /**
                 * 切范围/跳文件的统一出口。
                 *
                 * 顺序严格是「先收 pager → 再重建时间线」。反过来的话，
                 * 列表长度已经变了而 pagerState.currentPage 仍指向旧页号，
                 * Pager 在组合期会因越界直接崩溃——这是切换目录闪退的根因。
                 */
                suspend fun rebootToPage(page: Int) {
                    // 用实时长度：本函数在切换目录之后调用，组合期快照已过期
                    val liveSize = playlist.size
                    val safe = page.coerceIn(0, (liveSize - 1).coerceAtLeast(0))
                    if (pagerState.currentPage != safe) {
                        pagerState.scrollToPage(safe)
                    }
                    rebuildPlayerPlaylist(safe)
                }

                /** 增量同步播放器时间线：把新扫出的媒体项追加到时间线末尾（不打断当前播放），并刷新页↔媒体映射 */
                fun syncPlayerTimeline() {
                    // 只在"列表比时间线还长"时追加。
                    // 切目录后列表可能变短，此时旧映射会让 fromPage 算错而重复追加，
                    // 造成时间线与列表错位 → seekTo 跳错视频甚至越界崩溃。
                    val lastBuiltPage = mediaMaps.mediaToPage.keys.maxOrNull() ?: -1
                    val fromPage = lastBuiltPage + 1
                    // 用实时长度，理由同 rebuildPlayerPlaylist
                    val liveSize = playlist.size
                    if (fromPage in 0 until liveSize && player.mediaItemCount <= lastBuiltPage.coerceAtLeast(0)) {
                        val newItems = ArrayList<MediaItem>()
                        for (page in fromPage until liveSize) {
                            val f = playlist.getForPage(page) ?: continue
                            if (f.isImage) continue
                            val uri = if (isLocal) android.net.Uri.parse(f.path)
                                      else android.net.Uri.parse("nassmb://share/${f.path}")
                            newItems.add(MediaItem.fromUri(uri))
                        }
                        if (newItems.isNotEmpty()) {
                            player.addMediaItems(player.mediaItemCount, newItems)
                        }
                    }
                    // 无论是否有新项，都刷新映射
                    mediaMaps = buildMediaMaps()
                }

                // 列表增长（增量扫描出新文件）时，把新增媒体项追加到播放器时间线
                LaunchedEffect(Unit) {
                    playlist.files.collect { syncPlayerTimeline() }
                }

                var playerError by remember { mutableStateOf<String?>(null) }
                var muted by remember { mutableStateOf(config.defaultMuted) }
                // Broken pipe / IO 异常自动重试计数（避免无限重试）
                var ioRetryCount by remember { mutableStateOf(0) }
                // 解除静音需二次确认
                var showUnmuteConfirm by remember { mutableStateOf(false) }
                // 静音状态变化时保存到配置，下次进入播放时记住上一次的状态
                LaunchedEffect(muted) {
                    ConfigStore.save(context, config.copy(defaultMuted = muted))
                }
                var positionMs by remember { mutableStateOf(0L) }
                var durationMs by remember { mutableStateOf(0L) }
                // 点按提示图标：tapShowsPause = true 显示暂停图标，false 显示播放图标
                var showTapIcon by remember { mutableStateOf(false) }
                var tapShowsPause by remember { mutableStateOf(false) }
                // 目录面板开关
                var showDirPanel by remember { mutableStateOf(false) }
                // 切换目录失败时的提示（目标目录没有可播放媒体）
                var dirSwitchError by remember { mutableStateOf<String?>(null) }
                // 目录树版本号：knownDirs 变化时用于驱动面板刷新（扫描进行中目录会持续增多）
                var dirTreeVersion by remember { mutableStateOf(0) }
                LaunchedEffect(Unit) {
                    playlist.files.collect { dirTreeVersion++ }
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(player, lifecycleOwner) {
                    // 应用切到后台时自动暂停播放
                    val lifecycleObserver = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_STOP) {
                            player.pause()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

                    val listener = object : Player.Listener {
                        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                            // Broken pipe / IO 类错误：清理失效 SMB 连接后自动重连重试（有限次数）
                            val isIoError =
                                error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                                error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                                error.cause?.message?.contains("Broken pipe", true) == true ||
                                error.cause?.cause?.message?.contains("Broken pipe", true) == true
                            if (isIoError && ioRetryCount < 3) {
                                ioRetryCount++
                                playlist.client?.invalidateConnection()
                                scope.launch {
                                    delay(500)
                                    player.prepare()
                                    player.play()
                                }
                                return
                            }
                            playerError = buildString {
                                append("播放错误: ")
                                append(error.errorCodeName)
                                error.message?.let { append("\n").append(it) }
                                error.cause?.message?.let { append("\n原因: ").append(it) }
                            }
                        }

                        // 视频宽高变化时更新横竖屏状态（供全屏方向判断，考虑旋转metadata）
                        override fun onVideoSizeChanged(videoSize: VideoSize) {
                            if (videoSize.width > 0 && videoSize.height > 0) {
                                isLandscape = isVideoLandscape(videoSize)
                            }
                        }

                        // 视频自然播完自动切换时同步翻页（手动翻页走 seekTo，reason 非 AUTO 不处理）
                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                                val page = mediaMaps.mediaToPage[player.currentMediaItemIndex]
                                if (page != null && page != pagerState.currentPage && !pagerState.isScrollInProgress) {
                                    scope.launch { pagerState.scrollToPage(page) }
                                }
                            }
                        }
                    }
                    player.addListener(listener)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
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

                // 目录切换失败提示自动消失
                LaunchedEffect(dirSwitchError) {
                    if (dirSwitchError != null) {
                        delay(2600)
                        dirSwitchError = null
                    }
                }

                // 翻页监听：换源播放（图片页则暂停播放，仅显示图片）
                LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) {
                    snapshotFlow { pagerState.currentPage }
                        .collect { page ->
                            playerError = null
                            ioRetryCount = 0
                            // 翻页前把已扫出的新文件同步进时间线，确保能跳转
                            syncPlayerTimeline()
                            val f = playlist.getForPage(page) ?: return@collect
                            if (f.isImage) {
                                player.pause()
                            } else {
                                val mi = mediaMaps.pageToMedia[page]
                                if (mi != null && player.currentMediaItemIndex != mi) {
                                    // 时间线已预置，seekTo 秒切，避免每次重新 prepare 的黑屏加载
                                    player.seekTo(mi, 0L)
                                }
                                player.play()
                            }
                        }
                }

                // 播完自动下一个
                LaunchedEffect(player) {
                    while (true) {
                        delay(500)
                        if (player.playbackState == Player.STATE_ENDED) {
                            // 先把增量扫描新出文件同步进时间线，避免播到末尾后无法跳转
                            syncPlayerTimeline()
                            // 如果当前页不是最后一页，滑到下一页
                            if (pagerState.currentPage < playlistSize - 1) {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            } else {
                                // 循环：回到 0（随机模式下重新洗牌并重建播放器列表）
                                if (randomMode) {
                                    playlist.setRandomMode(true)
                                    rebuildPlayerPlaylist(0)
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
                    val file = playlist.getForPage(page)
                    VideoPage(
                        file = file,
                        isLocal = isLocal,
                        client = playlist.client,
                        player = player,
                        isActive = pagerState.currentPage == page,
                        onTap = { if (file?.isImage != true) togglePlayPause() },
                        onPortraitChange = { portrait -> isLandscape = !portrait }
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

                if (!isFullscreen) {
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
                                if (loading) "正在加载 ${playlistSize} 个媒体..." else "已加载 ${playlistSize} 个媒体",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp
                            )
                        }
                        // 右侧：静音 / 设置 / 退出
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = {
                                // 静音直接生效；解除静音需二次确认
                                if (muted) {
                                    showUnmuteConfirm = true
                                } else {
                                    muted = true
                                    player.volume = 0f
                                }
                            }) {
                                Icon(
                                    if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (muted) "取消静音" else "静音",
                                    tint = Color.White
                                )
                            }
                            IconButton(onClick = { toggleFullscreen() }) {
                                Icon(
                                    Icons.Filled.Fullscreen,
                                    contentDescription = "全屏",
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
                }

                if (!isFullscreen) {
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

                    // 路径行：显示当前视频所在目录，右侧「查看文件」打开目录面板
                    if (cur != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.FolderOpen,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                if (cur.dir.isEmpty()) "共享根目录" else cur.dir,
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "查看文件",
                                color = Color(0xFFAFA9EC),
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .background(
                                        Color(0x33AFA9EC),
                                        RoundedCornerShape(9.dp)
                                    )
                                    .clickableNoRipple { showDirPanel = true }
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        cur?.name ?: "",
                        color = Color.White,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center
                    )
                    // 进度条（可拖动 seek，图片页不显示）
                    if (cur?.isImage != true) {
                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat().coerceAtLeast(1f)),
                            onValueChange = { va -> player.seekTo(va.toLong()) },
                            valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = Accent,
                                activeTrackColor = Accent,
                                inactiveTrackColor = Color(0x33FFFFFF)
                            )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (cur?.isImage == true) "图片" else "${formatTime(positionMs)} / ${formatTime(durationMs)}",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${(pagerState.currentPage % playlistSize) + 1} / ${playlistSize}",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                            FilterChip(
                                selected = randomMode,
                                onClick = {
                                    randomMode = !randomMode
                                    playlist.setRandomMode(randomMode)
                                    // 重建播放器列表，跟随新的随机顺序
                                    rebuildPlayerPlaylist()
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

                // 全屏时：右上角退出全屏 / 退出
                if (isFullscreen) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = { toggleFullscreen() }) {
                            Icon(Icons.Filled.FullscreenExit, "退出全屏", tint = Color.White)
                        }
                        IconButton(onClick = onExit) {
                            Icon(Icons.Filled.Close, "退出", tint = Color.White)
                        }
                    }
                }

                // 目录面板：查看当前视频所在目录，并把播放范围切到该目录或其上层
                if (showDirPanel) {
                    val curFile = playlist.getForPage(pagerState.currentPage)
                    // dirTreeVersion 仅用于在扫描增量到达时触发重组刷新目录树
                    @Suppress("UNUSED_EXPRESSION")
                    dirTreeVersion
                    DirTreeSheet(

                        videoName = curFile?.name ?: "",
                        videoPath = curFile?.path ?: "",
                        currentDir = curFile?.dir ?: "",
                        playScope = playlist.currentScope,
                        recursive = config.recursive,
                        treeVersion = dirTreeVersion,

                        childDirsOf = { playlist.childDirsOf(it) },
                        countInScope = { playlist.countInScope(it) },
                        countDirect = { playlist.countDirect(it) },
                        filesInDir = { playlist.filesInDir(it) },
                        currentFilePath = curFile?.path ?: "",
                        onPlayFile = { target ->
                            // 直接跳到该文件播放：若它不在当前播放范围内，
                            // 先把范围切到它的目录，再定位到它
                            showDirPanel = false
                            scope.launch {
                                val targetDir = target.dir
                                if (playlist.currentScope != targetDir) {
                                    val ok = withContext(Dispatchers.IO) {
                                        playlist.switchScope(targetDir, target.path)
                                    }
                                    if (!ok) {
                                        dirSwitchError = "无法切换到「${targetDir.ifEmpty { "共享根目录" }}」"
                                        return@launch
                                    }
                                }
                                // 同上：协程内必须读实时长度，组合期快照会过期
                                val idx = (0 until playlist.size).firstOrNull {
                                    playlist.getForPage(it)?.path == target.path
                                } ?: return@launch
                                rebootToPage(idx)
                            }
                        },
                        onSelect = { targetDir ->
                            showDirPanel = false
                            val keepPath = curFile?.path
                            // 切换范围可能需要按需扫描（目标目录尚未扫过），
                            // 所以放到协程里做，避免阻塞主线程。
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    playlist.switchScope(targetDir, keepPath)
                                }
                                if (!ok) {
                                    // 该目录确实没有可播放媒体：switchScope 已自动回滚，
                                    // 这里只给出提示，不动播放器状态（避免空时间线崩溃）
                                    dirSwitchError = "「${targetDir.ifEmpty { "共享根目录" }}」下没有可播放的媒体文件"
                                    return@launch
                                }
                                // 注意：这里必须读 playlist.size 而不是组合期的 playlistSize，
                                // 协程在切换后才执行，playlistSize 是旧快照会算出越界页。
                                val liveSize = playlist.size
                                val newIdx = if (keepPath != null) {
                                    (0 until liveSize).firstOrNull {
                                        playlist.getForPage(it)?.path == keepPath
                                    }
                                } else null
                                // 顺序很重要：先把 pager 收到合法页，再重建时间线。
                                // 列表长度已变而 currentPage 仍是旧值时，pager 会越界崩溃。
                                val safePage = (newIdx ?: 0)
                                    .coerceIn(0, (liveSize - 1).coerceAtLeast(0))
                                rebootToPage(safePage)
                            }
                        },
                        onDismiss = { showDirPanel = false }
                    )
                }

                // 目录切换失败提示
                dirSwitchError?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 140.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Text(
                            msg,
                            color = Color.White,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .background(Color(0xCC000000), RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }

                // 解除静音二次确认
                if (showUnmuteConfirm) {
                    AlertDialog(
                        onDismissRequest = { showUnmuteConfirm = false },
                        title = { Text("解除静音", color = Color.White, fontSize = 16.sp) },
                        text = { Text("确定要取消静音、恢复声音吗？", color = Color.White, fontSize = 14.sp) },
                        confirmButton = {
                            TextButton(onClick = {
                                muted = false
                                player.volume = 1f
                                showUnmuteConfirm = false
                            }) { Text("确定", color = Accent) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showUnmuteConfirm = false }) { Text("取消", color = Color.Gray) }
                        },
                        containerColor = Color(0xFF1C1C1E),
                        titleContentColor = Color.White,
                        textContentColor = Color.White
                    )
                }

                // 增量扫描仍在进行：半透明浮层提示，但 UI/按键已全部可用（视频先出、无需等全量）
                if (loading) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp)
                            .background(Color(0x99000000), MaterialTheme.shapes.medium)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Text("仍在加载更多视频...", color = Color.White, fontSize = 12.sp)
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

/**
 * 页 ↔ 播放器时间线索引的双向映射。
 * 图片页不进入播放器时间线（时间线只放视频），因此两个方向的索引并不相等，需要显式维护。
 */
private data class MediaIndexMaps(
    val pageToMedia: Map<Int, Int>,
    val mediaToPage: Map<Int, Int>
) {
    companion object {
        val EMPTY = MediaIndexMaps(emptyMap(), emptyMap())
    }
}

/** 按给定播放列表快照构建 页↔媒体索引 映射（纯函数，可在任意线程安全调用） */
private fun buildMediaIndexMaps(files: List<NasFile>): MediaIndexMaps {
    val p2m = HashMap<Int, Int>()
    val m2p = HashMap<Int, Int>()
    var mediaIndex = 0
    for (page in files.indices) {
        if (files[page].isImage) continue
        p2m[page] = mediaIndex
        m2p[mediaIndex] = page
        mediaIndex++
    }
    return MediaIndexMaps(p2m, m2p)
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
 * 判断视频是否横屏。
 * 竖拍视频常带 90°/270° 旋转 metadata（unappliedRotationDegrees），像素宽>高但显示为竖屏，需旋转后比较。
 */
private fun isVideoLandscape(size: VideoSize): Boolean {
    val rotated = size.unappliedRotationDegrees == 90 || size.unappliedRotationDegrees == 270
    val w = if (rotated) size.height else size.width
    val h = if (rotated) size.width else size.height
    return w >= h
}

/**
 * 计算旋转 90°/270° 后保持内容完整等比显示的缩放修正系数（否则画面会被压扁/裁切）。
 * 内容先以 ContentScale.Fit 适配到容器，旋转后宽高互换，需按新方向重新适配。
 */
private fun rotationScaleCorrection(
    contentW: Int,
    contentH: Int,
    viewW: Int,
    viewH: Int,
    rotation: Float
): Float {
    if (contentW <= 0 || contentH <= 0 || viewW <= 0 || viewH <= 0) return 1f
    if (rotation != 90f && rotation != 270f) return 1f
    val w = viewW.toFloat()
    val h = viewH.toFloat()
    val cw = contentW.toFloat()
    val ch = contentH.toFloat()
    val s0 = min(w / cw, h / ch)                       // 未旋转时的 fit 缩放
    val corr = min(w / ch, h / cw) / s0                // 旋转后完整显示需要的缩放系数
    return if (corr.isFinite() && corr > 0f) corr else 1f
}

/** 位图字节数超过该值视为超大图（接近 Canvas 100MB 绘制上限的 99MB），走图库式按需区域解码，避免系统崩溃 */
private const val HUGE_IMAGE_BYTES = 99L * 1024 * 1024

/** 超大图预览缩略图的最大边长（首屏先显示缩略图，内存 ~16MB 以内） */
private const val PREVIEW_IMAGE_EDGE = 2048

/** 图片解码后允许的最大边长（通用下采样上限） */
private const val MAX_IMAGE_EDGE = 4096

/**
 * 只读图片尺寸（不解码像素，SMB/本地流通用）。
 * 超大图（高像素照片/全景图）直接 decode 会得到数百 MB 位图，绘制时抛出
 * "Canvas: trying to draw too large(...) bitmap" 崩溃。这里先只读尺寸，再决定解码策略。
 */
private fun readImageBounds(inputProvider: () -> InputStream?): Pair<Int, Int>? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    inputProvider()?.use { BitmapFactory.decodeStream(it, null, opts) }
    return if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
}

/** 普通图片：全量原画解码（不做任何压缩） */
private fun decodeFullImage(inputProvider: () -> InputStream?): Bitmap? =
    inputProvider()?.use { input ->
        BitmapFactory.decodeStream(input, null, BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })
    }

/**
 * 解码图片并限制最大边长（等比下采样，供超大图预览缩略图使用）。
 */
private fun decodeImageSampled(
    inputProvider: () -> InputStream?,
    maxEdge: Int = MAX_IMAGE_EDGE
): Bitmap? {
    // 第一遍：只读尺寸
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    inputProvider()?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
    if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

    // 计算采样倍数：限制最大边长 <= maxEdge
    var sample = 1
    val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
    while (maxDim / (sample * 2) >= maxEdge) sample *= 2

    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return inputProvider()?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
}

/**
 * 创建超大图的按需区域解码器（图库式：放大时才解码可见区域的原图像素）。
 * BitmapRegionDecoder 需要随机访问源，因此把超大图复制到缓存文件后创建。
 */
private fun createRegionDecoder(
    isLocal: Boolean,
    context: Context,
    file: NasFile,
    client: SmbClient?,
    cacheDir: File
): BitmapRegionDecoder? {
    val cachePath = File(cacheDir, "img_${file.name.hashCode()}_${file.path.hashCode()}.reg").absolutePath
    return try {
        if (isLocal) {
            context.contentResolver.openInputStream(Uri.parse(file.path))?.use { input ->
                FileOutputStream(cachePath).use { out -> input.copyTo(out) }
            }
        } else {
            client?.openStream(file.path, 0L)?.use { input ->
                FileOutputStream(cachePath).use { out -> input.copyTo(out) }
            }
        }
        BitmapRegionDecoder.newInstance(cachePath, false)
    } catch (_: Exception) {
        null
    }
}

/**
 * 计算当前视口在原图像素坐标系中的可见区域矩形，及合适的解码采样倍数。
 * vw/vh 容器像素；ow/oh 原图像素；s 用户放大倍数；offsetX/Y 屏幕平移量。
 */
private fun computeVisibleRegion(
    vw: Int, vh: Int, ow: Int, oh: Int,
    s: Float, offsetX: Float, offsetY: Float
): Pair<Rect, Int> {
    if (vw <= 0 || vh <= 0 || ow <= 0 || oh <= 0) return Rect(0, 0, ow, oh) to 1
    val s0 = min(vw.toFloat() / ow, vh.toFloat() / oh) // 原图 fit 到容器的缩放
    val rel = s0 * s                                   // 每原图像素对应的屏幕像素数
    val visW = vw / rel
    val visH = vh / rel
    val cx = ow / 2f - offsetX / rel
    val cy = oh / 2f - offsetY / rel
    var left = (cx - visW / 2f).toInt().coerceIn(0, ow)
    var top = (cy - visH / 2f).toInt().coerceIn(0, oh)
    var right = (cx + visW / 2f).toInt().coerceIn(0, ow)
    var bottom = (cy + visH / 2f).toInt().coerceIn(0, oh)
    if (right <= left) right = (left + 1).coerceAtMost(ow)
    if (bottom <= top) bottom = (top + 1).coerceAtMost(oh)
    // 采样倍数：放大到 >=100%（rel>=1）时用原画质(sample=1)；仍缩小(<1)时按需采样，保证清晰度且不浪费内存
    var sample = 1
    if (rel < 1f) {
        while (sample * 2 <= 64 && rel * sample < 0.75f) sample *= 2
    }
    return Rect(left, top, right, bottom) to sample
}

/** 超大图加载结果 */
private data class LoadedHuge(
    val w: Int,
    val h: Int,
    val preview: Bitmap?,
    val dec: BitmapRegionDecoder?
)

/** 普通图加载结果 */
private data class LoadedNormal(val w: Int, val h: Int, val bmp: Bitmap?)

/**
 * 单页渲染：视频用 AndroidView 复用 ExoPlayer，图片用 Image
 * 非当前页不渲染画面（避免闪烁）
 * 支持双指缩放 + 拖动查看 + 一键还原
 */
@Composable
fun VideoPage(
    file: NasFile?,
    isLocal: Boolean,
    client: SmbClient?,
    player: ExoPlayer,
    isActive: Boolean,
    onTap: () -> Unit,
    onPortraitChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    var scale by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }
    var rotation by remember { mutableStateOf(0f) }
    // 显示容器尺寸（用于旋转后重新等比适配）
    var containerSize by remember { mutableStateOf(IntSize(0, 0)) }
    val isImage = file?.isImage == true
    // 普通图片位图（后台加载，全量原画）
    var bitmap by remember(file?.path) { mutableStateOf<Bitmap?>(null) }
    // 超大图：预览缩略图 + 按需区域解码器 + 当前可见区域位图
    var isHuge by remember(file?.path) { mutableStateOf(false) }
    var previewBitmap by remember(file?.path) { mutableStateOf<Bitmap?>(null) }
    var regionDecoder by remember(file?.path) { mutableStateOf<BitmapRegionDecoder?>(null) }
    var regionBitmap by remember(file?.path) { mutableStateOf<Bitmap?>(null) }
    var imageW by remember(file?.path) { mutableStateOf(0) }
    var imageH by remember(file?.path) { mutableStateOf(0) }
    var maxScale by remember { mutableStateOf(4f) }
    var lastRegionKey by remember(file?.path) { mutableStateOf<String?>(null) }

    // 内容原始宽高：图片用位图尺寸，视频用显示方向尺寸（考虑 metadata 旋转）
    val contentW: Int
    val contentH: Int
    if (isImage) {
        val bmp = bitmap
        contentW = bmp?.width ?: imageW
        contentH = bmp?.height ?: imageH
    } else {
        val vs = player.videoSize
        val rotatedMeta = vs.unappliedRotationDegrees == 90 || vs.unappliedRotationDegrees == 270
        contentW = if (rotatedMeta) vs.height else vs.width
        contentH = if (rotatedMeta) vs.width else vs.height
    }
    // 旋转 90/270 时按新方向重新等比缩放，避免画面被压扁
    val rotateCorr = rotationScaleCorrection(
        contentW, contentH, containerSize.width, containerSize.height, rotation
    )

    // 图片加载：普通图全量原画；超大图(>99MB)走图库式——先预览缩略图，放大时按需解码可见区域原图像素
    LaunchedEffect(file?.path) {
        if (!isImage) return@LaunchedEffect
        // 重置上一张图片的展示状态与解码器
        bitmap = null
        previewBitmap = null
        regionBitmap = null
        isHuge = false
        imageW = 0
        imageH = 0
        regionDecoder?.recycle()
        regionDecoder = null
        lastRegionKey = null
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val f = file!!
                val provider: () -> InputStream? = {
                    if (isLocal) context.contentResolver.openInputStream(Uri.parse(f.path))
                    else client?.openStream(f.path, 0L)
                }
                val bounds = readImageBounds(provider) ?: return@runCatching null
                val huge = bounds.first.toLong() * bounds.second * 4 > HUGE_IMAGE_BYTES
                if (huge) {
                    val preview = decodeImageSampled(provider, PREVIEW_IMAGE_EDGE)
                    val dec = createRegionDecoder(isLocal, context, f, client, context.cacheDir)
                    LoadedHuge(bounds.first, bounds.second, preview, dec)
                } else {
                    LoadedNormal(bounds.first, bounds.second, decodeFullImage(provider))
                }
            }.getOrNull()
        }
        when (loaded) {
            is LoadedHuge -> {
                imageW = loaded.w
                imageH = loaded.h
                isHuge = true
                previewBitmap = loaded.preview
                regionDecoder = loaded.dec
            }
            is LoadedNormal -> {
                imageW = loaded.w
                imageH = loaded.h
                bitmap = loaded.bmp
            }
            null -> {}
        }
    }

    // 图片方向回调：加载完成后上报横竖屏（供全屏方向判断）
    LaunchedEffect(imageW, imageH) {
        if (imageW > 0 && imageH > 0) onPortraitChange(imageH > imageW)
    }

    // 超大图放大时按需解码可见区域（图库式：放大才加载该区域原图像素，内存始终受控）
    LaunchedEffect(isHuge, scale, offsetX, offsetY, rotation, containerSize) {
        val dec = regionDecoder ?: return@LaunchedEffect
        val vw = containerSize.width
        val vh = containerSize.height
        if (!isHuge || rotation % 360f != 0f || scale <= 1.01f || vw <= 0 || vh <= 0 ||
            imageW <= 0 || imageH <= 0
        ) {
            regionBitmap = null
            return@LaunchedEffect
        }
        val (rect, sample) = computeVisibleRegion(vw, vh, imageW, imageH, scale, offsetX, offsetY)
        val key = "${rect.left},${rect.top},${rect.right},${rect.bottom},$sample"
        if (key == lastRegionKey) return@LaunchedEffect
        lastRegionKey = key
        delay(80) // 轻微防抖：滑动/缩放过程中不立刻解码，停顿后再加载
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                dec.decodeRegion(rect, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                })
            }.getOrNull()
        }
        if (regionDecoder === dec) regionBitmap = bmp
    }

    // 允许放大到查看原画质的上限（至少能 100% 看原始像素）
    LaunchedEffect(isHuge, imageW, imageH, containerSize) {
        if (imageW > 0 && containerSize.width > 0) {
            val s0 = min(containerSize.width.toFloat() / imageW, containerSize.height.toFloat() / imageH)
            maxScale = max(4f, (1f / s0).coerceAtMost(16f))
        }
    }

    // 切换图片时释放超大图解码器
    val decToRelease = regionDecoder
    DisposableEffect(file?.path) {
        onDispose { decToRelease?.recycle() }
    }

    // 手势：单击播放/暂停；双指缩放+平移（只在双指时消费事件，单指交给 VerticalPager 滑动）
    val gestureModifier = Modifier
        .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val event = awaitPointerEvent()
                    val pressedCount = event.changes.count { it.pressed }
                    if (pressedCount >= 2) {
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        val ns = (scale * zoom).coerceIn(1f, maxScale)
                        scale = ns
                        if (ns > 1.001f) {
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                        event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })
            }
        }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .then(gestureModifier)
    ) {
        if (isImage) {
            if (isHuge) {
                // 超大图：预览缩略图层 + 放大后的区域原画质层（图库式）
                Box(Modifier.fillMaxSize()) {
                    val pv = previewBitmap
                    if (pv != null) {
                        Image(
                            bitmap = pv.asImageBitmap(),
                            contentDescription = file?.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationZ = rotation
                                    scaleX = scale * rotateCorr
                                    scaleY = scale * rotateCorr
                                    translationX = offsetX
                                    translationY = offsetY
                                }
                        )
                    }
                    val rb = regionBitmap
                    if (rb != null && rotation % 360f == 0f && scale > 1.01f) {
                        Image(
                            bitmap = rb.asImageBitmap(),
                            contentDescription = file?.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = rotation }
                        )
                    } else if (pv == null) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = Color.White
                        )
                    }
                }
            } else {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = file?.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = rotation
                                scaleX = scale * rotateCorr
                                scaleY = scale * rotateCorr
                                translationX = offsetX
                                translationY = offsetY
                            }
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.White
                    )
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    // 从 XML 布局 inflate，使 PlayerView 使用 TextureView（SurfaceView 无法被旋转/缩放变换）
                    LayoutInflater.from(ctx)
                        .inflate(R.layout.player_view, null) as PlayerView
                },
                update = { view ->
                    if (isActive) {
                        if (view.player != player) view.player = player
                        view.visibility = android.view.View.VISIBLE
                    } else {
                        view.visibility = android.view.View.INVISIBLE
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = rotation
                        scaleX = scale * rotateCorr
                        scaleY = scale * rotateCorr
                        translationX = offsetX
                        translationY = offsetY
                    }
            )
        }

        // 底部控制：旋转 / 还原（还原在有缩放、平移或旋转时显示）
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0x99000000)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clickableNoRipple { rotation = (rotation + 90f) % 360f }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.RotateRight,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("旋转", color = Color.White, fontSize = 13.sp)
                }
            }
            if (scale > 1.001f || abs(offsetX) > 1f || abs(offsetY) > 1f || rotation % 360f != 0f) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0x99000000)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clickableNoRipple {
                                scale = 1f
                                offsetX = 0f
                                offsetY = 0f
                                rotation = 0f
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("还原", color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
