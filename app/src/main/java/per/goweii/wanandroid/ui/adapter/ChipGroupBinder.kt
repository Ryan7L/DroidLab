package per.goweii.wanandroid.ui.adapter

import android.view.LayoutInflater
import android.widget.TextView
import androidx.annotation.LayoutRes
import com.google.android.flexbox.FlexboxLayout
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor

/**
 * 知识体系与导航卡片共享的流式标签绑定器（由各自 Adapter 持有实例，避免全局缓存 View 造成跨 Context 泄漏）。
 */
class ChipGroupBinder(
    @LayoutRes private val chipLayoutRes: Int = R.layout.item_knowledge_child,
    private val maxPoolSize: Int = DEFAULT_MAX_POOL_SIZE,
) {
    private val chipPool = ArrayDeque<TextView>()

    fun <T> bind(
        flexbox: FlexboxLayout,
        items: List<T>,
        labelOf: (T) -> CharSequence,
        isFeatured: (index: Int, item: T) -> Boolean,
        onClick: (index: Int, item: T) -> Unit,
    ) {
        recycle(flexbox)
        if (items.isEmpty()) return

        val inflater = LayoutInflater.from(flexbox.context)
        items.forEachIndexed { index, item ->
            val chip = obtainChip(inflater, flexbox)
            chip.text = labelOf(item)
            applyStyle(chip, featured = isFeatured(index, item))
            chip.setOnClickListener { onClick(index, item) }
            flexbox.addView(chip)
        }
    }

    fun recycle(flexbox: FlexboxLayout) {
        for (i in 0 until flexbox.childCount) {
            val child = flexbox.getChildAt(i) as? TextView ?: continue
            child.setOnClickListener(null)
            child.text = null
            child.isPressed = false
            child.jumpDrawablesToCurrentState()
            if (chipPool.size < maxPoolSize) {
                chipPool.addLast(child)
            }
        }
        flexbox.removeAllViews()
    }

    private fun obtainChip(inflater: LayoutInflater, parent: FlexboxLayout): TextView =
        chipPool.removeFirstOrNull()
            ?: (inflater.inflate(chipLayoutRes, parent, false) as TextView)

    private fun applyStyle(chip: TextView, featured: Boolean) {
        chip.setBackgroundResource(
            if (featured) R.drawable.bg_navigation_chip_featured else R.drawable.bg_navigation_chip,
        )
        chip.setTextColor(
            chip.themeColor(
                if (featured) {
                    com.google.android.material.R.attr.colorOnPrimaryContainer
                } else {
                    com.google.android.material.R.attr.colorOnSurface
                },
            ),
        )
    }

    private companion object {
        const val DEFAULT_MAX_POOL_SIZE = 64
    }
}
