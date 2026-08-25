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
 * - seek（随机读）：重新打开 SMB 流并跳过 offset 字节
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

        var size = C.LENGTH_UNSET.toLong()
        runCatching { size = client.fileSize(path) }

        // 打开流并跳到指定偏移
        val skipBytes = dataSpec.position
        val s = client.openStream(path)
        if (skipBytes > 0) {
            var toSkip = skipBytes
            val skipBuf = ByteArray(64 * 1024)
            while (toSkip > 0) {
                val n = s.read(skipBuf, 0, minOf(toSkip, skipBuf.size.toLong()).toInt())
                if (n < 0) throw IOException("EOF while seeking to $skipBytes")
                toSkip -= n
            }
        }
        stream = s
        remaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            dataSpec.length
        } else if (size != C.LENGTH_UNSET.toLong()) {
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
