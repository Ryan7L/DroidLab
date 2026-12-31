package per.goweii.wanandroid.core.web.reader

import com.crayon.web.reader.model.FetchedPage
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import per.goweii.wanandroid.core.web.policy.WanCookieBridge
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** 阅读模式网页抓取结果。 */
sealed interface FetchResult {
    /** 抓取成功，返回最终重定向地址、解码后的 HTML 原文及编码元信息。 */
    data class Success(val page: FetchedPage) : FetchResult
    
    /** 抓取失败，[message] 可直接用于界面提示，[httpStatusCode] 保留服务端 HTTP 状态码（如 404）。 */
    data class Failure(
        val message: String,
        val httpStatusCode: Int? = null,
    ) : FetchResult
}

/**
 * 阅读模式专用抓取器。
 *
 * 与 WanAndroid API 的 OkHttp 客户端隔离：不携带 API 鉴权拦截器；站点 Cookie 通过
 * [WanCookieBridge.WebViewCookieJar] 仅按目标 host 读取当前 WebView 会话；
 * 固定使用移动端 UA，避免简书等站点对桌面 UA 返回无正文的 SPA 空壳。
 */
class WanArticleFetcher {
    
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .cookieJar(WanCookieBridge.WebViewCookieJar())
        .build()
    
    /**
     * 通过 OkHttp 异步请求 + [suspendCancellableCoroutine] 抓取目标 HTML 页面：
     * 协程取消时通过 `invokeOnCancellation` 立即中断底层 `call.cancel()`，避免页面退出后继续占用连接，
     * 同时保证 `CancellationException` 正常传播而非被吞成普通失败。
     */
    suspend fun fetch(url: String): FetchResult {
        val httpUrl = url.toHttpUrlOrNull()
            ?: return FetchResult.Failure("不支持的网页地址")
        val request = Request.Builder()
            .url(httpUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.5")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .build()
        val call = client.newCall(request)
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                call.cancel()
            }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (!continuation.isActive || call.isCanceled()) return
                        continuation.resume(FetchResult.Failure(e.message ?: "网络请求失败"))
                    }
                    
                    override fun onResponse(call: Call, response: Response) {
                        val result = try {
                            response.use {
                                parseResponse(
                                    httpUrl.toString(),
                                    it
                                ) { continuation.isActive }
                            }
                        } catch (exception: Exception) {
                            if (!continuation.isActive || call.isCanceled()) return
                            FetchResult.Failure(exception.message ?: "网络请求失败")
                        }
                        if (continuation.isActive && result != null) {
                            continuation.resume(result)
                        }
                    }
                },
            )
        }
    }
    
    private fun parseResponse(
        requestedUrl: String,
        response: Response,
        isActive: () -> Boolean,
    ): FetchResult? {
        if (!isActive()) return null
        if (!response.isSuccessful) {
            return FetchResult.Failure(
                message = "网页请求失败（HTTP ${response.code}）",
                httpStatusCode = response.code,
            )
        }
        val contentType = response.header("Content-Type")
        if (contentType != null &&
            !contentType.contains("text/html", ignoreCase = true) &&
            !contentType.contains("application/xhtml", ignoreCase = true)
        ) {
            return FetchResult.Failure("目标地址不是 HTML 网页")
        }
        val body = response.body
        if (body.contentLength() > MAX_HTML_BYTES) {
            return FetchResult.Failure("网页内容过大")
        }
        val bytes = readLimited(body.byteStream(), MAX_HTML_BYTES, isActive)
            ?: return if (isActive()) FetchResult.Failure("网页内容过大") else null
        if (!isActive()) return null
        val charset = detectCharset(contentType, bytes)
        // 去除可能存在的 UTF-8 BOM，避免干扰后续 HTML 解析与首行文本匹配。
        val html = String(bytes, charset).removePrefix("\uFEFF")
        if (html.isBlank()) {
            return FetchResult.Failure("网页返回了空内容")
        }
        return FetchResult.Success(
            FetchedPage(
                requestedUrl = requestedUrl,
                finalUrl = response.request.url.toString(),
                html = html,
                contentType = contentType,
                charset = charset.name(),
            ),
        )
    }
    
    /** 按上限 [maxBytes] 读取输入流（防 chunked 响应无 Content-Length 导致 OOM），超限或取消时返回 `null`。 */
    private fun readLimited(
        input: InputStream,
        maxBytes: Int,
        isActive: () -> Boolean,
    ): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var totalBytes = 0
        while (isActive()) {
            val bytesRead = input.read(buffer)
            if (bytesRead < 0) break
            totalBytes += bytesRead
            if (totalBytes > maxBytes) return null
            output.write(buffer, 0, bytesRead)
        }
        return if (isActive()) output.toByteArray() else null
    }
    
    /**
     * 按「HTTP Content-Type 头 -> HTML 前 [CHARSET_SNIFF_BYTES] 字节 `<meta charset>` -> UTF-8」顺序探测字符集。
     */
    private fun detectCharset(contentType: String?, bytes: ByteArray): Charset {
        val headerCharset = CHARSET_PATTERN.find(contentType.orEmpty())
            ?.groupValues
            ?.getOrNull(1)
        if (headerCharset != null) {
            runCatching { Charset.forName(headerCharset) }.getOrNull()?.let { return it }
        }
        // 用 ISO-8859-1 单字节无损解码头部片段，保证 ASCII meta 标签匹配不因多字节编码错位。
        val headSnippet =
            String(bytes, 0, minOf(bytes.size, CHARSET_SNIFF_BYTES), Charsets.ISO_8859_1)
        val metaCharset = META_CHARSET_PATTERN.find(headSnippet)?.groupValues?.getOrNull(1)
        if (metaCharset != null) {
            runCatching { Charset.forName(metaCharset) }.getOrNull()?.let { return it }
        }
        return Charsets.UTF_8
    }
    
    private companion object {
        const val CONNECT_TIMEOUT_SECONDS = 12L
        const val READ_TIMEOUT_SECONDS = 18L
        const val WRITE_TIMEOUT_SECONDS = 10L
        const val BUFFER_SIZE = 8 * 1024
        const val CHARSET_SNIFF_BYTES = 4096
        
        /** 允许抓取的单个 HTML 最大体积（5 MiB），避免误抓大文件撑爆内存。 */
        const val MAX_HTML_BYTES = 5 * 1024 * 1024
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        
        val CHARSET_PATTERN =
            Regex("charset\\s*=\\s*[\"']?([A-Za-z0-9_\\-]+)", RegexOption.IGNORE_CASE)
        val META_CHARSET_PATTERN = Regex(
            "<meta[^>]+charset\\s*=\\s*[\"']?([A-Za-z0-9_\\-]+)",
            RegexOption.IGNORE_CASE,
        )
    }
}
