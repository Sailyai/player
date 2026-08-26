package com.zy.nasshortvideo.player

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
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
 * - SMB 远程：扫描 NAS 共享目录
 * - 本机文件夹：扫描手机本地所选目录（SAF）
 */
class PlaylistManager(
    private val config: NasConfig,
    private val context: Context? = null
) {
    private val isLocal = config.sourceType == "local"

    /** SMB 模式才创建客户端，本地模式为 null */
    val client: SmbClient? = if (isLocal) null else SmbClient(config)

    private var originalList: List<NasFile> = emptyList()
    private var playList: List<NasFile> = emptyList()
    var currentIndex: Int = 0

    val size: Int get() = playList.size
    val current: NasFile? get() = playList.getOrNull(currentIndex)

    suspend fun load(): Result<Int> = runCatching {
        val files = if (isLocal) loadLocalFiles()
                   else client!!.listMediaFiles(config.showImages, config.recursive)
        if (files.isEmpty()) throw RuntimeException("文件夹里没有可播放的媒体文件")
        originalList = files
        playList = if (config.randomMode) files.shuffled() else files
        currentIndex = 0
        playList.size
    }

    /** 本机文件夹：遍历所选目录（可递归子目录）下的视频/图片文件 */
    private fun loadLocalFiles(): List<NasFile> {
        val ctx = context ?: throw RuntimeException("本地模式缺少上下文")
        val uri = Uri.parse(config.localTreeUri)
        val root = DocumentFile.fromTreeUri(ctx, uri)
            ?: throw RuntimeException("无法访问所选文件夹，请返回设置重新选择")
        val result = ArrayList<NasFile>()
        collectLocalFiles(root, result)
        return result.sortedBy { it.name.lowercase() }
    }

    /** 递归收集本地目录下的媒体文件 */
    private fun collectLocalFiles(dir: DocumentFile, out: MutableList<NasFile>) {
        for (f in dir.listFiles()) {
            if (f.isDirectory) {
                if (config.recursive) collectLocalFiles(f, out)
                continue
            }
            val name = f.name ?: "未命名"
            if (SmbClient.isVideoFile(name) ||
                (config.showImages && SmbClient.isImageFile(name))) {
                out.add(
                    NasFile(
                        name = name,
                        path = f.uri.toString(),
                        // 不逐文件查询大小（界面未用到），避免本地大目录逐个 SAF query 卡顿
                        size = 0L,
                        isImage = SmbClient.isImageFile(name)
                    )
                )
            }
        }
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

    fun close() {
        client?.close()
    }
}
