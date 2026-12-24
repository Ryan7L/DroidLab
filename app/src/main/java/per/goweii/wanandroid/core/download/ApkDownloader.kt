package per.goweii.wanandroid.core.download

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * APK 流式下载状态。
 */
sealed interface DownloadState {
    data object Starting : DownloadState
    data class Downloading(
        val downloadedBytes: Long,
        val contentLength: Long,
        val progressPercent: Int,
        val bytesPerSecond: Float,
    ) : DownloadState

    data class Completed(val file: File) : DownloadState
    data class Failed(val throwable: Throwable) : DownloadState
}

/**
 * 基于 OkHttp 5 + 协程的流式 APK 下载器（替代旧 `RxDownload`）。
 *
 * - 支持主/备多地址按序重试（每个地址最多重试 [maxRetriesPerUrl] 次）；
 * - 写入 `.part` 临时文件，完成后原子重命名为目标文件，取消或异常自动清理残留；
 * - 协程取消时同步触发 `Call.cancel()`，立即中断底层连接。
 */
class ApkDownloader(
    private val okHttpClient: OkHttpClient,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    fun download(
        urls: List<String>,
        targetFile: File,
        maxRetriesPerUrl: Int = DEFAULT_MAX_RETRIES_PER_URL,
    ): Flow<DownloadState> = flow {
        val validUrls = urls.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (validUrls.isEmpty()) {
            emit(DownloadState.Failed(IllegalArgumentException("Empty download url")))
            return@flow
        }

        val attempts = buildList {
            for (url in validUrls) {
                repeat(maxRetriesPerUrl.coerceAtLeast(1)) { add(url) }
            }
        }

        var lastError: Throwable? = null
        for (url in attempts) {
            currentCoroutineContext().ensureActive()
            emit(DownloadState.Starting)
            try {
                downloadSingle(url = url, targetFile = targetFile) { state ->
                    emit(state)
                }
                emit(DownloadState.Completed(targetFile))
                return@flow
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                lastError = t
            }
        }
        emit(DownloadState.Failed(lastError ?: IOException("Download failed")))
    }.flowOn(ioDispatcher)

    private suspend fun downloadSingle(
        url: String,
        targetFile: File,
        onState: suspend (DownloadState.Downloading) -> Unit,
    ) {
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
        if (tempFile.exists()) {
            tempFile.delete()
        }

        val request = Request.Builder().url(url).get().build()
        val call = okHttpClient.newCall(request)
        val response = call.await()

        try {
            response.use { res ->
                if (!res.isSuccessful) {
                    throw IOException("HTTP ${res.code} downloading $url")
                }
                val body = res.body
                val contentLength = body.contentLength()
                onState(
                    DownloadState.Downloading(
                        downloadedBytes = 0L,
                        contentLength = contentLength,
                        progressPercent = 0,
                        bytesPerSecond = 0f,
                    ),
                )

                val buffer = ByteArray(BUFFER_SIZE)
                var downloaded = 0L
                var lastReportTime = clockMs()
                var lastReportBytes = 0L
                var lastPercent = -1

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = clockMs()
                            val elapsedMs = now - lastReportTime
                            val percent = computePercent(downloaded, contentLength)
                            if (elapsedMs >= SPEED_SAMPLE_INTERVAL_MS || (percent != lastPercent && percent == 100)) {
                                val deltaBytes = downloaded - lastReportBytes
                                val bps = if (elapsedMs > 0L) deltaBytes * 1000f / elapsedMs else 0f
                                lastReportTime = now
                                lastReportBytes = downloaded
                                lastPercent = percent
                                onState(
                                    DownloadState.Downloading(
                                        downloadedBytes = downloaded,
                                        contentLength = contentLength,
                                        progressPercent = percent,
                                        bytesPerSecond = bps,
                                    ),
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (contentLength > 0L && downloaded < contentLength) {
                    throw IOException("Incomplete download: $downloaded/$contentLength")
                }
                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                onState(
                    DownloadState.Downloading(
                        downloadedBytes = downloaded,
                        contentLength = if (contentLength > 0L) contentLength else downloaded,
                        progressPercent = 100,
                        bytesPerSecond = 0f,
                    ),
                )
            }
        } catch (t: Throwable) {
            tempFile.delete()
            targetFile.delete()
            throw t
        }
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) {
                    cont.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (cont.isActive) {
                    cont.resume(response)
                } else {
                    response.close()
                }
            }
        })
    }

    companion object {
        private const val DEFAULT_MAX_RETRIES_PER_URL = 3
        private const val BUFFER_SIZE = 16 * 1024
        private const val SPEED_SAMPLE_INTERVAL_MS = 300L

        internal fun computePercent(downloaded: Long, contentLength: Long): Int {
            if (contentLength <= 0L) return 0
            return ((downloaded * 100L) / contentLength).toInt().coerceIn(0, 100)
        }

        fun formatSpeed(bytesPerSecond: Float): String {
            if (bytesPerSecond <= 0f) return ""
            return when {
                bytesPerSecond >= 1024f * 1024f ->
                    String.format(Locale.US, "%.2fMB/s", bytesPerSecond / (1024f * 1024f))

                bytesPerSecond >= 1024f ->
                    String.format(Locale.US, "%.1fKB/s", bytesPerSecond / 1024f)

                else ->
                    String.format(Locale.US, "%.0fB/s", bytesPerSecond)
            }
        }
    }
}
