package com.ryan.wanandroid.common.core.web.core.model

import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.io.InputStream

/**
 * 统一的 Web 响应描述（独立于 Android WebResourceResponse）。
 *
 * 让 Plugin/Handler 只关心"内容是什么"，最终在 WebView 层再转为 [WebResourceResponse]。
 */
data class WebResponse(
    val mimeType: String,
    val encoding: String? = "utf-8",
    val body: WebBody,
    val responseHeaders: Map<String, String>? = null,
) {
    fun toInputStream(): InputStream = body.toInputStream(encoding)
}

/**
 * 响应体抽象：支持文本/二进制/流。
 * - 文本：便于 Transformer 做字符串改写；
 * - 二进制：图片等资源；
 * - 流：网络流/文件流。
 */
sealed interface WebBody {
    fun toInputStream(encoding: String?): InputStream

    data class Text(val value: String) : WebBody {
        override fun toInputStream(encoding: String?): InputStream {
            val charset = runCatching { charset(encoding ?: "utf-8") }.getOrDefault(Charsets.UTF_8)
            return ByteArrayInputStream(value.toByteArray(charset))
        }
    }

    data class Bytes(val value: ByteArray) : WebBody {
        override fun toInputStream(encoding: String?): InputStream = ByteArrayInputStream(value)
    }

    data class Stream(val value: InputStream) : WebBody {
        override fun toInputStream(encoding: String?): InputStream = value
    }
}

/**
 * Android 适配器：将 [WebResponse] 转换为 [WebResourceResponse]。
 */
object AndroidWebResourceResponseWriter {
    fun write(resp: WebResponse): WebResourceResponse {
        return WebResourceResponse(resp.mimeType, resp.encoding, resp.toInputStream()).apply {
            resp.responseHeaders?.let { responseHeaders = it }
        }
    }
}
