package com.ryan.wanandroid.core.utils

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PaintFlagsDrawFilter
import android.graphics.Rect
import android.view.View
import android.widget.ImageView
import kotlin.math.max

/**
 * Bitmap 处理工具：截图、裁剪、缩放
 *
 * 原 Java 版本是包内可见（无修饰符）的单例类，这里用 `internal object` 对应：
 * - `internal` 对应包内可见性（实际是模块内可见，比包内可见更宽，但语义最接近）
 * - `object` 单例替代原来的双重检查锁定
 *
 * @author CuiZhen
 */
internal object BitmapProcessor {

    private var realTimeMode = false

    private var filter: PaintFlagsDrawFilter? = null
    private var paint: Paint? = null
    private var canvas: Canvas? = null

    /**
     * 实时模式：开启后复用内部的 Paint/Canvas/Filter，减少高频调用时的对象分配；
     * 关闭后释放缓存对象
     */
    fun realTimeMode(realTimeMode: Boolean) {
        this.realTimeMode = realTimeMode
        if (realTimeMode) {
            prepare()
        } else {
            recycle()
        }
    }

    private fun prepare() {
        if (filter == null) {
            filter = PaintFlagsDrawFilter(0, Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        }
        if (paint == null) {
            paint = Paint()
        }
        if (canvas == null) {
            canvas = Canvas()
        }
    }

    private fun recycle() {
        filter = null
        paint = null
        canvas = null
    }

    private fun reuseOrCreateCanvas(): Canvas {
        if (realTimeMode) {
            prepare()
            return canvas!!
        }
        return Canvas()
    }

    private fun reuseOrCreateFilter(): PaintFlagsDrawFilter {
        if (realTimeMode) {
            prepare()
            return filter!!
        }
        return PaintFlagsDrawFilter(0, Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    }

    private fun reuseOrCreatePaint(): Paint {
        if (realTimeMode) {
            prepare()
            return paint!!
        }
        return Paint()
    }

    /**
     * 对 [from] 截图并按 [scale] 缩放，可指定前景/背景填充色
     */
    fun snapshot(from: View, bgColor: Int, fgColor: Int, scale: Float, antiAlias: Boolean): Bitmap {
        val newScale = if (scale > 0) scale else 1f
        val w = (from.width * newScale).toInt()
        val h = (from.height * newScale).toInt()
        val output = Bitmap.createBitmap(if (w <= 0) 1 else w, if (h <= 0) 1 else h, Bitmap.Config.ARGB_8888)
        val canvas = reuseOrCreateCanvas()
        canvas.setBitmap(output)
        canvas.drawFilter = if (antiAlias) reuseOrCreateFilter() else null
        canvas.save()
        canvas.scale(newScale, newScale)
        if (bgColor != 0) {
            canvas.drawColor(bgColor)
        }
        from.draw(canvas)
        if (fgColor != 0) {
            canvas.drawColor(fgColor)
        }
        canvas.restore()
        return output
    }

    /**
     * 从 [bitmap] 中按 [from] 与 [into] 两个 View 的屏幕坐标关系裁剪出对应区域，
     * 常用于「共享元素」过渡动画中截取局部图像
     */
    fun clip(bitmap: Bitmap, from: View, into: ImageView, fitXY: Boolean, antiAlias: Boolean): Bitmap {
        val lf = IntArray(2)
        from.getLocationOnScreen(lf)
        val lt = IntArray(2)
        into.getLocationOnScreen(lt)
        val bw = bitmap.width
        val bh = bitmap.height
        val sx = bw.toFloat() / from.width.toFloat()
        val sh = bh.toFloat() / from.height.toFloat()
        val rf = Rect(
            ((lt[0] - lf[0]) * sx).toInt(),
            ((lt[1] - lf[1]) * sh).toInt(),
            ((lt[0] - lf[0]) * sx + into.width * sx).toInt(),
            ((lt[1] - lf[1]) * sh + into.height * sh).toInt()
        )
        val rt = Rect(0, 0, into.width, into.height)
        if (!fitXY) {
            val s = max(
                into.width.toFloat() / rf.width().toFloat(),
                into.height.toFloat() / rf.height().toFloat()
            )
            if (s > 1) {
                rt.right = rf.width()
                rt.bottom = rf.height()
            }
        }
        val output = Bitmap.createBitmap(rt.width(), rt.height(), Bitmap.Config.ARGB_8888)
        val canvas = reuseOrCreateCanvas()
        canvas.setBitmap(output)
        canvas.drawFilter = if (antiAlias) reuseOrCreateFilter() else null
        val paint = if (antiAlias) {
            reuseOrCreatePaint().apply {
                setXfermode(null)
                isAntiAlias = true
            }
        } else {
            null
        }
        canvas.drawBitmap(bitmap, rf, rt, paint)
        return output
    }

    /**
     * 按比例缩放（保持宽高比一致的缩放因子），默认开启抗锯齿
     */
    fun scaleBitmap(bitmap: Bitmap, scale: Float, antiAlias: Boolean = true): Bitmap {
        val ow = (bitmap.width * scale).toInt()
        val oh = (bitmap.height * scale).toInt()
        return scaleBitmap(bitmap, ow, oh, antiAlias)
    }

    /**
     * 缩放到指定宽高，默认开启抗锯齿。
     * 用 Kotlin 默认参数合并了原 Java 里 4 个重载方法（2 组 x 2 个 antiAlias 重载）
     */
    fun scaleBitmap(bitmap: Bitmap, w: Int, h: Int, antiAlias: Boolean = true): Bitmap {
        val newConfig = when (bitmap.config) {
            Bitmap.Config.RGB_565 -> Bitmap.Config.RGB_565
            Bitmap.Config.ALPHA_8 -> Bitmap.Config.ALPHA_8
            else -> Bitmap.Config.ARGB_8888
        }
        val output = Bitmap.createBitmap(w, h, newConfig)
        val canvas = reuseOrCreateCanvas()
        canvas.setBitmap(output)
        canvas.drawFilter = if (antiAlias) reuseOrCreateFilter() else null
        val paint = if (antiAlias) {
            reuseOrCreatePaint().apply {
                setXfermode(null)
                isAntiAlias = true
            }
        } else {
            null
        }
        canvas.drawBitmap(
            bitmap,
            Rect(0, 0, bitmap.width, bitmap.height),
            Rect(0, 0, w, h),
            paint
        )
        return output
    }
}