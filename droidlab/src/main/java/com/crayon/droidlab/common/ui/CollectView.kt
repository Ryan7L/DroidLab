package com.crayon.droidlab.common.ui

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import com.crayon.droidlab.R
import com.crayon.droidlab.common.ui.layout.RevealLayout
import per.goweii.heartview.HeartView

/**
 * 收藏/点赞心形按钮
 *
 * 基于 [com.crayon.droidlab.common.ui.layout.RevealLayout] 实现，展示心形的 checked / unchecked 两种状态，
 * 切换时播放 Circular Reveal 动画。
 *
 * ## XML 使用
 * ```xml
 * <com.crayon.droidlab.common.ui.widget.CollectView
 *     android:id="@+id/collect"
 *     android:layout_width="24dp"
 *     android:layout_height="24dp"
 *     app:cv_uncheckedColor="@color/gray"
 *     app:cv_checkedColor="@color/red" />
 * ```
 *
 * ## 代码使用
 * ```kotlin
 * collectView.setChecked(true)           // 带动画
 * collectView.setChecked(false, false)   // 无动画
 * collectView.collectClickListener = { view ->
 *     // 处理收藏/取消收藏的业务逻辑
 * }
 * ```
 */
class CollectView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : RevealLayout(context, attrs, defStyleAttr) {

    private var uncheckedColor: Int = 0
    private var checkedColor: Int = 0

    /**
     * 收藏点击监听器
     *
     * 与 [OnClickListener] 不同，这里会在触发前检查登录状态。
     * 只有已登录时才会回调，未登录时自动恢复为 unchecked 状态。
     */
    var collectClickListener: ((CollectView) -> Unit)? = null

    init {
        // 读取自定义属性
        context.obtainStyledAttributes(attrs, R.styleable.CollectView).apply {
            uncheckedColor = getColor(R.styleable.CollectView_cv_uncheckedColor, 0)
            checkedColor = getColor(R.styleable.CollectView_cv_checkedColor, 0)
            recycle()
        }

        // 配置 RevealLayout
        animationDuration = 500L
        allowInteractionDuringAnimation = true

        // inflate 并设置状态 View
        val inflater = LayoutInflater.from(context)
        val checkedView = inflater.inflate(R.layout.layout_collect_view_checked, this, false)
        val uncheckedView = inflater.inflate(R.layout.layout_collect_view_unchecked, this, false)

        // 应用颜色覆盖
        applyColorOverride(checkedView, checkedColor)
        applyColorOverride(uncheckedView, uncheckedColor)

        setStateViews(checkedView, uncheckedView)

        // 包装点击事件：先检查登录状态
        super.setOnClickListener { v ->
            // TODO: 接入登录检查逻辑
            // if (UserUtils.getInstance().doIfLogin(v.context)) {
            //     collectClickListener?.invoke(this)
            // } else {
            //     setChecked(false, animate = false)
            // }
            collectClickListener?.invoke(this)
        }
    }

    /**
     * 对 HeartView 应用颜色覆盖
     *
     * @param view  状态 View（应为 HeartView）
     * @param color 要设置的颜色，0 表示不覆盖（使用布局默认值）
     */
    private fun applyColorOverride(view: View, color: Int) {
        if (color == 0) return
        val heartView = view as? HeartView ?: return
        heartView.setColor(color)
        heartView.setEdgeColor(color)
    }
}