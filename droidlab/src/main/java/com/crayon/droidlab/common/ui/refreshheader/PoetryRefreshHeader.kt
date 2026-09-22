package com.crayon.droidlab.common.ui.refreshheader
import android.content.Context
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import com.crayon.droidlab.R
import com.crayon.droidlab.common.ext.dimension.dpInt
import com.crayon.droidlab.common.utils.ResUtil

import com.scwang.smart.drawable.ProgressDrawable
import com.scwang.smart.refresh.classics.ArrowDrawable
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.simple.SimpleComponent

class PoetryRefreshHeader @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SimpleComponent(context, attrs, 0), RefreshHeader {

    private val imageView: ImageView
    private val textView: TextView
    private var color: Int
    private val arrowDrawable: ArrowDrawable
    private val progressDrawable: ProgressDrawable
    private val successDrawable: Drawable
    private val failureDrawable: Drawable

    private var curState: RefreshState = RefreshState.None
    /** 当前下拉轮次缓存的诗词文案，避免同一轮下拉中重复查询缓存池 */
    private var currentPoetry: String? = null

    init {
        val padding = 20.dpInt
        setPadding(0, padding, 0, padding)
        inflate(context, R.layout.layout_poetry_refresh_header, this)
        color = ResUtil.getThemeColor(context, R.attr.appColorTextSecondary)
        imageView = findViewById(R.id.state)
        textView = findViewById(R.id.content)
        imageView.animate().interpolator = null
        textView.setTextColor(color)
        arrowDrawable = ArrowDrawable().apply { setColor(color) }
        progressDrawable = ProgressDrawable().apply { setColor(color) }
        successDrawable = requireNotNull(ResUtil.getDrawable(R.drawable.ic_success,context)).apply { setTint(color) }
        failureDrawable = requireNotNull(ResUtil.getDrawable(R.drawable.ic_failure,context)).apply { setTint(color) }
        setColor(color)
        alpha = 0.4f
    }

    /**
     * 优先展示 PoetryRefreshHolder 缓存池里的诗词文案；
     * 缓存池为空（比如刚启动、还没请求到任何一条）时，回退到对应状态的默认文案。
     *
     * 首次调用时从缓存池取一条并缓存到 [currentPoetry]，同一轮下拉中复用，
     * 避免状态切换时重复查询。下拉结束（[onFinish]）后清空。
     */
    private fun textOrFallback(@StringRes fallbackRes: Int): String {
        val poetry = currentPoetry ?: PoetryRefreshHolder.get().also { currentPoetry = it }
        return poetry ?: textView.context.getString(fallbackRes)
    }
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        imageView.animate().cancel()
        progressDrawable.stop()
    }

    fun setColor(@ColorInt color: Int) {
        this.color = color
        textView.setTextColor(color)
        imageView.setColorFilter(color)
        arrowDrawable.setColor(color)
        progressDrawable.setColor(color)
        successDrawable.setTint(color)
        failureDrawable.setTint(color)
    }

    fun setTextAndHideIcon(text: String?) {
        progressDrawable.stop()
        imageView.setImageResource(R.color.transparent)
        textView.text = text
    }

    fun restoreToCurrState() {
        updateByState(curState)
    }

    override fun onFinish(layout: RefreshLayout, success: Boolean): Int {
        if (success) {
            imageView.setImageDrawable(successDrawable)
            textView.text = textOrFallback(R.string.refresh_completed)
        } else {
            imageView.setImageDrawable(failureDrawable)
            textView.text = textOrFallback(R.string.refresh_failed)
        }
        // 本次刷新结束后，淘汰一条旧诗词并预取新的一条，为下一次展示做准备
        PoetryRefreshHolder.refresh()
        return 500
    }

    override fun onStateChanged(refreshLayout: RefreshLayout, oldState: RefreshState, newState: RefreshState) {
        curState = newState
        super.onStateChanged(refreshLayout, oldState, newState)
        updateByState(newState)
    }

    private fun updateByState(newState: RefreshState) {
        when (newState) {
            RefreshState.None -> {
                imageView.animate().cancel()
                imageView.rotation = 0f
                progressDrawable.stop()
                imageView.setImageResource(R.color.transparent)
                textView.text = ""
                currentPoetry = null
            }
            RefreshState.PullDownToRefresh -> {
                textView.text = textOrFallback(R.string.pull_down_to_refresh)
                imageView.animate().rotation(0f)
                imageView.setImageDrawable(arrowDrawable)
            }
            RefreshState.ReleaseToRefresh -> {
                textView.text = textOrFallback(R.string.release_to_refresh)
                imageView.animate().rotation(180f)
                imageView.setImageDrawable(arrowDrawable)
            }
            RefreshState.RefreshReleased -> {
                textView.text = textOrFallback(R.string.refreshing)
                imageView.animate().cancel()
                imageView.rotation = 0f
                imageView.setImageDrawable(progressDrawable)
                progressDrawable.start()
            }
            RefreshState.Refreshing -> Unit
            RefreshState.RefreshFinish -> {
                imageView.animate().cancel()
                imageView.rotation = 0f
                progressDrawable.stop()
            }
            else -> Unit
        }
    }
}