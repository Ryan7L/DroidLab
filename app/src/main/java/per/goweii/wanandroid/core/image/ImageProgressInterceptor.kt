package per.goweii.wanandroid.core.image

import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.Source
import okio.buffer
import java.io.IOException
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 大图加载进度回调（progress 取值 `[0f, 1f]`，失败时返回 `-1f`）。
 */
fun interface ImageProgressListener {
    fun onProgress(progress: Float)
}

/**
 * 线程安全的 OkHttp 图片下载进度拦截器（供 Coil 3 共享客户端挂载，替代旧 `ProgressInterceptor.java`）。
 */
object ImageProgressInterceptor : Interceptor {

    private val listeners = ConcurrentHashMap<String, CopyOnWriteArrayList<WeakReference<ImageProgressListener>>>()

    fun addListener(url: String, listener: ImageProgressListener) {
        if (url.isBlank()) return
        val list = listeners.computeIfAbsent(url) { CopyOnWriteArrayList() }
        pruneDead(list)
        list.add(WeakReference(listener))
    }

    fun removeListener(url: String, listener: ImageProgressListener? = null) {
        if (url.isBlank()) return
        if (listener == null) {
            listeners.remove(url)
            return
        }
        val list = listeners[url] ?: return
        list.removeAll { ref ->
            val target = ref.get()
            target == null || target === listener
        }
        if (list.isEmpty()) {
            listeners.remove(url, list)
        }
    }

    internal fun clearAllForTest() {
        listeners.clear()
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url.toString()
        val response = chain.proceed(request)
        val active = snapshotListeners(url)
        if (active.isEmpty()) return response

        val wrappedBody = ProgressResponseBody(
            delegate = response.body,
            onProgress = { progress ->
                dispatchProgress(url, progress)
            },
            onComplete = {
                listeners.remove(url)
            },
        )
        return response.newBuilder().body(wrappedBody).build()
    }

    private fun snapshotListeners(url: String): List<ImageProgressListener> {
        val list = listeners[url] ?: return emptyList()
        val alive = ArrayList<ImageProgressListener>(list.size)
        var hasDead = false
        for (ref in list) {
            val target = ref.get()
            if (target != null) {
                alive += target
            } else {
                hasDead = true
            }
        }
        if (hasDead) {
            pruneDead(list)
            if (list.isEmpty()) {
                listeners.remove(url, list)
            }
        }
        return alive
    }

    private fun dispatchProgress(url: String, progress: Float) {
        for (listener in snapshotListeners(url)) {
            listener.onProgress(progress)
        }
    }

    private fun pruneDead(list: CopyOnWriteArrayList<WeakReference<ImageProgressListener>>) {
        list.removeAll { it.get() == null }
    }

    private class ProgressResponseBody(
        private val delegate: ResponseBody,
        private val onProgress: (Float) -> Unit,
        private val onComplete: () -> Unit,
    ) : ResponseBody() {

        private var bufferedSource: BufferedSource? = null

        override fun contentType(): MediaType? = delegate.contentType()

        override fun contentLength(): Long = delegate.contentLength()

        override fun source(): BufferedSource {
            return bufferedSource ?: wrappingSource(delegate.source()).buffer().also {
                bufferedSource = it
            }
        }

        private fun wrappingSource(source: Source): Source = object : ForwardingSource(source) {
            private var totalRead = 0L
            private var started = false
            private var finished = false

            override fun read(sink: Buffer, byteCount: Long): Long {
                val bytesRead = try {
                    super.read(sink, byteCount)
                } catch (e: IOException) {
                    if (!finished) {
                        finished = true
                        onProgress(-1f)
                        onComplete()
                    }
                    throw e
                }

                val total = contentLength()
                if (bytesRead == -1L) {
                    if (!finished) {
                        finished = true
                        onProgress(1f)
                        onComplete()
                    }
                } else {
                    if (!started) {
                        started = true
                        onProgress(0f)
                    }
                    totalRead += bytesRead
                    if (total > 0L) {
                        onProgress((totalRead.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
                return bytesRead
            }

            override fun close() {
                if (!finished) {
                    finished = true
                    val total = contentLength()
                    if (total > 0L && totalRead >= total) {
                        onProgress(1f)
                    }
                    onComplete()
                }
                super.close()
            }
        }
    }
}
