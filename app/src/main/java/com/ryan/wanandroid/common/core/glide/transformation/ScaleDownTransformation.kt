package com.ryan.wanandroid.common.core.glide.transformation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation
import com.ryan.wanandroid.utils.display.DisplayInfoUtils
import java.security.MessageDigest

/**
 * 等比缩小变换：当图片尺寸超过屏幕尺寸时按比例缩小，避免加载过大 Bitmap 导致 OOM
 *
 * @author Cuizhen
 * @date 2018/9/13
 */
class ScaleDownTransformation : BitmapTransformation() {

    private val maxWidth: Float = DisplayInfoUtils.getInstance().widthPixels.toFloat()
    private val maxHeight: Float = DisplayInfoUtils.getInstance().heightPixels.toFloat()

    override fun transform(pool: BitmapPool, toTransform: Bitmap, outWidth: Int, outHeight: Int): Bitmap {
        if (toTransform.width <= maxWidth && toTransform.height <= maxHeight) {
            return toTransform
        }
        val scale = minOf(maxWidth / toTransform.width, maxHeight / toTransform.height)
        val scaledWidth = (toTransform.width * scale).toInt()
        val scaledHeight = (toTransform.height * scale).toInt()

        val output = pool.get(scaledWidth, scaledHeight, toTransform.config)
        // 注：原 Java 版本使用了一个共享的成员 Canvas，在多线程/并发变换时并不安全，
        // 这里改为局部变量，Canvas 创建开销很小，安全性优先
        Canvas(output).drawBitmap(
            toTransform,
            Rect(0, 0, toTransform.width, toTransform.height),
            Rect(0, 0, scaledWidth, scaledHeight),
            null
        )
        return output
    }

    override fun equals(other: Any?): Boolean = other is ScaleDownTransformation

    override fun hashCode(): Int = ID.hashCode()

    override fun updateDiskCacheKey(messageDigest: MessageDigest) {
        messageDigest.update(ID.toByteArray(CHARSET))
    }

    companion object {
        private val ID = ScaleDownTransformation::class.java.name
    }
}