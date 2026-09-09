package com.ryan.wanandroid.common.core.glide.transformation

import android.graphics.Bitmap
import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation
import com.ryan.wanandroid.core.utils.FastBlur
import java.security.MessageDigest

/**
 * 高斯模糊变换
 *
 * @param percent 模糊半径占图片短边的比例，取值范围 (0, 1]，默认 0.1
 * @author Cuizhen
 * @date 2018/9/13
 */
class BlurTransformation @JvmOverloads constructor(
    private val percent: Float = DEFAULT_PERCENT
) : BitmapTransformation() {

    override fun transform(pool: BitmapPool, toTransform: Bitmap, outWidth: Int, outHeight: Int): Bitmap {
        if (percent <= 0) return toTransform

        var radius = minOf(toTransform.width, toTransform.height) * percent
        var scale = 1f
        // 模糊算法的半径上限为 25，超出部分通过等比缩放来弥补模糊效果
        if (radius > MAX_RADIUS) {
            scale /= (radius / MAX_RADIUS)
            radius = MAX_RADIUS
        }
        return FastBlur.get().process(toTransform, radius, scale, false, false)
    }

    override fun toString(): String = "BlurTransformation(percent=$percent)"

    override fun equals(other: Any?): Boolean =
        other is BlurTransformation && other.percent == percent

    override fun hashCode(): Int = ID.hashCode() + percent.hashCode()

    override fun updateDiskCacheKey(messageDigest: MessageDigest) {
        messageDigest.update("$ID$percent".toByteArray(CHARSET))
    }

    companion object {
        private val ID = BlurTransformation::class.java.name
        private const val DEFAULT_PERCENT = 0.1f
        private const val MAX_RADIUS = 25f
    }
}