package per.goweii.wanandroid.ui.motion

import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.google.android.material.R
import per.goweii.wanandroid.core.theme.themeColor

/** 保留 XML 圆角和内边距。分页直接传入滑动权重，独立筛选项由同一个弹簧接续改向。 */
internal class FilterChipMotion(
    private val chip: TextView,
    private val emphasize: Boolean = false
) {
    private val shape = chip.background.mutate() as GradientDrawable
    private val fill = chip.themeColor(R.attr.colorSurfaceContainerLowest)
    private val activeFill = chip.themeColor(R.attr.colorPrimaryContainer)
    private val label = chip.themeColor(R.attr.colorOnSurfaceVariant)
    private val activeLabel = chip.themeColor(R.attr.colorOnPrimaryContainer)
    private val outline = chip.themeColor(R.attr.colorOutlineVariant)
    private val density = chip.resources.displayMetrics.density
    private val stroke = (density + 0.5f).toInt().coerceAtLeast(1)
    private var weight = 0f
    private var target: Boolean? = null
    private val spring by lazy { UiMotion.progressSpring(weight, ::render) }
    
    fun render(progress: Float) {
        weight = progress.coerceIn(0f, 1f)
        shape.setColor(ColorUtils.blendARGB(fill, activeFill, weight))
        shape.setStroke(stroke, ColorUtils.blendARGB(outline, activeFill, weight))
        chip.setTextColor(ColorUtils.blendARGB(label, activeLabel, weight))
        if (emphasize) {
            // 用描边代替 setTypeface，避免切换时相邻标签左右抖动。
            chip.paint.style = if (weight == 0f) Paint.Style.FILL else Paint.Style.FILL_AND_STROKE
            chip.paint.strokeWidth = density * 0.4f * weight
            chip.invalidate()
        }
    }
    
    fun select(selected: Boolean, animate: Boolean) {
        val first = target == null
        if (!first && selected == target && animate) return
        chip.isSelected = selected
        target = selected
        val end = if (selected) 1f else 0f
        if (first || !animate || !chip.isLaidOut) {
            spring.cancel()
            render(end)
        } else {
            if (!spring.isRunning) spring.setStartValue(weight).setStartVelocity(0f)
            spring.animateToFinalPosition(end)
        }
    }
    
    fun settle() {
        target?.let { select(it, animate = false) }
    }
}
