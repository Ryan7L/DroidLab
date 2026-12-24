package per.goweii.wanandroid.core.util

import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.annotation.FloatRange

/**
 * 颜色线性插值扩展（原 `ColorUtils.changingColor` 的 Kotlin 扩展化；零引用的 alphaColor 已清理）。
 * 按 [fraction] 在接收者颜色与 [colorTo] 之间逐通道插值。
 */
fun Int.changingColor(@ColorInt colorTo: Int, @FloatRange(from = 0.0, to = 1.0) fraction: Float): Int {
    val redStart = Color.red(this)
    val greenStart = Color.green(this)
    val blueStart = Color.blue(this)
    val alphaStart = Color.alpha(this)

    val redEnd = Color.red(colorTo)
    val greenEnd = Color.green(colorTo)
    val blueEnd = Color.blue(colorTo)
    val alphaEnd = Color.alpha(colorTo)

    val red = (redStart + fraction * (redEnd - redStart)).toInt()
    val green = (greenStart + fraction * (greenEnd - greenStart)).toInt()
    val blue = (blueStart + fraction * (blueEnd - blueStart)).toInt()
    val alpha = (alphaStart + fraction * (alphaEnd - alphaStart)).toInt()

    return Color.argb(alpha, red, green, blue)
}
