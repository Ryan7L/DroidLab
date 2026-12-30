package per.goweii.wanandroid.core.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import androidx.core.graphics.createBitmap
import coil3.size.Size
import coil3.transform.Transformation
import per.goweii.wanandroid.app.runtime.AppManager
import kotlin.math.min

/**
 * Coil 3 超大图等比缩放到屏幕分辨率以内（避免大图绘制超纹理上限，并保证输出软件位图以供长按保存/识码）。
 */
class CoilScaleDownTransformation(
    private val maxWidth: Int = AppManager.app.resources.displayMetrics.widthPixels,
    private val maxHeight: Int = AppManager.app.resources.displayMetrics.heightPixels,
) : Transformation() {

    override val cacheKey: String = "${CoilScaleDownTransformation::class.java.name}-${maxWidth}x$maxHeight"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val softwareInput = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            input
        }
        if (maxWidth <= 0 || maxHeight <= 0) return softwareInput
        if (softwareInput.width <= maxWidth && softwareInput.height <= maxHeight) {
            return softwareInput
        }
        val sx = maxWidth.toFloat() / softwareInput.width.toFloat()
        val sy = maxHeight.toFloat() / softwareInput.height.toFloat()
        val scale = min(sx, sy)
        val sw = (softwareInput.width * scale).toInt().coerceAtLeast(1)
        val sh = (softwareInput.height * scale).toInt().coerceAtLeast(1)
        val config = softwareInput.config ?: Bitmap.Config.ARGB_8888
        val safeConfig = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && config == Bitmap.Config.HARDWARE) {
            Bitmap.Config.ARGB_8888
        } else {
            config
        }
        val output = createBitmap(sw, sh, safeConfig)
        Canvas(output).drawBitmap(
            softwareInput,
            Rect(0, 0, softwareInput.width, softwareInput.height),
            Rect(0, 0, sw, sh),
            null,
        )
        if (softwareInput !== input) {
            softwareInput.recycle()
        }
        return output
    }

    override fun equals(other: Any?): Boolean =
        other is CoilScaleDownTransformation && other.maxWidth == maxWidth && other.maxHeight == maxHeight

    override fun hashCode(): Int = 31 * maxWidth + maxHeight
}
