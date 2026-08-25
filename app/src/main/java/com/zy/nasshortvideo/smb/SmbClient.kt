package com.zy.nasshortvideo.smb

import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File
import com.zy.nasshortvideo.NasConfig
import java.io.InputStream

/**
 * SMB 连接封装（smbj）
 * - 连接绿联 NAS（支持 SMB2/3）
 * - 列目录视频文件
 * - 打开随机读流（供播放器 seek 用）
 */
class SmbClient(private val config: NasConfig) {

    private val client: SMBClient = SMBClient()

    private var share: DiskShare? = null

    @Synchronized
    private fun connect(): DiskShare {
        share?.let { return it }
        val conn = client.connect(config.host, config.port)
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

    /** 列出指定目录下的视频文件（只列当前目录，不递归） */
    fun listVideoFiles(): List<NasFile> = try {
        val s = connect()
        val dir = config.path.trimStart('/').replace('\\', '/')
        val list = s.list(dir).filter { info ->
            !info.fileName.startsWith(".") &&
                    (info.fileAttributes and FILE_ATTR_DIRECTORY) == 0L &&
                    isVideoFile(info.fileName)
        }.map { info ->
            NasFile(
                name = info.fileName,
                path = if (dir.isBlank()) info.fileName else "$dir/${info.fileName}",
                size = info.endOfFile
            )
        }
        list.sortedBy { it.name.lowercase() }
    } catch (e: SMBApiException) {
        throw RuntimeException("SMB 错误 ${e.statusCode}: ${e.message}", e)
    }

    /** 获取文件大小 */
    fun fileSize(path: String): Long {
        val s = connect()
        val f = s.openFile(normalize(path), java.util.EnumSet.of(
            com.hierynomus.msdtyp.AccessMask.FILE_READ_DATA
        ), null, null, null, null) as File
        try {
            return f.fileInformation.standardInformation.endOfFile
        } finally {
            f.close()
        }
    }

    /**
     * 打开 SMB 输入流（支持从 offset 开始读，供 ExoPlayer seek）
     * 注意：返回的流是顺序流，seek 时会重新打开连接
     */
    fun openStream(path: String): InputStream {
        val s = connect()
        val f = s.openFile(normalize(path), java.util.EnumSet.of(
            com.hierynomus.msdtyp.AccessMask.FILE_READ_DATA
        ), null, null, null, null) as File
        return SmbInputStream(f)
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

        private val VIDEO_EXT = setOf(
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm",
            "m4v", "3gp", "ts", "mpg", "mpeg", "rmvb", "rm"
        )

        fun isVideoFile(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in VIDEO_EXT
        }
    }
}

/** SMB 文件信息 */
data class NasFile(
    val name: String,
    val path: String,   // 相对共享根的路径，用 / 分隔
    val size: Long
)

/**
 * SMB 文件输入流：顺序读取
 * smbj 的 read 需要 fileOffset，这里自行维护文件偏移
 */
class SmbInputStream(private val file: File) : InputStream() {
    private var closed = false
    private var filePos = 0L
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
