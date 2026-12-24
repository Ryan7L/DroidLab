package per.goweii.wanandroid.core.util

import android.graphics.Bitmap
import java.util.Objects
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 毛玻璃处理（原 `FastBlur.java` 的 Kotlin 化）：缩小 → 模糊，采用 FastBlur 栈模糊算法。
 */
class FastBlur private constructor() {

    /**
     * 模糊。
     *
     * @param originalBitmap  原图
     * @param radius          模糊半径
     * @param scale           缩放因子（>=1）
     * @param keepSize        是否保持原尺寸
     * @param recycleOriginal 是否回收原图
     * @return 模糊 Bitmap
     */
    fun process(
        originalBitmap: Bitmap,
        radius: Float,
        scale: Float,
        keepSize: Boolean,
        recycleOriginal: Boolean,
    ): Bitmap {
        Objects.requireNonNull(originalBitmap, "待模糊Bitmap不能为空")
        val newRadius = if (radius < 0) 0 else radius.toInt()
        val newScale = if (scale <= 0) 1f else scale
        if (newRadius == 0) {
            if (newScale == 1f) return originalBitmap
            val scaleBitmap = BitmapProcessor.get().scaleBitmap(originalBitmap, newScale)
            if (recycleOriginal) originalBitmap.recycle()
            return scaleBitmap
        }
        if (newScale == 1f) {
            val output = blur(originalBitmap, newRadius)
            if (recycleOriginal) originalBitmap.recycle()
            return output
        }
        val width = originalBitmap.width
        val height = originalBitmap.height
        val input = BitmapProcessor.get().scaleBitmap(originalBitmap, newScale)
        if (recycleOriginal) originalBitmap.recycle()
        val output = blur(input, newRadius)
        input.recycle()
        if (!keepSize) return output
        val outputScaled = BitmapProcessor.get().scaleBitmap(output, width, height)
        output.recycle()
        return outputScaled
    }

    fun recycle() {
        INSTANCE = null
    }

    /** 直接模糊原图（栈模糊算法，忠实保留原实现）。 */
    private fun blur(originalBitmap: Bitmap, radius: Int): Bitmap {
        if (radius <= 0) return originalBitmap

        val bitmap = originalBitmap.copy(Bitmap.Config.ARGB_8888, true)!!

        val w = bitmap.width
        val h = bitmap.height

        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = radius + radius + 1

        val r = IntArray(wh)
        val g = IntArray(wh)
        val b = IntArray(wh)
        var rsum: Int
        var gsum: Int
        var bsum: Int
        var x: Int
        var y: Int
        var i: Int
        var p: Int
        var yp: Int
        var yi: Int
        var yw: Int
        val vmin = IntArray(max(w, h))

        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        for (k in 0 until 256 * divsum) {
            dv[k] = k / divsum
        }

        yw = 0
        yi = 0

        val stack = Array(div) { IntArray(3) }
        var stackpointer: Int
        var stackstart: Int
        var sir: IntArray
        var rbs: Int
        val r1 = radius + 1
        var routsum: Int
        var goutsum: Int
        var boutsum: Int
        var rinsum: Int
        var ginsum: Int
        var binsum: Int

        y = 0
        while (y < h) {
            rinsum = 0; ginsum = 0; binsum = 0; routsum = 0; goutsum = 0; boutsum = 0; rsum = 0; gsum = 0; bsum = 0
            i = -radius
            while (i <= radius) {
                p = pix[yi + min(wm, max(i, 0))]
                sir = stack[i + radius]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = (p and 0x0000ff)
                rbs = r1 - abs(i)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
                i++
            }
            stackpointer = radius

            x = 0
            while (x < w) {
                r[yi] = dv[rsum]
                g[yi] = dv[gsum]
                b[yi] = dv[bsum]

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                stackstart = stackpointer - radius + div
                sir = stack[stackstart % div]

                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (y == 0) {
                    vmin[x] = min(x + radius + 1, wm)
                }
                p = pix[yw + vmin[x]]

                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = (p and 0x0000ff)

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]

                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]

                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]

                yi++
                x++
            }
            yw += w
            y++
        }

        x = 0
        while (x < w) {
            rinsum = 0; ginsum = 0; binsum = 0; routsum = 0; goutsum = 0; boutsum = 0; rsum = 0; gsum = 0; bsum = 0
            yp = -radius * w
            i = -radius
            while (i <= radius) {
                yi = max(0, yp) + x

                sir = stack[i + radius]

                sir[0] = r[yi]
                sir[1] = g[yi]
                sir[2] = b[yi]

                rbs = r1 - abs(i)

                rsum += r[yi] * rbs
                gsum += g[yi] * rbs
                bsum += b[yi] * rbs

                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }

                if (i < hm) {
                    yp += w
                }
                i++
            }
            yi = x
            stackpointer = radius
            y = 0
            while (y < h) {
                // 保留 alpha 通道：( 0xff000000 & pix[yi] )
                pix[yi] = (0xff000000.toInt() and pix[yi]) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                stackstart = stackpointer - radius + div
                sir = stack[stackstart % div]

                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (x == 0) {
                    vmin[y] = min(y + r1, hm) * w
                }
                p = x + vmin[y]

                sir[0] = r[p]
                sir[1] = g[p]
                sir[2] = b[p]

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer]

                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]

                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]

                yi += w
                y++
            }
            x++
        }

        bitmap.setPixels(pix, 0, w, 0, 0, w, h)

        return bitmap
    }

    companion object {
        private var INSTANCE: FastBlur? = null

        @JvmStatic
        fun get(): FastBlur {
            if (INSTANCE == null) {
                synchronized(FastBlur::class.java) {
                    if (INSTANCE == null) INSTANCE = FastBlur()
                }
            }
            return INSTANCE!!
        }
    }
}
