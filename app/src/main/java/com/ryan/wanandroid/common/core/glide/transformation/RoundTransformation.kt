package com.ryan.wanandroid.common.core.glide.transformation

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.Px
import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation
import java.security.MessageDigest

/**
 * 圆角裁剪变换
 *
 * @param radius 圆角半径（像素）
 * @author Cuizhen
 */
class RoundTransformation(@param:Px private val radius: Int) : BitmapTransformation() {

    override fun transform(pool: BitmapPool, toTransform: Bitmap, outWidth: Int, outHeight: Int): Bitmap =
        roundCrop(pool, toTransform)

    private fun roundCrop(pool: BitmapPool, source: Bitmap): Bitmap {
        val result = pool.get(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint().apply {
            shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            isAntiAlias = true
        }
        val rectF = RectF(0f, 0f, source.width.toFloat(), source.height.toFloat())
        canvas.drawRoundRect(rectF, radius.toFloat(), radius.toFloat(), paint)
        return result
    }

    override fun toString(): String = "RoundTransformation(radius=$radius)"

    override fun equals(other: Any?): Boolean =
        other is RoundTransformation && other.radius == radius

    override fun hashCode(): Int = ID.hashCode() + radius.hashCode()

    override fun updateDiskCacheKey(messageDigest: MessageDigest) {
        messageDigest.update("$ID$radius".toByteArray(CHARSET))
    }

    companion object {
        // 注：原 Java 代码中 ID 误取自 BlurTransformation.class.getName()，
        // 会导致磁盘缓存 key 冲突，这里改为 RoundTransformation 自身的类名
        private val ID = RoundTransformation::class.java.name
    }
}