package com.boai.baktv.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import com.boai.baktv.data.nas.NasRepository
import com.boai.baktv.data.nas.SftpNasClient
import java.io.IOException

/** Media3 数据源：从局域网 NAS 的 SFTP 流按偏移读取，支持拖动进度/Range。 */
class SftpDataSource(
    private val nas: NasRepository,
    private val sftp: SftpNasClient,
) : BaseDataSource(/* supportsBytesTransferred = */ true) {

    private var stream: SftpNasClient.RangeStream? = null
    private var uri: Uri? = null
    private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()

    override fun open(dataSpec: DataSpec): Long {
        val targetUri = dataSpec.uri
        val url = targetUri.toString()
        val config = nas.sftpPlaybackConfig(url)
            ?: throw IOException("NAS 未配置或地址不匹配：$url")
        transferInitializing(dataSpec)
        val opened = sftp.openRange(config, url, dataSpec.position.coerceAtLeast(0L))
        stream = opened
        uri = targetUri
        bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else C.LENGTH_UNSET.toLong()
        transferStarted(dataSpec)
        return dataSpec.length
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val toRead = if (bytesRemaining == C.LENGTH_UNSET.toLong()) {
            length
        } else {
            minOf(length.toLong(), bytesRemaining).toInt()
        }
        val current = stream ?: return C.RESULT_END_OF_INPUT
        val read = current.input.read(buffer, offset, toRead)
        if (read == C.RESULT_END_OF_INPUT) return C.RESULT_END_OF_INPUT
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) bytesRemaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        val current = stream
        stream = null
        if (current != null) {
            runCatching { current.close() }
            transferEnded()
        }
        uri = null
    }
}
