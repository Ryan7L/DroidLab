package com.ryan.wanandroid.common.widget.refresh

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.common.utils.display.DisplayInfoUtils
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
    
    init {
        val padding = DisplayInfoUtils.getInstance().dp2px(20f).toInt()
        setPadding(0, padding, 0, padding)
        inflate(context, R.layout.layout_shici_refresh_header, this)
        color = ResUtils.getThemeColor(context, R.attr.appColorTextSecondary)
        imageView = findViewById(R.id.iv_shici_refresh_header_state)
        textView = findViewById(R.id.tv_shici_refresh_header_content)
        imageView.animate().interpolator = null
        textView.setTextColor(color)
        arrowDrawable = ArrowDrawable().apply { setColor(color) }
        progressDrawable = ProgressDrawable().apply { setColor(color) }
        successDrawable = requireNotNull(ResUtils.getDrawable(R.drawable.ic_success)).apply { setTint(color) }
        failureDrawable = requireNotNull(ResUtils.getDrawable(R.drawable.ic_failure)).apply { setTint(color) }
        setColor(color)
        alpha = 0.4f
    }
    
    /**
     * 优先展示 PoetryRefreshHolder 缓存池里的诗词文案；
     * 缓存池为空（比如刚启动、还没请求到任何一条）时，回退到对应状态的默认文案。
     * 各状态文案的展示逻辑完全一致，只是兜底文案资源不同，收敛成一个私有函数，
     * 避免五处状态分支各写一遍相同的判空逻辑。
     */
    private fun textOrFallback(@StringRes fallbackRes: Int): String =
        PoetryRefreshHolder.get().takeUnless { it.isNullOrEmpty() }
            ?: textView.context.getString(fallbackRes)
    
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
        imageView.setImageResource(android.R.color.transparent)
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
                imageView.setImageResource(android.R.color.transparent)
                textView.text = ""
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