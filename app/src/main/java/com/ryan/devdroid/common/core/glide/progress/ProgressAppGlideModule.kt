package com.ryan.devdroid.common.core.glide.progress

import android.content.Context
import com.bumptech.glide.Glide
import com.bumptech.glide.Registry
import com.bumptech.glide.annotation.GlideModule
import com.bumptech.glide.integration.okhttp3.OkHttpUrlLoader
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.module.AppGlideModule
import okhttp3.OkHttpClient
import per.goweii.rxhttp.request.utils.HttpsCompat
import java.io.InputStream

/**
 * 自定义 Glide 模块
 *
 * 将 Glide 默认的网络加载器替换为携带进度监听 [ProgressInterceptor] 的 OkHttpClient，
 * 从而实现图片下载进度的回调。
 *
 * @author Cuizhen
 * @date 2018/9/17
 */
@GlideModule
class ProgressAppGlideModule : AppGlideModule() {

    override fun registerComponents(context: Context, glide: Glide, registry: Registry) {
        // 替换 GlideUrl -> InputStream 的默认加载器为自定义 OkHttp 加载器
        registry.replace(GlideUrl::class.java, InputStream::class.java, OkHttpUrlLoader.Factory(okHttpClient))
    }

    // 关闭 AndroidManifest 解析，避免与手动注册的 Module 产生冲突，提升启动性能
    override fun isManifestParsingEnabled(): Boolean = false

    companion object {
        // 懒加载单例 OkHttpClient，线程安全，避免重复创建带来的资源浪费
        private val okHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder().apply {
//                HttpsCompat.ignoreSSLForOkHttp(this)
//                HttpsCompat.enableTls12ForOkHttp(this)
                addInterceptor(ProgressInterceptor())
            }.build()
        }
    }
}