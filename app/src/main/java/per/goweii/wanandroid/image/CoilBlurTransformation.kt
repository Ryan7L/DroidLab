package per.goweii.wanandroid.image

import android.graphics.Bitmap
import android.os.Build
import coil3.size.Size
import coil3.transform.Transformation
import per.goweii.wanandroid.core.util.FastBlur
import kotlin.math.min

/**
 * Coil 3 高斯模糊变换（视觉参数与旧 Glide `BlurTransformation` 100% 对齐，并自动兼容软件位图防止 HARDWARE 崩溃）。
 */
class CoilBlurTransformation(
    private val percent: Float = DEFAULT_PERCENT,
) : Transformation() {

    override val cacheKey: String = "${CoilBlurTransformation::class.java.name}-$percent"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        if (percent <= 0f) return input
        val softwareInput = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            input
        }
        var radius = min(softwareInput.width, softwareInput.height) * percent
        var scale = 1f
        if (radius > 25f) {
            scale /= (radius / 25f)
            radius = 25f
        }
        val blurred = FastBlur.get().process(softwareInput, radius, scale, false, false)
        if (softwareInput !== input && blurred !== softwareInput) {
            softwareInput.recycle()
        }
        return blurred ?: input
    }

    override fun equals(other: Any?): Boolean =
        other is CoilBlurTransformation && other.percent == percent

    override fun hashCode(): Int = percent.hashCode()

    companion object {
        private const val DEFAULT_PERCENT = 0.1f
    }
}
