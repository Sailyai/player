package com.zy.nasshortvideo.player

import android.content.Context
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.zy.nasshortvideo.NasConfig
import com.zy.nasshortvideo.smb.NasFile
import com.zy.nasshortvideo.smb.SmbClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Collections

/**
 * 播放列表管理 + 随机/顺序模式
 */
class PlaylistManager(private val config: NasConfig) {

    val client: SmbClient = SmbClient(config)

    private var originalList: List<NasFile> = emptyList()
    private var playList: List<NasFile> = emptyList()
    var currentIndex: Int = 0

    val size: Int get() = playList.size
    val current: NasFile? get() = playList.getOrNull(currentIndex)

    suspend fun load(): Result<Int> = runCatching {
        val files = client.listVideoFiles()
        if (files.isEmpty()) throw RuntimeException("目录里没有视频文件")
        originalList = files
        playList = if (config.randomMode) files.shuffled() else files
        currentIndex = 0
        playList.size
    }

    /** 切换随机/顺序模式（重新洗牌） */
    fun setRandomMode(random: Boolean) {
        playList = if (random) originalList.shuffled() else originalList
        // 保持当前播放的文件在列表中的位置
        val cur = current
        if (cur != null) {
            val idx = playList.indexOfFirst { it.path == cur.path }
            if (idx >= 0) currentIndex = idx
        }
        if (currentIndex >= playList.size) currentIndex = 0
    }

    fun next(): NasFile? {
        if (playList.isEmpty()) return null
        currentIndex = (currentIndex + 1) % playList.size
        return playList[currentIndex]
    }

    fun prev(): NasFile? {
        if (playList.isEmpty()) return null
        currentIndex = (currentIndex - 1 + playList.size) % playList.size
        return playList[currentIndex]
    }

    fun get(index: Int): NasFile? = playList.getOrNull(index)

    /** Pager 用：确保列表足够长（循环填充） */
    fun getForPage(page: Int): NasFile? {
        if (playList.isEmpty()) return null
        return playList[page % playList.size]
    }

    fun close() = client.close()
}
