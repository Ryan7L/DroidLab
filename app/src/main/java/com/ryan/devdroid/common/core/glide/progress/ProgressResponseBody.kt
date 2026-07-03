package com.ryan.devdroid.common.core.glide.progress

import okhttp3.MediaType
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.Okio
import okio.Source
import okio.Timeout
import okio.buffer

/**
 * 包装 OkHttp 的 [ResponseBody]，在读取数据流的过程中回调下载进度
 *
 * @author Cuizhen
 * @date 2018/9/17
 */
class ProgressResponseBody(
    private val url: String,
    private val responseBody: ResponseBody?,
    private val listener: OnResponseListener?
) : ResponseBody() {

    // 懒加载包装后的数据源，保证只被包装一次
    private val bufferedSource: BufferedSource by lazy {
        wrap(responseBody!!.source()).buffer()
    }

    override fun contentType(): MediaType? = responseBody?.contentType()

    override fun contentLength(): Long = responseBody?.contentLength() ?: -1L

    override fun source(): BufferedSource = bufferedSource

    /**
     * 用 [ForwardingSource] 包装原始数据源，拦截 read / close / timeout 事件来计算进度
     */
    private fun wrap(source: Source): Source = object : ForwardingSource(source) {
        private var totalBytesRead = 0L

        override fun timeout(): Timeout {
            listener?.onTimeout(url, totalBytesRead, contentLength())
            return super.timeout()
        }

        override fun close() {
            listener?.onClose(url, totalBytesRead, contentLength())
            super.close()
        }

        override fun read(sink: Buffer, byteCount: Long): Long {
            val bytesRead = super.read(sink, byteCount)
            listener?.let {
                if (bytesRead < 0) {
                    // 读取结束（EOF）
                    it.onDone(url, contentLength())
                } else {
                    if (totalBytesRead == 0L) {
                        it.onStart(url, contentLength())
                    }
                    totalBytesRead += bytesRead
                    it.onRead(url, totalBytesRead, contentLength())
                }
            }
            return bytesRead
        }
    }

    interface OnResponseListener {
        fun onStart(url: String, totalBytes: Long)
        fun onRead(url: String, readBytes: Long, totalBytes: Long)
        fun onDone(url: String, totalBytes: Long)
        fun onClose(url: String, readBytes: Long, totalBytes: Long)
        fun onTimeout(url: String, readBytes: Long, totalBytes: Long)
    }
}