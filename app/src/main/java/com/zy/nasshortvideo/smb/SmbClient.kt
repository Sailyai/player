package com.zy.nasshortvideo.smb

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.msfscc.fileinformation.FileIdBothDirectoryInformation
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File
import com.zy.nasshortvideo.NasConfig
import java.io.BufferedInputStream
import java.io.InputStream
import java.util.EnumSet
import java.util.concurrent.TimeUnit

/**
 * SMB 连接封装（smbj）
 * - 连接绿联 NAS（支持 SMB2/3）
 * - 列目录视频文件 / 子目录
 * - 打开随机读流（供播放器 seek 用）
 */
class SmbClient(private val config: NasConfig) {

    private val client: SMBClient = SMBClient(
        SmbConfig.builder()
            .withSoTimeout(180, TimeUnit.SECONDS)
            .withReadTimeout(300, TimeUnit.SECONDS)
            .withWriteTimeout(300, TimeUnit.SECONDS)
            .build()
    )

    private var share: DiskShare? = null
    private var connection: Connection? = null

    @Synchronized
    private fun connect(): DiskShare {
        share?.let { existing ->
            if (isConnectionAlive()) return existing
            // 连接已断开（如切后台/空闲被服务端关闭），清理后重新建立连接
            runCatching { existing.close() }
            share = null
        }
        val conn = client.connect(config.host, config.port)
        connection = conn
        val auth = if (config.username.isBlank() || config.username == "guest") {
            AuthenticationContext.guest()
        } else {
            AuthenticationContext(
                config.username,
                config.password.toCharArray(),
                config.domain.ifBlank { "" }
            )
        }
        val session = conn.authenticate(auth)
        val diskShare = session.connectShare(config.share) as DiskShare
        share = diskShare
        return diskShare
    }

    /** 底层 SMB 连接是否仍然有效（断开会自动重连） */
    private fun isConnectionAlive(): Boolean = try {
        connection?.isConnected() == true
    } catch (e: Exception) {
        false
    }

    /** 打开共享内的文件（正确的 smbj 参数顺序） */
    private fun open(path: String): File {
        val s = connect()
        return try {
            s.openFile(
                normalize(path),
                EnumSet.of(AccessMask.GENERIC_READ),
                EnumSet.of(FileAttributes.FILE_ATTRIBUTE_NORMAL),
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OPEN,
                null
            )
        } catch (e: Exception) {
            // 连接可能已失效，清理缓存以便下次重试时重新连接
            resetConnection()
            throw e
        }
    }

    /** 清理失效连接缓存（下次操作会自动重连） */
    @Synchronized
    private fun resetConnection() {
        runCatching { share?.close() }
        share = null
        connection = null
    }

    /** 对外公开：让外部（播放器重试前）主动清理失效连接，下次 open 会自动重连 */
    @Synchronized
    fun invalidateConnection() {
        resetConnection()
    }

    /**
     * 列出媒体文件（视频 + 可选图片）。
     * includeVideos=false 且 includeImages=true 时只列图片。
     * recursive=true 时递归包含所有子目录中的文件
     *
     * @param rootPath 指定从哪个目录开始扫（相对共享根）；null 表示用配置里的 path。
     *        切换播放范围到未扫描过的目录时用它按需补扫。
     */
    fun listMediaFiles(
        includeImages: Boolean,
        recursive: Boolean = false,
        includeVideos: Boolean = true,
        rootPath: String? = null
    ): List<NasFile> = try {
        val s = connect()
        val dir = (rootPath ?: config.path).trimStart('/').replace('\\', '/')
        val result = ArrayList<NasFile>()
        collectMediaFiles(s, dir, includeImages, includeVideos, recursive, result)
        result.sortedBy { it.name.lowercase() }
    } catch (e: SMBApiException) {
        resetConnection()
        throw RuntimeException("SMB 错误 ${e.statusCode}: ${e.message}", e)
    }

    /**
     * 增量列出媒体文件：用 Directory 惰性迭代器逐页拉取目录，每凑够一批立即回调（onChunk），
     * 上层可边扫边播，无需等全量扫描完成（视频很多时首视频快速开播）
     */
    fun listMediaFilesIncremental(
        includeImages: Boolean,
        includeVideos: Boolean,
        recursive: Boolean,
        onChunk: (List<NasFile>) -> Unit
    ) {
        val s = connect()
        val dir = config.path.trimStart('/').replace('\\', '/')
        val chunk = ArrayList<NasFile>()
        try {
            collectMediaFilesIncremental(s, dir, includeImages, includeVideos, recursive, chunk, onChunk)
            if (chunk.isNotEmpty()) onChunk(chunk.toList())
        } catch (e: SMBApiException) {
            resetConnection()
            throw RuntimeException("SMB 错误 ${e.statusCode}: ${e.message}", e)
        }
    }

    /** 递归收集目录下的媒体文件 */
    private fun collectMediaFiles(
        s: DiskShare,
        dir: String,
        includeImages: Boolean,
        includeVideos: Boolean,
        recursive: Boolean,
        out: MutableList<NasFile>
    ) {
        val list = s.list(normalize(dir))
        for (info in list) {
            if (info.fileName.startsWith(".")) continue
            val isDir = (info.fileAttributes and FILE_ATTR_DIRECTORY) != 0L
            val path = if (dir.isBlank()) info.fileName else "$dir/${info.fileName}"
            if (isDir) {
                if (recursive) collectMediaFiles(s, path, includeImages, includeVideos, recursive, out)
            } else if ((includeVideos && isVideoFile(info.fileName)) ||
                       (includeImages && isImageFile(info.fileName))) {
                out.add(
                    NasFile(
                        name = info.fileName,
                        path = path,
                        size = info.endOfFile,
                        isImage = isImageFile(info.fileName),
                        dir = dir
                    )
                )
            }
        }
    }

    /**
     * 增量递归收集：用 Directory 惰性迭代器逐页拉取（每页约一次 SMB 往返），
     * 每凑够一批立即回调并清空缓冲——首个目录第一页一到即可开播，无需等全量扫描完成。
     */
    private fun collectMediaFilesIncremental(
        s: DiskShare,
        dir: String,
        includeImages: Boolean,
        includeVideos: Boolean,
        recursive: Boolean,
        chunk: MutableList<NasFile>,
        onChunk: (List<NasFile>) -> Unit
    ) {
        val directory = s.openDirectory(
            normalize(dir),
            EnumSet.of(AccessMask.GENERIC_READ),
            EnumSet.of(FileAttributes.FILE_ATTRIBUTE_DIRECTORY),
            SMB2ShareAccess.ALL,
            SMB2CreateDisposition.FILE_OPEN,
            null
        )
        try {
            for (info in directory.iterator(FileIdBothDirectoryInformation::class.java)) {
                if (info.fileName.startsWith(".")) continue
                val isDir = (info.fileAttributes and FILE_ATTR_DIRECTORY) != 0L
                val path = if (dir.isBlank()) info.fileName else "$dir/${info.fileName}"
                if (isDir) {
                    if (recursive) {
                        collectMediaFilesIncremental(s, path, includeImages, includeVideos, recursive, chunk, onChunk)
                    }
                } else if ((includeVideos && isVideoFile(info.fileName)) ||
                           (includeImages && isImageFile(info.fileName))) {
                    chunk.add(
                        NasFile(
                            name = info.fileName,
                            path = path,
                            size = info.endOfFile,
                            isImage = isImageFile(info.fileName),
                            dir = dir
                        )
                    )
                    // 攒够一批立即回调，UI 边扫边出，不必等整个目录扫完
                    if (chunk.size >= FLUSH_BATCH) {
                        onChunk(chunk.toList())
                        chunk.clear()
                    }
                }
            }
        } finally {
            runCatching { directory.close() }
        }
    }

    /** 只列视频（兼容旧调用） */
    fun listVideoFiles(): List<NasFile> = listMediaFiles(false)

    /** 列出指定目录下的子目录（供目录浏览） */
    fun listDirs(path: String): List<String> = try {
        val s = connect()
        val dir = normalize(path)
        s.list(dir).filter { info ->
            !info.fileName.startsWith(".") &&
                    (info.fileAttributes and FILE_ATTR_DIRECTORY) != 0L
        }.map { it.fileName }
            .sortedBy { it.lowercase() }
    } catch (e: SMBApiException) {
        resetConnection()
        throw RuntimeException("SMB 错误 ${e.statusCode}: ${e.message}", e)
    }

    /**
     * 打开 SMB 输入流，从 offset 处开始读（供 ExoPlayer seek，零开销定位）
     * 内置大缓冲，减少底层 SMB 小读请求
     */
    fun openStream(path: String, offset: Long = 0L): InputStream {
        val f = open(path)
        return BufferedInputStream(SmbInputStream(f, offset), 256 * 1024)
    }

    /**
     * 打开流并一次返回文件大小（单次 SMB 打开，避免 fileSize + openStream 两次握手，
     * 显著降低播放起播 / seek 延迟）
     */
    fun openStreamWithSize(path: String, offset: Long = 0L): Pair<InputStream, Long> {
        val f = open(path)
        val size = runCatching { f.fileInformation.standardInformation.endOfFile }.getOrDefault(-1L)
        return BufferedInputStream(SmbInputStream(f, offset), 256 * 1024) to size
    }

    fun testConnection(): String {
        val s = connect()
        val dir = config.path.trimStart('/').replace('\\', '/')
        s.list(dir)
        return "OK"
    }

    private fun normalize(p: String) = p.trimStart('/').replace('\\', '/')

    @Synchronized
    fun close() {
        try {
            share?.let { runCatching { it.close() } }
        } finally {
            share = null
            runCatching { client.close() }
        }
    }

    companion object {
        private const val FILE_ATTR_DIRECTORY = 0x10L

        /** 增量扫描：每攒够多少条媒体文件回调一次（控制 UI 刷新频率） */
        private const val FLUSH_BATCH = 50

        private val VIDEO_EXT = setOf(
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm",
            "m4v", "3gp", "ts", "mpg", "mpeg", "rmvb", "rm"
        )

        private val IMAGE_EXT = setOf(
            "jpg", "jpeg", "png", "gif", "bmp", "webp"
        )

        fun isVideoFile(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in VIDEO_EXT
        }

        fun isImageFile(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in IMAGE_EXT
        }
    }
}

/** SMB 文件信息 */
data class NasFile(
    val name: String,
    val path: String,   // 相对共享根的路径，用 / 分隔
    val size: Long,
    val isImage: Boolean = false,
    /** 父目录相对路径（不含文件名），空串表示共享根。本地模式存 SAF 相对路径 */
    val dir: String = ""
)

/**
 * SMB 文件输入流：从 offset 处开始顺序读取
 * smbj 的 read 需要 fileOffset，这里自行维护文件偏移
 */
class SmbInputStream(private val file: File, startOffset: Long = 0L) : InputStream() {
    private var closed = false
    private var filePos = startOffset
    private val oneByte = ByteArray(1)

    override fun read(): Int {
        if (closed) return -1
        val n = file.read(oneByte, filePos, 0, 1)
        if (n <= 0) return -1
        filePos += n
        return oneByte[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (closed || len == 0) return if (closed) -1 else 0
        val n = file.read(b, filePos, off, len)
        if (n <= 0) return -1
        filePos += n
        return n
    }

    override fun close() {
        if (!closed) {
            closed = true
            runCatching { file.close() }
        }
    }
}
