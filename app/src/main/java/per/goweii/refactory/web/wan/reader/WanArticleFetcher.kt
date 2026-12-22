package per.goweii.refactory.web.wan.reader

import per.goweii.refactory.web.wan.policy.WanCookieBridge
import com.crayon.web.reader.model.FetchedPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

/** 阅读模式网页抓取结果。 */
sealed interface FetchResult {
    /** 抓取成功，返回最终重定向地址、解码后的 HTML 原文及编码元信息。 */
    data class Success(val page: FetchedPage) : FetchResult

    /** 抓取失败，[message] 可直接用于界面提示。 */
    data class Failure(val message: String) : FetchResult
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
     * 在 IO 线程抓取目标 HTML 页面，限制最大响应体积为 [MAX_HTML_BYTES]，并将协程取消桥接到 OkHttp `call.cancel()`。
     */
    suspend fun fetch(url: String): FetchResult = withContext(Dispatchers.IO) {
        val httpUrl = url.toHttpUrlOrNull()
            ?: return@withContext FetchResult.Failure("不支持的网页地址")
        val request = Request.Builder()
            .url(httpUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.5")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .build()
        val call = client.newCall(request)
        // 同步执行 call.execute() 时不响应协程取消，注册完成回调以便页面退出时立即中断底层 Socket。
        val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
            if (cause != null) call.cancel()
        }
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext FetchResult.Failure("网页请求失败（HTTP ${response.code}）")
                }
                val contentType = response.header("Content-Type")
                if (contentType != null &&
                    !contentType.contains("text/html", ignoreCase = true) &&
                    !contentType.contains("application/xhtml", ignoreCase = true)
                ) {
                    return@withContext FetchResult.Failure("目标地址不是 HTML 网页")
                }
                if (response.body.contentLength() > MAX_HTML_BYTES) {
                    return@withContext FetchResult.Failure("网页内容过大")
                }
                val bytes = readLimited(response.body.byteStream(), MAX_HTML_BYTES)
                    ?: return@withContext FetchResult.Failure("网页内容过大")
                val charset = detectCharset(contentType, bytes)
                // 去除可能存在的 UTF-8 BOM，避免干扰后续 HTML 解析与首行文本匹配。
                val html = String(bytes, charset).removePrefix("\uFEFF")
                if (html.isBlank()) {
                    return@withContext FetchResult.Failure("网页返回了空内容")
                }
                FetchResult.Success(
                    FetchedPage(
                        requestedUrl = httpUrl.toString(),
                        finalUrl = response.request.url.toString(),
                        html = html,
                        contentType = contentType,
                        charset = charset.name(),
                    ),
                )
            }
        } catch (exception: Exception) {
            if (call.isCanceled()) {
                FetchResult.Failure("请求已取消")
            } else {
                FetchResult.Failure(exception.message ?: "网络请求失败")
            }
        } finally {
            cancelHandle?.dispose()
        }
    }

    /** 按上限 [maxBytes] 读取输入流（防 chunked 响应无 Content-Length 导致 OOM），超限时返回 `null`。 */
    private fun readLimited(input: InputStream, maxBytes: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var totalBytes = 0
        while (true) {
            val bytesRead = input.read(buffer)
            if (bytesRead < 0) break
            totalBytes += bytesRead
            if (totalBytes > maxBytes) return null
            output.write(buffer, 0, bytesRead)
        }
        return output.toByteArray()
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
        val headSnippet = String(bytes, 0, minOf(bytes.size, CHARSET_SNIFF_BYTES), Charsets.ISO_8859_1)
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

        val CHARSET_PATTERN = Regex("charset\\s*=\\s*[\"']?([A-Za-z0-9_\\-]+)", RegexOption.IGNORE_CASE)
        val META_CHARSET_PATTERN = Regex(
            "<meta[^>]+charset\\s*=\\s*[\"']?([A-Za-z0-9_\\-]+)",
            RegexOption.IGNORE_CASE,
        )
    }
}
