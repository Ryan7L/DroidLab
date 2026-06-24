package com.ryan.devdroid.common.ui.widget.refresh

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import com.ryan.wanandroid.R
import com.ryan.wanandroid.utils.utils.display.DisplayInfoUtils
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.simple.SimpleComponent

/**
 * 自定义上拉加载 Footer
 *
 * 状态流转：
 *
 * 正常加载：
 * 上拉松手（LoadReleased）→ 显示 ProgressBar → 加载成功 → Footer 收起
 *
 * 没有更多数据：
 * 上拉松手（LoadReleased）→ 显示 ProgressBar → 加载成功但无更多数据
 *   → finishLoadMoreWithNoMoreData()
 *   → setNoMoreData(true) → 显示"没有更多数据了"
 *
 * 下拉刷新：
 * SmartRefreshLayout 自动调用 setNoMoreData(false) → 重置 Footer 为初始状态
 */
class LoadMoreFooter @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : SimpleComponent(context, attrs, 0), RefreshFooter {
    
    private val progressBar: ProgressBar
    private val desc: TextView
    
    init {
        val padding = DisplayInfoUtils.getInstance().dp2px(16f).toInt()
        setPadding(0, padding, 0, padding)
        View.inflate(context, R.layout.layout_load_more_footer, this)
        progressBar = findViewById(R.id.progressBar)
        desc = findViewById(R.id.desc)
    }
    
    override fun setNoMoreData(noMoreData: Boolean): Boolean {
        if (noMoreData) {
            progressBar.visibility = View.INVISIBLE
            desc.visibility = View.VISIBLE
            desc.text = "没有更多数据了"
        } else {
            desc.visibility = View.INVISIBLE
        }
        return true
    }
    
    override fun onFinish(layout: RefreshLayout, success: Boolean): Int {
        return 0
    }
    
    override fun onStateChanged(
        refreshLayout: RefreshLayout, oldState: RefreshState, newState: RefreshState
    ) {
        super.onStateChanged(refreshLayout, oldState, newState)
        if (newState == RefreshState.LoadReleased) {
            progressBar.visibility = View.VISIBLE
            desc.visibility = View.INVISIBLE
        }
    }
}
    
