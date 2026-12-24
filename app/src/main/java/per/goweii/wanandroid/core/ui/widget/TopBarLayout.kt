package per.goweii.wanandroid.core.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import com.hjq.bar.TitleBar
import per.goweii.wanandroid.ext.applySystemBarsPadding
import per.goweii.wanandroid.R

/**
 * 项目内复用的普通 FrameLayout。以设置页为例，屏幕顶部从上到下分为两行：
 *
 *     时间、信号、电量       ← 系统绘制，这里只在背后画背景
 *     返回箭头    设置       ← 应用绘制，仍然高 44dp
 *
 * BaseActivity 开启边到边后，应用可以画到系统图标背后。Android 通过 WindowInsets
 * 告知顶部需要避开的高度，[applySystemBarsPadding] 把它加到本容器的 paddingTop。
 * 这样背景能铺到屏幕顶端，按钮也不会被时间或刘海挡住。若直接把这段 padding 加到
 * 高度固定的 TitleBar 上，就会挤占原来 44dp 的内容空间。
 *
 * 这一层还让搜索框、地址栏和 Tab 可以沿用自己的布局。首页二楼动画移动整个容器，
 * 详情页折叠也取容器总高度。子控件不用再加状态栏高度，左右和底部由页面负责。
 */
class TopBarLayout(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    private val navigateBack: Boolean

    init {
        val array = context.obtainStyledAttributes(attrs, R.styleable.TopBarLayout)
        navigateBack = array.getBoolean(R.styleable.TopBarLayout_navigateBack, false)
        array.recycle()
        applySystemBarsPadding(top = true)
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        // 只有普通标题栏需要统一标题宽度和返回事件。自定义布局自行处理点击。
        val bar = getChildAt(0) as? TitleBar ?: return
        bar.titleView.maxWidth = resources.getDimensionPixelSize(R.dimen.action_bar_title_max_width)
        if (navigateBack) {
            bar.leftView.contentDescription = context.getString(R.string.reader_nav_back)
            bar.leftView.setOnClickListener {
                findViewTreeOnBackPressedDispatcherOwner()?.onBackPressedDispatcher?.onBackPressed()
            }
        }
    }
}
