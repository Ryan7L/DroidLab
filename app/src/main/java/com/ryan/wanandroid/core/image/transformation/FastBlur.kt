package com.ryan.wanandroid.core.utils

import android.graphics.Bitmap
import com.ryan.wanandroid.core.utils.FastBlur.get
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 毛玻璃处理（Stack Blur 算法）
 *
 * 用 Kotlin `object` 单例替代 Java 里手写的双重检查锁定（DCL），
 * `object` 本身就由 JVM 保证线程安全且只初始化一次，等价效果但代码更少。
 * 保留 [get] 方法是为了兼容原有调用方式 `FastBlur.get().process(...)`，无需改动调用处代码。
 */
object FastBlur {

    /** 兼容原 API：`FastBlur.get()` 直接返回单例自身 */
    @JvmStatic
    fun get(): FastBlur = this

    /**
     * 模糊处理，采用 FastBlur 算法：缩小 --> 模糊 --> （可选）还原尺寸
     *
     * @param originalBitmap  原图（Kotlin 非空类型，天然替代原来的 Objects.requireNonNull 校验）
     * @param radius          模糊半径
     * @param scale           缩放因子（<=0 时按 1 处理）
     * @param keepSize        模糊后是否还原为原始尺寸
     * @param recycleOriginal 处理完成后是否回收原图
     * @return 模糊后的 Bitmap
     */
    @JvmStatic
    fun process(
        originalBitmap: Bitmap,
        radius: Float,
        scale: Float,
        keepSize: Boolean,
        recycleOriginal: Boolean
    ): Bitmap {
        val newRadius = if (radius < 0) 0 else radius.toInt()
        val newScale = if (scale <= 0) 1f else scale

        if (newRadius == 0) {
            if (newScale == 1f) {
                return originalBitmap
            }
            val scaleBitmap = BitmapProcessor.scaleBitmap(originalBitmap, newScale)
            if (recycleOriginal) {
                originalBitmap.recycle()
            }
            return scaleBitmap
        }

        if (newScale == 1f) {
            val output = blur(originalBitmap, newRadius)
            if (recycleOriginal) {
                originalBitmap.recycle()
            }
            return output
        }

        val width = originalBitmap.width
        val height = originalBitmap.height
        val input = BitmapProcessor.scaleBitmap(originalBitmap, newScale)
        if (recycleOriginal) {
            originalBitmap.recycle()
        }
        val output = blur(input, newRadius)
        input.recycle()
        if (!keepSize) {
            return output
        }
        val outputScaled = BitmapProcessor.scaleBitmap(output, width, height)
        output.recycle()
        return outputScaled
    }

    /**
     * 原 Java 版本里 recycle() 通过把单例置空来"重建"，
     * 但 Kotlin object 不可被置空替换，这里保留方法签名做兼容但设为空实现。
     * 如果确实需要释放内部缓存，请调用 [BitmapProcessor.realTimeMode] 传 false。
     */
    @JvmStatic
    fun recycle() {
        // no-op：Kotlin object 单例的生命周期跟随进程，不支持重新创建
    }

    /**
     * 直接对原图做模糊（Stack Blur 核心算法，逐行/逐列做两次一维盒式模糊叠加实现近似高斯模糊）
     *
     * 注：这是性能敏感的像素级算法，变量命名与原 Java 版本保持一致，
     * 便于对照原实现，未做语义级重构。
     */
    private fun blur(originalBitmap: Bitmap, radius: Int): Bitmap {
        if (radius <= 0) {
            return originalBitmap
        }

        val bitmap = originalBitmap.copy(Bitmap.Config.ARGB_8888, true)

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
        for (idx in 0 until 256 * divsum) {
            dv[idx] = idx / divsum
        }

        yw = 0
        yi = 0

        val stack = Array(div) { IntArray(3) }
        var stackpointer: Int
        var stackstart: Int
        lateinit var sir: IntArray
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
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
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
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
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
                // 保留 alpha 通道：( 0xff000000 and pix[yi] )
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
}