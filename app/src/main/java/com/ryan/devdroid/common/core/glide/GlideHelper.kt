package com.ryan.devdroid.common.core.glide

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import com.bumptech.glide.Glide
import com.bumptech.glide.RequestBuilder
import com.bumptech.glide.RequestManager
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation
import com.bumptech.glide.load.resource.gif.GifDrawable
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.BitmapImageViewTarget
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.target.ImageViewTarget
import com.bumptech.glide.request.transition.Transition
import com.ryan.devdroid.common.core.glide.progress.OnProgressListener
import com.ryan.devdroid.common.core.glide.progress.ProgressInterceptor
import com.ryan.devdroid.common.utils.AppContextHolder
import com.ryan.wanandroid.utils.listener.SimpleCallback
import com.ryan.wanandroid.utils.listener.SimpleListener

/**
 * Glide 图片加载框架的帮助类（Kotlin 版）
 *
 * 通过链式调用配置加载参数，支持 Drawable / Gif / Bitmap 三种加载类型，
 * 并支持加载进度回调（[onProgressListener]）。
 *
 * @author Cuizhen
 * @date 2018/8/29
 */
class GlideHelper private constructor(context: Context?) {
    
    private val manager: RequestManager = Glide.with(checkContext(context))
    
    // 三种加载类型各自缓存的 RequestBuilder，按需创建（对应原 Java 的懒加载 getBuilder 系列方法）
    private var builderDrawable: RequestBuilder<Drawable>? = null
    private var builderBitmap: RequestBuilder<Bitmap>? = null
    private var builderGif: RequestBuilder<GifDrawable>? = null
    
    private var cache = true
    private var placeHolder: Drawable? = null
    private var errorHolder: Drawable? = null
    private var bitmapTransformation: BitmapTransformation? = null
    
    private var onGlideProgressListener: OnGlideProgressListener? = null
    private var progressListener: OnProgressListener? = null
    private var progressHandler: Handler? = null
    private var imageUrl: String? = null
    
    private var loadAs: LoadAs = LoadAs.DRAWABLE
    
    /** 加载目标类型，用 enum 替代原 Java 中的 As 枚举 + int 常量 */
    enum class LoadAs { DRAWABLE, GIF, BITMAP }
    
    fun pauseRequests() = manager.pauseRequests()
    
    fun resumeRequests() = manager.resumeRequests()
    
    /** 使用高质量的 ARGB_8888 解码格式 */
    fun highQuality(): GlideHelper = apply {
        manager.setDefaultRequestOptions(RequestOptions().format(DecodeFormat.PREFER_ARGB_8888))
    }
    
    fun cache(cache: Boolean): GlideHelper = apply { this.cache = cache }
    
    fun placeHolder(placeHolder: Drawable?): GlideHelper = apply { this.placeHolder = placeHolder }
    
    fun errorHolder(errorHolder: Drawable?): GlideHelper = apply { this.errorHolder = errorHolder }
    
    fun transformation(transformation: BitmapTransformation?): GlideHelper = apply {
        this.bitmapTransformation = transformation
    }
    
    /** 设置加载进度监听，内部通过 Handler 将子线程的进度回调切换到主线程 */
    @SuppressLint("HandlerLeak")
    fun onProgressListener(listener: OnGlideProgressListener): GlideHelper = apply {
        onGlideProgressListener = listener
        progressHandler = Handler(Looper.getMainLooper()) { msg ->
            onGlideProgressListener?.onProgress(msg.obj as Float)
            true
        }
    }
    
    fun asDrawable(): GlideHelper = apply { loadAs = LoadAs.DRAWABLE }
    
    fun asGif(): GlideHelper = apply { loadAs = LoadAs.GIF }
    
    fun asBitmap(): GlideHelper = apply { loadAs = LoadAs.BITMAP }
    
    fun load(url: String): GlideHelper = apply {
        imageUrl = url
        when (loadAs) {
            LoadAs.DRAWABLE -> builderDrawable = drawableBuilder().load(url)
            LoadAs.GIF -> builderGif = gifBuilder().load(url)
            LoadAs.BITMAP -> builderBitmap = bitmapBuilder().load(url)
        }
    }
    
    fun load(uri: Uri): GlideHelper = apply {
        when (loadAs) {
            LoadAs.DRAWABLE -> builderDrawable = drawableBuilder().load(uri)
            LoadAs.GIF -> builderGif = gifBuilder().load(uri)
            LoadAs.BITMAP -> builderBitmap = bitmapBuilder().load(uri)
        }
    }
    
    fun load(resId: Int): GlideHelper = apply {
        when (loadAs) {
            LoadAs.DRAWABLE -> builderDrawable = drawableBuilder().load(resId)
            LoadAs.GIF -> builderGif = gifBuilder().load(resId)
            LoadAs.BITMAP -> builderBitmap = bitmapBuilder().load(resId)
        }
    }
    
    fun load(bitmap: Bitmap): GlideHelper = apply {
        when (loadAs) {
            LoadAs.DRAWABLE -> builderDrawable = drawableBuilder().load(bitmap)
            LoadAs.GIF -> builderGif = gifBuilder().load(bitmap)
            LoadAs.BITMAP -> builderBitmap = bitmapBuilder().load(bitmap)
        }
    }
    
    fun into(imageView: ImageView) {
        val url = imageUrl
        if (onGlideProgressListener != null && progressHandler != null && url != null) {
            progressListener = OnProgressListener { progress -> notifyProgressChanged(progress) }
            ProgressInterceptor.addProgressListener(url, progressListener)
        }
        
        var options = buildOptions()
        if (imageView.measuredWidth > 0 && imageView.measuredHeight > 0) {
            options = options.override(imageView.measuredWidth, imageView.measuredHeight)
        }
        
        when (loadAs) {
            LoadAs.DRAWABLE -> drawableBuilder().apply(options)
                .into(object : ImageViewTarget<Drawable>(imageView) {
                    override fun setResource(resource: Drawable?) {
                        imageView.setImageDrawable(resource)
                    }
                    
                    override fun onLoadStarted(placeholder: Drawable?) {
                        super.onLoadStarted(placeholder)
                        notifyLoadStarted()
                    }
                    
                    override fun onResourceReady(
                        resource: Drawable,
                        transition: Transition<in Drawable>?
                    ) {
                        super.onResourceReady(resource, transition)
                        notifyResourceReady()
                    }
                    
                    override fun onLoadFailed(errorDrawable: Drawable?) {
                        super.onLoadFailed(errorDrawable)
                        notifyLoadFailed()
                    }
                })
            
            LoadAs.GIF -> gifBuilder().apply(options)
                .into(object : ImageViewTarget<GifDrawable>(imageView) {
                    override fun setResource(resource: GifDrawable?) {
                        imageView.setImageDrawable(resource)
                    }
                    
                    override fun onLoadStarted(placeholder: Drawable?) {
                        super.onLoadStarted(placeholder)
                        notifyLoadStarted()
                    }
                    
                    override fun onResourceReady(
                        resource: GifDrawable,
                        transition: Transition<in GifDrawable>?
                    ) {
                        super.onResourceReady(resource, transition)
                        notifyResourceReady()
                    }
                    
                    override fun onLoadFailed(errorDrawable: Drawable?) {
                        super.onLoadFailed(errorDrawable)
                        notifyLoadFailed()
                    }
                })
            
            LoadAs.BITMAP -> bitmapBuilder().apply(options)
                .into(object : BitmapImageViewTarget(imageView) {
                    override fun onLoadStarted(placeholder: Drawable?) {
                        super.onLoadStarted(placeholder)
                        notifyLoadStarted()
                    }
                    
                    override fun onResourceReady(
                        resource: Bitmap,
                        transition: Transition<in Bitmap>?
                    ) {
                        super.onResourceReady(resource, transition)
                        notifyResourceReady()
                    }
                    
                    override fun onLoadFailed(errorDrawable: Drawable?) {
                        super.onLoadFailed(errorDrawable)
                        notifyLoadFailed()
                    }
                })
        }
    }
    
    private fun notifyProgressChanged(progress: Float) {
        progressHandler?.let { handler ->
            val msg = handler.obtainMessage().apply { obj = progress }
            handler.sendMessage(msg)
        }
    }
    
    private fun notifyLoadStarted() = notifyProgressChanged(0f)
    
    private fun notifyResourceReady() {
        notifyProgressChanged(1f)
        progressListener?.let { ProgressInterceptor.removeProgressListener(it) }
    }
    
    private fun notifyLoadFailed() {
        notifyProgressChanged(-1f)
        progressListener?.let { ProgressInterceptor.removeProgressListener(it) }
    }
    
    fun preload() {
        when (loadAs) {
            LoadAs.DRAWABLE -> drawableBuilder().apply(buildOptions()).preload()
            LoadAs.GIF -> gifBuilder().apply(buildOptions()).preload()
            LoadAs.BITMAP -> bitmapBuilder().apply(buildOptions()).preload()
        }
    }
    
    
    fun getBitmap(onSuccess: (bitmap: Bitmap) -> Unit = {},onLoadCleared:(placeholder: Drawable?) -> Unit = {}, onLoadFailed:(errorDrawable: Drawable?) -> Unit = {}) {
        bitmapBuilder().apply(buildOptions()).into(object : CustomTarget<Bitmap>(){
            override fun onResourceReady(
                resource: Bitmap,
                transition: Transition<in Bitmap>?
            ) {
                onSuccess(resource)
            }
            
            override fun onLoadCleared(placeholder: Drawable?) {
               onLoadCleared(placeholder)
            }
            
            override fun onLoadFailed(errorDrawable: Drawable?) {
                super.onLoadFailed(errorDrawable)
                onLoadFailed(errorDrawable)
            }
            
        })
    }
   
    
    @SuppressLint("CheckResult")
    private fun buildOptions(): RequestOptions {
        val options = RequestOptions()
        placeHolder?.let { options.placeholder(it) }
        errorHolder?.let { options.error(it) }
        if (cache) {
            options.diskCacheStrategy(DiskCacheStrategy.ALL)
        } else {
            options.skipMemoryCache(true).diskCacheStrategy(DiskCacheStrategy.NONE)
        }
        bitmapTransformation?.let { options.transform(it) }
        return options
    }
    
    // 三个 builder 采用惰性初始化，一旦创建即复用，避免重复调用 manager.asXxx()
    private fun drawableBuilder(): RequestBuilder<Drawable> =
        builderDrawable ?: manager.asDrawable().also { builderDrawable = it }
    
    private fun gifBuilder(): RequestBuilder<GifDrawable> =
        builderGif ?: manager.asGif().also { builderGif = it }
    
    private fun bitmapBuilder(): RequestBuilder<Bitmap> =
        builderBitmap ?: manager.asBitmap().also { builderBitmap = it }
    
    /** 进度回调接口，fun interface 支持 Lambda 写法 */
    fun interface OnGlideProgressListener {
        fun onProgress(progress: Float)
    }
    
    companion object {
        @JvmStatic
        fun with(context: Context?): GlideHelper = GlideHelper(context)
        
        private fun checkContext(context: Context?): Context =
            context ?: AppContextHolder.applicationContext
    }
}