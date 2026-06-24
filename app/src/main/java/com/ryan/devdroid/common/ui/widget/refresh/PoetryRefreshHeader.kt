package com.ryan.devdroid.common.ui.widget.refresh

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.utils.utils.display.DisplayInfoUtils
import com.scwang.smart.drawable.ProgressDrawable
import com.scwang.smart.refresh.classics.ArrowDrawable
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.simple.SimpleComponent

/**
 * 诗词刷新 Header
 *
 * 自定义 SmartRefreshLayout 的下拉刷新头部，在刷新各阶段展示随机诗词文案。
 * 继承 SimpleComponent 并实现 RefreshHeader 接口，接入 SmartRefreshLayout 的状态回调体系。
 *
 * 状态流转：
 * None → PullDownToRefresh → ReleaseToRefresh → RefreshReleased → Refreshing → RefreshFinish
 */
class PoetryRefreshHeader @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SimpleComponent(context, attrs, 0), RefreshHeader {

    /** 显示箭头/进度/成功/失败图标的 ImageView */
    private val imageView: ImageView

    /** 显示诗词或状态文案的 TextView */
    private val textView: TextView

    /** 当前使用的颜色，默认取主题中的次要文字颜色 */
    private var color: Int = ResUtils.getThemeColor(context, R.attr.colorTextSecond)

    /** 下拉/释放阶段显示的箭头图标，支持旋转动画 */
    private val arrowDrawable: ArrowDrawable

    /** 正在刷新阶段显示的旋转进度图标 */
    private val progressDrawable: ProgressDrawable

    /** 刷新成功后显示的图标 */
    private val successDrawable: Drawable?

    /** 刷新失败后显示的图标 */
    private val failureDrawable: Drawable?

    /** 记录当前的刷新状态，用于 restoreToCurrState() 恢复视图 */
    private var curState: RefreshState = RefreshState.None

    companion object {
        init {
            // 类加载时预先拉取一条诗词，保证第一次下拉时就有内容可展示
            ShiciRefreshHolder.instance().refresh()
        }
    }

    init {
        // 设置上下内边距，让 Header 有足够的视觉高度
        val padding = DisplayInfoUtils.getInstance().dp2px(20f).toInt()
        setPadding(0, padding, 0, padding)

        // 加载 Header 布局
        View.inflate(context, R.layout.layout_shici_refresh_header, this)
        imageView = findViewById(R.id.iv_shici_refresh_header_state)
        textView = findViewById(R.id.tv_shici_refresh_header_content)

        // 清除 ImageView 动画的插值器，避免系统默认插值器影响旋转效果
        imageView.animate().setInterpolator(null)
        textView.setTextColor(color)

        // 初始化各状态图标并统一设置颜色
        arrowDrawable = ArrowDrawable().apply { setColor(color) }
        progressDrawable = ProgressDrawable().apply { setColor(color) }
        successDrawable = ResUtils.getDrawable(R.drawable.ic_success)?.apply { setTint(color) }
        failureDrawable = ResUtils.getDrawable(R.drawable.ic_failure)?.apply { setTint(color) }

        // 同步设置所有子元素颜色
        setColor(color)

        // 整体半透明，视觉上更柔和
        alpha = 0.4f
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        // View 从窗口移除时停止所有动画，防止内存泄漏和无效绘制
        imageView.animate().cancel()
        progressDrawable.stop()
    }

    /**
     * 优先使用缓存的诗词文案，若为空则降级为本地字符串资源
     *
     * @param fallbackResId 诗词为空时的兜底字符串资源 id
     */
    private fun getPoetryOrDefault(@StringRes fallbackResId: Int): String {
        return ShiciRefreshHolder.instance().get()
            .takeIf { !it.isNullOrEmpty() }
            ?: textView.context.getString(fallbackResId)
    }

    /**
     * 更新整个 Header 的颜色，包括文字、图标、箭头、进度条等所有子元素
     *
     * @param color 目标颜色值
     */
    fun setColor(@ColorInt color: Int) {
        this.color = color
        textView.setTextColor(color)
        imageView.setColorFilter(color)
        arrowDrawable.setColor(color)
        progressDrawable.setColor(color)
        successDrawable?.setTint(color)
        failureDrawable?.setTint(color)
    }

    /**
     * 隐藏图标并设置自定义文案，用于外部需要临时展示特殊文字的场景
     *
     * @param text 要显示的文字，传 null 则清空
     */
    fun setTextAndHideIcon(text: String?) {
        progressDrawable.stop()
        imageView.setImageResource(android.R.color.transparent)
        textView.text = text
    }

    /**
     * 将视图恢复到当前记录的状态
     * 适用于外部修改了视图内容后需要还原的场景，例如调用了 setTextAndHideIcon 之后
     */
    fun restoreToCurrState() {
        updateByState(curState)
    }

    /**
     * 刷新结束时的回调（SmartRefreshLayout 接口）
     *
     * 根据刷新结果展示成功或失败的图标和文案，并在结束后预加载下一条诗词。
     *
     * @param layout  当前的 RefreshLayout
     * @param success true 表示刷新成功，false 表示刷新失败
     * @return Header 收起动画延迟的时长（毫秒），这里给 500ms 让用户看清结果
     */
    override fun onFinish(layout: RefreshLayout, success: Boolean): Int {
        if (success) {
            imageView.setImageDrawable(successDrawable)
            textView.text = getPoetryOrDefault(R.string.refresh_completed)
        } else {
            imageView.setImageDrawable(failureDrawable)
            textView.text = getPoetryOrDefault(R.string.refresh_failed)
        }
        // 刷新结束后立即拉取下一条诗词，供下次下拉时使用
        ShiciRefreshHolder.instance().refresh()
        return 500
    }

    /**
     * 刷新状态变更回调（SmartRefreshLayout 接口）
     *
     * SmartRefreshLayout 在每次状态流转时都会触发此方法。
     *
     * @param refreshLayout 当前的 RefreshLayout
     * @param oldState      变更前的状态
     * @param newState      变更后的状态
     */
    override fun onStateChanged(
        refreshLayout: RefreshLayout,
        oldState: RefreshState,
        newState: RefreshState
    ) {
        curState = newState
        // 调用父类处理基础状态逻辑
        super.onStateChanged(refreshLayout, oldState, newState)
        updateByState(newState)
    }

    /**
     * 根据刷新状态更新 Header 的图标和文案
     *
     * @param newState 要渲染的目标状态
     */
    private fun updateByState(newState: RefreshState) {
        when (newState) {
            RefreshState.None -> {
                // 初始状态：停止所有动画，清空图标和文案
                imageView.animate().cancel()
                imageView.rotation = 0f
                progressDrawable.stop()
                imageView.setImageResource(android.R.color.transparent)
                textView.text = ""
            }
            RefreshState.PullDownToRefresh -> {
                // 下拉中：显示箭头朝下，展示诗词文案
                textView.text = getPoetryOrDefault(R.string.pull_down_to_refresh)
                imageView.animate().rotation(0f)
                imageView.setImageDrawable(arrowDrawable)
            }
            RefreshState.ReleaseToRefresh -> {
                // 已达触发距离：箭头旋转 180° 朝上，提示可以松手
                textView.text = getPoetryOrDefault(R.string.release_to_refresh)
                imageView.animate().rotation(180f)
                imageView.setImageDrawable(arrowDrawable)
            }
            RefreshState.RefreshReleased -> {
                // 已松手，开始刷新：切换为旋转进度图标
                textView.text = getPoetryOrDefault(R.string.refreshing)
                imageView.animate().cancel()
                imageView.rotation = 0f
                imageView.setImageDrawable(progressDrawable)
                progressDrawable.start()
            }
            RefreshState.Refreshing -> {
                // 刷新进行中：视图已在 RefreshReleased 阶段设置好，此处无需处理
            }
            RefreshState.RefreshFinish -> {
                // 刷新即将结束：停止进度动画（成功/失败图标由 onFinish 设置）
                imageView.animate().cancel()
                imageView.rotation = 0f
                progressDrawable.stop()
            }
            else -> Unit
        }
    }
}