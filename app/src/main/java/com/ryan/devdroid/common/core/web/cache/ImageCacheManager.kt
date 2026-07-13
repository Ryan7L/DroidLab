package com.ryan.devdroid.common.core.web.cache

import android.net.Uri
import android.webkit.WebResourceResponse
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.RequestOptions
import com.ryan.devdroid.common.utils.AppContextHolder
import java.io.InputStream
import java.util.concurrent.TimeUnit

object ImageCacheManager {
    private val supportExts = arrayListOf(
        "jpg", "jpeg", "png", "apng", "webp", "awebp", "gif",
    )
    
    // 弱网下 Glide.submit().get() 若不设超时可能无限期挂起该资源加载线程，
    // 超时后直接放弃缓存、交还给 WebView 自己走网络加载
    private const val LOAD_TIMEOUT_SECONDS = 5L
    
    fun get(
        uri: Uri,
    ): WebResourceResponse? {
        val ext = uri.fileExtensionOrNull() ?: return null
        if (supportExts.none { it.equals(ext, true) }) return null
        
        return try {
            Glide.with(AppContextHolder.applicationContext).asFile()
                .apply(RequestOptions().diskCacheStrategy(DiskCacheStrategy.DATA))
                .load(uri.toString())
                .submit()
                .get(LOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .inputStream()
                .toWebResourceResponse("image/$ext")
        } catch (e: Exception) {
            // 超时/解码失败/网络异常等，统一放弃缓存，返回 null 交还给 WebView 自己处理
            null
        }
    }
    
    private fun InputStream.toWebResourceResponse(mimeType: String): WebResourceResponse {
        // 图片是二进制内容，指定文本编码没有意义，传 null 更准确
        return WebResourceResponse(mimeType, null, this)
    }
}