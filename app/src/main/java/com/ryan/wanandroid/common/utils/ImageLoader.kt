package com.ryan.wanandroid.common.utils

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.widget.ImageView
import androidx.core.content.ContextCompat
import com.ryan.wanandroid.common.core.glide.GlideHelper
import com.ryan.wanandroid.common.core.glide.transformation.BlurTransformation
import com.ryan.wanandroid.common.core.glide.transformation.RoundTransformation
import com.ryan.wanandroid.R

/**
 * 图片加载统一入口，封装各业务场景下常用的 [GlideHelper] 配置
 *
 * 使用 `object` 单例替代 Java 里的静态工具类，方法上加 `@JvmStatic`
 * 保证 Java 端仍可通过 `ImageLoader.xxx()` 的方式调用，无需改动 Kotlin 之外的调用方
 *
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
object ImageLoader {

    // 统一的占位图 / 错误图，避免每个方法都重复取 Drawable
    private fun placeHolderDrawable(imageView: ImageView) =
        ContextCompat.getDrawable(imageView.context, R.drawable.shape_image_place_holder)

    @JvmStatic
    fun image(imageView: ImageView, url: String?) {
        GlideHelper.with(imageView.context)
            .errorHolder(placeHolderDrawable(imageView))
            .placeHolder(placeHolderDrawable(imageView))
            .cache(true)
            .load(url ?: return)
            .into(imageView)
    }

    @JvmStatic
    fun roundImage(imageView: ImageView, url: String?, radius: Int) {
        GlideHelper.with(imageView.context)
            .errorHolder(placeHolderDrawable(imageView))
            .placeHolder(placeHolderDrawable(imageView))
            .transformation(RoundTransformation(radius))
            .cache(true)
            .load(url ?: return)
            .into(imageView)
    }

    @JvmStatic
    fun gif(imageView: ImageView, url: String?) {
        GlideHelper.with(imageView.context)
            .asGif()
            .errorHolder(placeHolderDrawable(imageView))
            .placeHolder(placeHolderDrawable(imageView))
            .cache(true)
            .load(url ?: return)
            .into(imageView)
    }

    @JvmStatic
    fun banner(imageView: ImageView, url: String?) {
        GlideHelper.with(imageView.context)
            .errorHolder(placeHolderDrawable(imageView))
            .placeHolder(placeHolderDrawable(imageView))
            .cache(true)
            .load(url ?: return)
            .into(imageView)
    }

    @JvmStatic
    fun userIcon(imageView: ImageView, url: String?) {
        GlideHelper.with(imageView.context)
            .cache(true)
            .errorHolder(placeHolderDrawable(imageView))
            .placeHolder(placeHolderDrawable(imageView))
            .load(url ?: return)
            .into(imageView)
    }

    @JvmStatic
    fun userIcon(imageView: ImageView, uri: Uri?) {
        GlideHelper.with(imageView.context)
            .cache(true)
            .errorHolder(placeHolderDrawable(imageView))
            .placeHolder(placeHolderDrawable(imageView))
            .load(uri ?: return)
            .into(imageView)
    }

    @JvmStatic
    fun userBlur(imageView: ImageView, url: String?) {
        if (url.isNullOrEmpty()) {
            imageView.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
            return
        }
        GlideHelper.with(imageView.context)
            .cache(true)
            .load(url)
            .transformation(BlurTransformation(BLUR_PERCENT))
            .into(imageView)
    }

    @JvmStatic
    fun userBlur(imageView: ImageView, uri: Uri?) {
        if (uri == null) {
            imageView.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
            return
        }
        GlideHelper.with(imageView.context)
            .cache(true)
            .load(uri)
            .transformation(BlurTransformation(BLUR_PERCENT))
            .into(imageView)
    }

    @JvmStatic
    fun userBlur(imageView: ImageView, res: Int) {
        GlideHelper.with(imageView.context)
            // .errorHolder(R.drawable.image_holder)
            // .placeHolder(R.drawable.image_holder)
            .cache(true)
            .load(res)
            .transformation(BlurTransformation(BLUR_PERCENT))
            .into(imageView)
    }

    // 用户头像模糊效果统一的模糊比例，抽成常量避免魔法数字散落各处
    private const val BLUR_PERCENT = 0.2F
}