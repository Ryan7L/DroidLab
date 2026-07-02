package com.ryan.devdroid.common.core.glide.progress

import okhttp3.Interceptor
import okhttp3.Response
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

/**
 * 加载进度拦截器：拦截网络响应，将响应体替换为携带进度回调的 [ProgressResponseBody]
 *
 * @author Cuizhen
 * @date 2018/9/17
 */
class ProgressInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        val url = request.url().toString()
        val progressListener = getProgressListener(url)
        val responseListener = progressListener?.let { OnProgressResponseListener(it) }
        return response.newBuilder()
            .body(ProgressResponseBody(url, response.body(), responseListener))
            .build()
    }

    /**
     * 将业务层的 [OnProgressListener] 适配为 [ProgressResponseBody.OnResponseListener]，
     * 并在下载完成 / 关闭 / 超时后自动移除监听，避免内存泄漏
     */
    private class OnProgressResponseListener(
        private val listener: OnProgressListener
    ) : ProgressResponseBody.OnResponseListener {

        override fun onStart(url: String, totalBytes: Long) {
            listener.onProgress(0f)
        }

        override fun onRead(url: String, readBytes: Long, totalBytes: Long) {
            listener.onProgress(readBytes.toFloat() / totalBytes.toFloat())
        }

        override fun onDone(url: String, totalBytes: Long) {
            listener.onProgress(1f)
            removeProgressListener(url)
        }

        override fun onClose(url: String, readBytes: Long, totalBytes: Long) {
            listener.onProgress(if (readBytes == totalBytes) 1f else 0f)
            removeProgressListener(url)
        }

        override fun onTimeout(url: String, readBytes: Long, totalBytes: Long) {
            listener.onProgress(-1f)
            removeProgressListener(url)
        }
    }

    companion object {
        // key 为图片 url，value 为监听器的弱引用；ConcurrentHashMap 保证并发读写安全，
        // 弱引用避免长期持有 Activity/View 造成内存泄漏
        private val listenerMap = ConcurrentHashMap<String, WeakReference<OnProgressListener>>()

        /**
         * 根据 url 查找监听器，遍历过程中顺便清理已被 GC 回收的弱引用
         */
        fun getProgressListener(url: String): OnProgressListener? {
            val iterator = listenerMap.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                val listener = entry.value.get()
                if (listener == null) {
                    iterator.remove()
                    continue
                }
                if (entry.key == url) {
                    return listener
                }
            }
            return null
        }

        fun addProgressListener(url: String, progressListener: OnProgressListener?) {
            progressListener ?: return
            listenerMap[url] = WeakReference(progressListener)
        }

        fun removeProgressListener(listener: OnProgressListener) {
            listenerMap.entries.removeAll { it.value.get() == listener }
        }

        fun removeProgressListener(url: String) {
            // ConcurrentHashMap 支持直接按 key 删除，无需再手动遍历（相较原 Java 实现更简洁）
            listenerMap.remove(url)
        }
    }
}