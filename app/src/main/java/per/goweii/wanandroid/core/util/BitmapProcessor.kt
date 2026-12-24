package per.goweii.wanandroid.core.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PaintFlagsDrawFilter
import android.graphics.Rect
import android.view.View
import android.widget.ImageView

/**
 * 位图快照/裁剪/缩放处理器（原 `BitmapProcessor.java` 的 Kotlin 化，包内可见）。
 */
internal class BitmapProcessor private constructor() {

    private var realTimeMode = false
    private var filter: PaintFlagsDrawFilter? = null
    private var paint: Paint? = null
    private var canvas: Canvas? = null

    fun realTimeMode(realTimeMode: Boolean) {
        this.realTimeMode = realTimeMode
        if (realTimeMode) prepare() else recycle()
    }

    private fun prepare() {
        if (filter == null) {
            filter = PaintFlagsDrawFilter(0, Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        }
        if (paint == null) paint = Paint()
        if (canvas == null) canvas = Canvas()
    }

    private fun recycle() {
        filter = null
        paint = null
        canvas = null
    }

    private fun reuseOrCreateCanvas(): Canvas =
        if (realTimeMode) {
            prepare()
            canvas!!
        } else {
            Canvas()
        }

    private fun reuseOrCreateFilter(): PaintFlagsDrawFilter =
        if (realTimeMode) {
            prepare()
            filter!!
        } else {
            PaintFlagsDrawFilter(0, Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        }

    private fun reuseOrCreatePaint(): Paint =
        if (realTimeMode) {
            prepare()
            paint!!
        } else {
            Paint()
        }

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
        if (bgColor != 0) canvas.drawColor(bgColor)
        from.draw(canvas)
        if (fgColor != 0) canvas.drawColor(fgColor)
        canvas.restore()
        return output
    }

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
            ((lt[1] - lf[1]) * sh + into.height * sh).toInt(),
        )
        val rt = Rect(0, 0, into.width, into.height)
        if (!fitXY) {
            val s = maxOf(
                into.width.toFloat() / rf.width().toFloat(),
                into.height.toFloat() / rf.height().toFloat(),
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
        var paint: Paint? = null
        if (antiAlias) {
            paint = reuseOrCreatePaint()
            paint.setXfermode(null)
            paint.isAntiAlias = true
        }
        canvas.drawBitmap(bitmap, rf, rt, paint)
        return output
    }

    fun scaleBitmap(bitmap: Bitmap, scale: Float): Bitmap = scaleBitmap(bitmap, scale, true)

    fun scaleBitmap(bitmap: Bitmap, scale: Float, antiAlias: Boolean): Bitmap {
        val ow = (bitmap.width * scale).toInt()
        val oh = (bitmap.height * scale).toInt()
        return scaleBitmap(bitmap, ow, oh, antiAlias)
    }

    fun scaleBitmap(bitmap: Bitmap, w: Int, h: Int): Bitmap = scaleBitmap(bitmap, w, h, true)

    fun scaleBitmap(bitmap: Bitmap, w: Int, h: Int, antiAlias: Boolean): Bitmap {
        val newConfig = when (bitmap.config) {
            Bitmap.Config.RGB_565 -> Bitmap.Config.RGB_565
            Bitmap.Config.ALPHA_8 -> Bitmap.Config.ALPHA_8
            else -> Bitmap.Config.ARGB_8888
        }
        val output = Bitmap.createBitmap(w, h, newConfig)
        val canvas = reuseOrCreateCanvas()
        canvas.setBitmap(output)
        canvas.drawFilter = if (antiAlias) reuseOrCreateFilter() else null
        var paint: Paint? = null
        if (antiAlias) {
            paint = reuseOrCreatePaint()
            paint.setXfermode(null)
            paint.isAntiAlias = true
        }
        canvas.drawBitmap(bitmap, Rect(0, 0, bitmap.width, bitmap.height), Rect(0, 0, w, h), paint)
        return output
    }

    companion object {
        private var INSTANCE: BitmapProcessor? = null

        @JvmStatic
        fun get(): BitmapProcessor {
            if (INSTANCE == null) {
                synchronized(BitmapProcessor::class.java) {
                    if (INSTANCE == null) INSTANCE = BitmapProcessor()
                }
            }
            return INSTANCE!!
        }
    }
}
