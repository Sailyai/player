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

    /** 当前可见播放列表（受 scope 过滤；增量扫描时实时增长，Compose 可 collectAsState） */
    private val _files = MutableStateFlow<List<NasFile>>(emptyList())
    val files: StateFlow<List<NasFile>> = _files

    /** 全量扫描结果，不受 scope 影响。整个会话只增不减，切目录时从它过滤 */
    private var allFiles: List<NasFile> = emptyList()

    /**
     * 当前播放范围（目录相对路径，空串表示共享根）。
     * 初始等于配置里的 path；用户通过目录面板切换后仅改这里，不写回 NasConfig——
     * 否则 config 变化会让 SmbClientHolder 认为连接配置变了而断开重连。
     */
    private var scope: String = config.path.trimStart('/').trimEnd('/')

    /** 已扫描到的全部目录路径，用于推导目录树（切兄弟目录时无需额外 IO） */
    private val dirLock = Any()
    private val knownDirs = LinkedHashSet<String>().apply {
        // 把配置 path 的整条祖先链路预先登记。
        // 初始扫描是从 config.path 开始的，若不补这一笔，
        // 目录树里就看不到 m1 这一层，共享根下的条目也会缺失。
        val p = config.path.trimStart('/').trimEnd('/')
        if (p.isNotEmpty()) {
            val parts = p.split('/')
            for (i in parts.indices) add(parts.take(i + 1).joinToString("/"))
        }
    }

    /** 已经按需扫描过的目录，避免来回切目录时重复走网络 */
    private val scannedDirs = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    var currentIndex: Int = 0

    val size: Int get() = _files.value.size
    val current: NasFile? get() = _files.value.getOrNull(currentIndex)

    /** 当前播放范围 */
    val currentScope: String get() = scope

    /** 是否处于根范围（未做过滤） */
    private val atRoot: Boolean get() = scope.isEmpty()

    /** 按 path 去重后写入 allFiles，再刷新可见列表 */
    private fun appendDeduped(items: List<NasFile>) {
        if (items.isEmpty()) return
        val seen = HashSet<String>(allFiles.size + items.size)
        allFiles.forEach { seen.add(it.path) }
        val toAdd = items.filter { seen.add(it.path) }
        if (toAdd.isEmpty()) return
        allFiles = allFiles + toAdd
        // 顺带登记目录，供目录树推导（纯内存，无额外 IO）。
        // 加锁：扫描在 IO 线程，目录面板在 UI 线程读取 knownDirs，
        // 不加锁会抛 ConcurrentModificationException 直接崩溃退出应用。
        synchronized(dirLock) {
            for (f in toAdd) {
                var d = f.dir
                while (d.isNotEmpty() && knownDirs.add(d)) {
                    d = d.substringBeforeLast('/', "")
                }
            }
        }
        refreshVisible()
    }

    /**
     * 计算某范围内的可见列表（纯函数，不改任何状态）。
     * 切换目录时用它先算出结果，再一次性提交——避免出现"列表瞬间为空"
     * 的中间状态：播放页 Pager 的 pageCount 读到 0 而 currentPage 还指向旧页号，
     * 会让 Pager 内部索引越界直接崩溃。
     */
    private fun computeVisible(targetScope: String, reshuffle: Boolean): List<NasFile> {
        val base = if (targetScope.isEmpty()) allFiles else allFiles.filter { inScope(it.dir, targetScope) }
        return when {
            !config.randomMode -> base
            reshuffle -> base.shuffled()
            else -> {
                // 保持既有顺序，只把新出现的项追加到末尾（线性复杂度）
                val byPath = base.associateBy { it.path }
                val kept = ArrayList<NasFile>(base.size)
                val placed = HashSet<String>(base.size)
                for (f in _files.value) {
                    val hit = byPath[f.path] ?: continue
                    if (placed.add(hit.path)) kept.add(hit)
                }
                for (f in base) {
                    if (placed.add(f.path)) kept.add(f)
                }
                kept
            }
        }
    }

    /**
     * 由 allFiles + scope 重新计算可见列表（增量扫描的出口）。
     *
     * 随机模式下不能每次都 shuffled：增量扫描会连续触发本方法，
     * 每批都重排会让列表顺序持续突变、当前播放项索引错位。
     */
    private fun refreshVisible() {
        val visible = computeVisible(scope, reshuffle = false)
        // 绝不把已有内容替换成空列表：空列表会让播放页 Pager 崩溃
        if (visible.isEmpty() && _files.value.isNotEmpty()) return
        _files.value = visible
        if (currentIndex >= _files.value.size) currentIndex = 0
    }

    /**
     * 判断某目录是否落在当前播放范围内。
     * 递归开关打开时包含所有子目录，关闭时只匹配同级——必须与扫描时的行为一致，
     * 否则会出现"切到某目录却看不到它子目录里的文件"的错位。
     *
     * 注意 scopeDir 为空（共享根）时必须直接返回 true：根是所有目录的祖先，
     * 若沿用 startsWith("/") 判断，只有直属根的文件才算命中，
     * 根目录里全是子文件夹时就会错误地显示 0 个。
     */
    private fun inScope(fileDir: String, scopeDir: String): Boolean {
        if (scopeDir.isEmpty()) return true
        return if (config.recursive) {
            fileDir == scopeDir || fileDir.startsWith("$scopeDir/")
        } else {
            fileDir == scopeDir
        }
    }

    /**
     * 外部追加文件（去重）：用于 MainActivity 在 tryAutoPlay 之后后台预扫描的结果回传，
     * 首个视频可早于本类自带的扫描到达，避免冷启动等列表完整才出第一帧
     */
    fun addFiles(newFiles: List<NasFile>) {
        appendDeduped(newFiles)
    }

    /**
     * 切换播放范围。
     *
     * 若目标目录的内容尚未被扫描过（allFiles 里没有它的文件），这里会**即时扫描该目录**
     * 并补进 allFiles。这是必需的：初始扫描只覆盖配置里的 path 及其子目录，
     * 用户切到同级的其他目录时，那里根本没有数据，否则会表现为
     * "切过去一个文件都没有"。
     *
     * 全流程"先算后提交"：任何时刻都不会把 _files 置为空列表，
     * 因为播放页 Pager 的 pageCount 是读 playlist.size 的 lambda，
     * 一旦读到 0 而 currentPage 仍是旧页号，Pager 内部会索引越界崩溃。
     *
     * @return true 表示切换成功；false 表示该目录确实没有可播放媒体（状态完全未变）
     */
    suspend fun switchScope(newScope: String, keepPath: String? = null): Boolean {
        val target = newScope.trimStart('/').trimEnd('/')

        // 1) 先按目标范围算一次（此时尚未改动任何状态）
        var visible = computeVisible(target, reshuffle = true)

        // 2) 为空说明可能只是没扫过，按需扫描后再算（仍不改状态）
        if (visible.isEmpty() && target !in scannedDirs) {
            val scanned = runCatching { scanInto(target) }.getOrDefault(false)
            if (scanned) visible = computeVisible(target, reshuffle = true)
        }

        // 3) 依然为空：该目录确实没有媒体。什么都不改，直接返回失败
        if (visible.isEmpty()) return false

        // 4) 提交：scope 与可见列表同时生效
        scope = target
        _files.value = visible

        currentIndex = if (keepPath != null) {
            visible.indexOfFirst { it.path == keepPath }.takeIf { it >= 0 } ?: 0
        } else 0
        return true
    }

    /**
     * 仅从已缓存数据切换范围，不触网、不扫描。
     *
     * 用于单元测试验证"切到空目录不能让列表变空"这一不变量
     * （真实场景走 [switchScope]，它会按需扫描后再决定）。
     * 生产代码不应直接调用。
     */
    internal fun switchScopeFromCacheForTest(newScope: String): Boolean {
        val target = newScope.trimStart('/').trimEnd('/')
        val visible = computeVisible(target, reshuffle = false)
        if (visible.isEmpty()) return false
        scope = target
        _files.value = visible
        currentIndex = 0
        return true
    }

    /**
     * 按需扫描单个目录（递归与否取决于配置），结果并入 allFiles。
     * 与全量扫描共用 appendDeduped，因此不会产生重复项。
     *
     * 已扫过的目录会记入 scannedDirs，避免用户来回切换时反复走一趟网络。
     */
    private suspend fun scanInto(dir: String): Boolean {
        if (dir in scannedDirs) return allFiles.any { inScope(it.dir, dir) }
        scannedDirs.add(dir)

        val batch = ArrayList<NasFile>()
        if (isLocal) {
            val ctx = context ?: return false
            val uri = Uri.parse(config.localTreeUri)
            val root = DocumentFile.fromTreeUri(ctx, uri) ?: return false
            // 逐级下钻到目标目录（SAF 无法用路径直接定位）
            var cur = root
            for (segment in dir.split('/').filter { it.isNotEmpty() }) {
                cur = cur.findFile(segment) ?: return false
                if (!cur.isDirectory) return false
            }
            collectLocalFiles(cur, dir, batch) { }
        } else {
            val client = client ?: return false
            val all = client.listMediaFiles(
                includeImages = config.showImages,
                recursive = config.recursive,
                includeVideos = config.showVideos,
                rootPath = dir
            )
            batch.addAll(all)
        }
        appendDeduped(batch)
        return batch.isNotEmpty()
    }

    // ===== 目录树查询（供目录面板使用） =====

    /** 指定目录的直接子目录名（已排序）。加锁读取，避免与扫描线程并发修改冲突 */
    fun childDirsOf(dir: String): List<String> {
        val prefix = if (dir.isEmpty()) "" else "$dir/"
        val snapshot = synchronized(dirLock) { knownDirs.toList() }
        return snapshot
            .asSequence()
            .filter { it.startsWith(prefix) && it != dir }
            .map { it.removePrefix(prefix).substringBefore('/') }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedBy { it.lowercase() }
            .toList()
    }

    /** 指定目录范围内（含子目录，取决于递归开关）的媒体数量 */
    fun countInScope(dir: String): Int =
        allFiles.count { inScope(it.dir, dir) }

    /** 指定目录直接包含的媒体数量（不含子目录） */
    fun countDirect(dir: String): Int =
        allFiles.count { it.dir == dir }

    /** 指定目录直接包含的媒体文件（不含子目录），按名称排序，供面板列出文件 */
    fun filesInDir(dir: String): List<NasFile> =
        allFiles.filter { it.dir == dir }.sortedBy { it.name.lowercase() }

    /** 从共享根到指定目录的完整链路，如 ["2024", "夏天"]（不含根） */
    fun pathChainOf(dir: String): List<String> {
        if (dir.isEmpty()) return emptyList()
        val parts = dir.split('/')
        return parts.indices.map { parts.take(it + 1).joinToString("/") }
    }

    /** 目录树是否已有可用数据（扫描尚未出结果时不展示兄弟目录，避免结构残缺） */
    fun hasDirTree(): Boolean = synchronized(dirLock) { knownDirs.isNotEmpty() }

    /**
     * 增量加载：边扫边把每个目录的文件追加到 files（每批按名称排序），
     * 首个目录的文件一出现 UI 即可开播，无需等全量扫描完成（视频很多时首视频快速开播）。
     */
    suspend fun loadIncremental(): Result<Unit> = runCatching {
        // 初始扫描覆盖配置目录，标记它已扫过，避免切回时重复走网络
        scannedDirs.add(scope)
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
            collectLocalFiles(root, "", chunk, ::flush)
        } else {
            client!!.listMediaFilesIncremental(
                config.showImages, config.showVideos, config.recursive
            ) { batch ->
                chunk.addAll(batch)
                flush()
            }
        }
        flush()
        if (allFiles.isEmpty()) throw RuntimeException("文件夹里没有可播放的媒体文件")
        currentIndex = 0
    }

    /**
     * 递归收集本地目录下的媒体文件（每目录扫完 flush 一次，实现增量）。
     * dirPath 是相对于所选根目录的逻辑路径（用 / 分隔），用于目录面板展示——
     * 注意不能拿 NasFile.path 推导，因为本地模式下 path 存的是 content:// URI。
     */
    private fun collectLocalFiles(
        dir: DocumentFile,
        dirPath: String,
        chunk: MutableList<NasFile>,
        flush: () -> Unit
    ) {
        for (f in dir.listFiles()) {
            if (f.isDirectory) {
                if (config.recursive) {
                    val childName = f.name ?: continue
                    val childPath = if (dirPath.isEmpty()) childName else "$dirPath/$childName"
                    collectLocalFiles(f, childPath, chunk, flush)
                }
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
                        isImage = SmbClient.isImageFile(name),
                        dir = dirPath
                    )
                )
            }
        }
        if (chunk.isNotEmpty()) flush()
    }

    /** 切换随机/顺序模式（基于当前 scope 重新洗牌，保持正在播放的文件位置） */
    fun setRandomMode(random: Boolean) {
        val cur = current
        val base = if (scope.isEmpty()) allFiles else allFiles.filter { inScope(it.dir, scope) }
        if (base.isEmpty()) return  // 兜底：绝不让列表变空
        _files.value = if (random) base.shuffled() else base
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
