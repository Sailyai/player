package com.zy.nasshortvideo.ui

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
import java.util.concurrent.atomic.AtomicInteger

/**
 * 短视频式播放页：
 * - VerticalPager 上下滑切换（上滑下一个，下滑上一个）
 * - 当前页播放，翻页时自动切流
 * - 自动连播（播完自动下一个）
 * - 随机/顺序切换按钮
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerScreen(
    activity: ComponentActivity,
    config: NasConfig,
    onOpenConfig: () -> Unit
) {
    val context = LocalContext.current

    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var randomMode by remember { mutableStateOf(config.randomMode) }
    val playlist = remember { PlaylistManager(config) }

    // 初始加载
    LaunchedEffect(Unit) {
        loading = true
        loadError = null
        val result = playlist.load()
        result.fold(
            onSuccess = { loading = false },
            onFailure = { e ->
                loadError = e.message ?: "加载失败"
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
            loading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White
            )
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
                Button(onClick = onOpenConfig) { Text("返回设置") }
            }
            playlist.size > 0 -> {
                val pagerState = rememberPagerState(
                    initialPage = 0,
                    initialPageOffsetFraction = 0f
                ) { playlist.size }

                // 单播放器实例：翻页换 MediaItem
                val player = remember {
                    ExoPlayer.Builder(context)
                        .setMediaSourceFactory(
                            androidx.media3.exoplayer.source.DefaultMediaSourceFactory(
                                SmbDataSource.Factory { playlist.client }
                            )
                        )
                        .build()
                        .apply {
                            repeatMode = Player.REPEAT_MODE_OFF
                            playWhenReady = true
                        }
                }

                DisposableEffect(Unit) {
                    onDispose { player.release() }
                }

                // 翻页监听：换源播放
                LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) {
                    snapshotFlow { pagerState.currentPage }
                        .collect { page ->
                            val f = playlist.getForPage(page) ?: return@collect
                            val uri = android.net.Uri.parse("nassmb://share/${f.path}")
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

                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val file = playlist.getForPage(page)
                    VideoPage(
                        player = player,
                        isActive = pagerState.currentPage == page,
                        fileName = file?.name ?: ""
                    )
                }

                // 顶部信息条
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "已加载 ${playlist.size} 个视频",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = onOpenConfig) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = "设置",
                                tint = Color.White
                            )
                        }
                    }
                }

                // 底部：当前文件名 + 序号 + 随机/顺序切换
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp, 16.dp, 16.dp, 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val cur = playlist.getForPage(pagerState.currentPage)
                    Text(
                        cur?.name ?: "",
                        color = Color.White,
                        fontSize = 13.sp,
                        maxLines = 2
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
                                selectedContainerColor = Color(0x806C5CE7),
                                labelColor = Color.White,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
            else -> Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("目录里没有视频文件", color = Color.White)
                Button(onClick = onOpenConfig) { Text("返回设置") }
            }
        }
    }
}

/**
 * 单页视频渲染：AndroidView 复用同一个 ExoPlayer
 * 非当前页不渲染视频画面（避免闪烁）
 */
@Composable
fun VideoPage(
    player: ExoPlayer,
    isActive: Boolean,
    fileName: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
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
