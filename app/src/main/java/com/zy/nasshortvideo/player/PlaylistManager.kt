package com.zy.nasshortvideo.player

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.zy.nasshortvideo.NasConfig
import com.zy.nasshortvideo.smb.NasFile
import com.zy.nasshortvideo.smb.SmbClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 播放列表管理 + 随机/顺序模式
 * - SMB 远程：扫描 NAS 共享目录（增量扫描，边扫边出）
 * - 本机文件夹：扫描手机本地所选目录（SAF，增量扫描）
 */
class PlaylistManager(
    private val config: NasConfig,
    private val context: Context? = null,
    /** 注入的 SMB 客户端（由 MainActivity.tryAutoPlay 预热后传入，复用同一连接避免重复握手）；null 时按需自建 */
    smbClient: SmbClient? = null
) {
    private val isLocal = config.sourceType == "local"
    // 记录 client 是不是本类自建的——自建的才在 close() 时关，注入的由外部管理生命周期
    private val ownsClient: Boolean = smbClient == null && !isLocal

    /** SMB 模式才创建/持有客户端，本地模式为 null */
    val client: SmbClient? = when {
        isLocal -> null
        smbClient != null -> smbClient
        else -> SmbClient(config)
    }

    /** 当前播放列表（增量扫描时实时增长，Compose 可 collectAsState） */
    private val _files = MutableStateFlow<List<NasFile>>(emptyList())
    val files: StateFlow<List<NasFile>> = _files

    var currentIndex: Int = 0

    val size: Int get() = _files.value.size
    val current: NasFile? get() = _files.value.getOrNull(currentIndex)

    /**
     * 外部追加文件（去重）：用于 MainActivity 在 tryAutoPlay 之后后台预扫描的结果回传，
     * 首个视频可早于本类自带的扫描到达，避免冷启动等列表完整才出第一帧
     */
    fun addFiles(newFiles: List<NasFile>) {
        if (newFiles.isEmpty()) return
        val existing = _files.value
        val existingPaths = HashSet<String>(existing.size)
        existing.forEach { existingPaths.add(it.path) }
        val toAdd = ArrayList<NasFile>(newFiles.size)
        for (f in newFiles) {
            if (f.path !in existingPaths) {
                existingPaths.add(f.path)
                toAdd.add(f)
            }
        }
        if (toAdd.isNotEmpty()) {
            _files.value = existing + toAdd
        }
    }

    /**
     * 增量追加去重：按 path 过滤掉列表里已有的条目。
     *
     * 必需——同一批文件可能来自两条并行路径（MainActivity 的后台预扫描 +
     * 本类自身的扫描），两者都会把同一路径推过来。若这里不按 path 去重，
     * 每次启动会把列表翻倍（10 个文件变成 20 个）。
     */
    private fun appendDeduped(items: List<NasFile>) {
        if (items.isEmpty()) return
        val existing = _files.value
        val seen = HashSet<String>(existing.size + items.size)
        existing.forEach { seen.add(it.path) }
        val toAdd = items.filter { seen.add(it.path) }
        if (toAdd.isNotEmpty()) {
            _files.value = existing + toAdd
        }
    }

    /**
     * 增量加载：边扫边把每个目录的文件追加到 files（每批按名称排序），
     * 首个目录的文件一出现 UI 即可开播，无需等全量扫描完成（视频很多时首视频快速开播）。
     */
    suspend fun loadIncremental(): Result<Unit> = runCatching {
        val chunk = ArrayList<NasFile>()
        fun flush() {
            if (chunk.isEmpty()) return
            chunk.sortBy { it.name.lowercase() }
            appendDeduped(chunk)
            chunk.clear()
        }
        if (isLocal) {
            val ctx = context ?: throw RuntimeException("本地模式缺少上下文")
            val uri = Uri.parse(config.localTreeUri)
            val root = DocumentFile.fromTreeUri(ctx, uri)
                ?: throw RuntimeException("无法访问所选文件夹，请返回设置重新选择")
            collectLocalFiles(root, chunk, ::flush)
        } else {
            client!!.listMediaFilesIncremental(
                config.showImages, config.showVideos, config.recursive
            ) { batch ->
                chunk.addAll(batch)
                flush()
            }
        }
        flush()
        if (_files.value.isEmpty()) throw RuntimeException("文件夹里没有可播放的媒体文件")
        if (config.randomMode) _files.value = _files.value.shuffled()
        currentIndex = 0
    }

    /** 递归收集本地目录下的媒体文件（每目录扫完 flush 一次，实现增量） */
    private fun collectLocalFiles(
        dir: DocumentFile,
        chunk: MutableList<NasFile>,
        flush: () -> Unit
    ) {
        for (f in dir.listFiles()) {
            if (f.isDirectory) {
                if (config.recursive) collectLocalFiles(f, chunk, flush)
                continue
            }
            val name = f.name ?: "未命名"
            if ((config.showVideos && SmbClient.isVideoFile(name)) ||
                (config.showImages && SmbClient.isImageFile(name))) {
                chunk.add(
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
        if (chunk.isNotEmpty()) flush()
    }

    /** 切换随机/顺序模式（重新洗牌） */
    fun setRandomMode(random: Boolean) {
        val cur = current
        _files.value = if (random) _files.value.shuffled() else _files.value
        // 保持当前播放的文件在列表中的位置
        if (cur != null) {
            val idx = _files.value.indexOfFirst { it.path == cur.path }
            if (idx >= 0) currentIndex = idx
        }
        if (currentIndex >= _files.value.size) currentIndex = 0
    }

    fun next(): NasFile? {
        val list = _files.value
        if (list.isEmpty()) return null
        currentIndex = (currentIndex + 1) % list.size
        return list[currentIndex]
    }

    fun prev(): NasFile? {
        val list = _files.value
        if (list.isEmpty()) return null
        currentIndex = (currentIndex - 1 + list.size) % list.size
        return list[currentIndex]
    }

    fun get(index: Int): NasFile? = _files.value.getOrNull(index)

    /** Pager 用：确保列表足够长（循环填充） */
    fun getForPage(page: Int): NasFile? {
        val list = _files.value
        if (list.isEmpty()) return null
        return list[page % list.size]
    }

    fun close() {
        // 只关自建的 client；注入的 client 由 MainActivity/SmbClientHolder 管理生命周期
        if (ownsClient) client?.close()
    }
}
