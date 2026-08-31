package com.zy.nasshortvideo.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.zy.nasshortvideo.smb.SmbClient
import java.io.IOException
import java.io.InputStream

/**
 * SMB DataSource：让 ExoPlayer 直接流式播放 NAS 上的视频
 *
 * URI 格式: nassmb://share/<相对共享根的文件路径>
 *
 * 支持:
 * - 顺序读取（流式播放）
 * - seek（随机读）：SMB 本身支持按偏移读，直接从 offset 打开，零开销
 */
class SmbDataSource(
    private val clientProvider: () -> SmbClient
) : DataSource {

    private var dataSpec: DataSpec? = null
    private var stream: InputStream? = null
    private var remaining = C.LENGTH_UNSET.toLong()

    override fun addTransferListener(transferListener: TransferListener) {
        // 不做传输统计
    }

    override fun open(dataSpec: DataSpec): Long {
        closeQuietly()
        this.dataSpec = dataSpec
        val path = extractPath(dataSpec.uri)
        val client = clientProvider()

        // SMB 支持按偏移随机读，seek 时直接从 dataSpec.position 打开（单次打开同时取大小）
        val skipBytes = dataSpec.position
        val (stream, size) = try {
            client.openStreamWithSize(path, skipBytes)
        } catch (e: Exception) {
            // 传输异常（如 Broken pipe / 连接被服务端关闭）：
            // 清理失效连接缓存，让 ExoPlayer 重试时重新握手连接
            client.invalidateConnection()
            throw e
        }
        this.stream = stream
        remaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            dataSpec.length
        } else if (size > 0) {
            size - skipBytes
        } else {
            C.LENGTH_UNSET.toLong()
        }
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, readLength: Int): Int {
        if (readLength == 0) return 0
        val s = stream ?: throw IOException("Stream not open")
        val read = s.read(buffer, offset, readLength)
        if (read == -1) {
            if (remaining != C.LENGTH_UNSET.toLong() && remaining > 0) {
                throw IOException("Unexpected EOF, remaining=$remaining")
            }
            return C.RESULT_END_OF_INPUT
        }
        if (remaining != C.LENGTH_UNSET.toLong()) {
            remaining -= read
        }
        return read
    }

    override fun getUri(): Uri? = dataSpec?.uri

    override fun close() {
        closeQuietly()
    }

    private fun closeQuietly() {
        val s = stream
        stream = null
        dataSpec = null
        if (s != null) {
            runCatching { s.close() }
        }
    }

    private fun extractPath(uri: Uri): String {
        val p = uri.path ?: throw IOException("Invalid URI: $uri")
        return p.trimStart('/')
    }

    class Factory(private val clientProvider: () -> SmbClient) : DataSource.Factory {
        override fun createDataSource(): SmbDataSource = SmbDataSource(clientProvider)
    }
}
