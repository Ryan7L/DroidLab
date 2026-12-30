package per.goweii.wanandroid.ui.motion

import android.graphics.Paint
import android.view.View
import android.widget.TextView
import androidx.core.graphics.ColorUtils

/** 两个等宽标签。位移保持与内容同步，形变只作用在滑块，避免影响点击范围。 */
class SegmentMotion(
    private val indicator: View,
    private val first: TextView,
    private val second: TextView,
) {
    private val colors = first.textColors
    private val normal = colors.defaultColor
    private val selected = colors.getColorForState(intArrayOf(android.R.attr.state_selected), normal)
    private val stroke = first.resources.displayMetrics.density * 0.4f

    fun render(value: Float) {
        val p = value.coerceIn(0f, 1f)
        val direction = if (indicator.layoutDirection == View.LAYOUT_DIRECTION_RTL) -1 else 1
        val stretch = (4f * value * (1f - value)).coerceIn(-0.2f, 1f)
        indicator.translationX = direction * indicator.width * p
        indicator.scaleX = 1f + 0.06f * stretch
        indicator.scaleY = 1f - 0.03f * stretch
        first.isSelected = p < 0.5f
        second.isSelected = p >= 0.5f
        style(first, 1f - p)
        style(second, p)
    }

    private fun style(label: TextView, weight: Float) {
        // 用描边渐变字重，避免逐帧重建 Typeface 和重排文字。
        label.paint.style = if (weight == 0f) Paint.Style.FILL else Paint.Style.FILL_AND_STROKE
        label.paint.strokeWidth = stroke * weight
        if (weight == 0f || weight == 1f) {
            label.setTextColor(colors)
        } else {
            label.setTextColor(ColorUtils.blendARGB(normal, selected, weight))
        }
        label.invalidate()
    }
}
