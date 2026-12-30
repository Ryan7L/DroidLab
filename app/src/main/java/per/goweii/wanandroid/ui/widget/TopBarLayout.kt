package per.goweii.wanandroid.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import per.goweii.wanandroid.core.ext.applySystemBarsPadding

/**
 * 顶部状态栏安全区容器：在开启 Edge-to-Edge 后自动通过 [applySystemBarsPadding] 为顶部栏叠加状态栏与刘海高度，
 * 让顶栏背景自然延伸至屏幕顶端，同时避免按钮与文字被系统栏遮挡。
 */
class TopBarLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    init {
        applySystemBarsPadding(top = true)
    }
}
