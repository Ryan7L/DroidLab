package per.goweii.wanandroid.ui.widget.refresh

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import androidx.core.view.isVisible
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.simple.SimpleComponent
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.LayoutBrvahLoadMoreBinding

/** 复用旧列表的底栏布局，加载和重试均由本地 SmartRefreshLayout 驱动。 */
@SuppressLint("RestrictedApi")
class DroidLabRefreshFooter(context: Context) : SimpleComponent(context, null, 0), RefreshFooter {
    private val binding = LayoutBrvahLoadMoreBinding.inflate(LayoutInflater.from(context), this, true)
    private var noMore = false
    private var pendingRetryAfterClose = false

    init {
        setBackgroundColor(themeColor(android.R.attr.colorBackground))
        render(RefreshState.None)
    }

    override fun setNoMoreData(noMoreData: Boolean): Boolean {
        if (noMore != noMoreData) {
            noMore = noMoreData
            pendingRetryAfterClose = false
            render(RefreshState.None)
        }
        return true
    }

    override fun onStateChanged(refreshLayout: RefreshLayout, oldState: RefreshState, newState: RefreshState) {
        super.onStateChanged(refreshLayout, oldState, newState)
        if (noMore) return
        when (newState) {
            RefreshState.None -> {
                render(newState)
                if (pendingRetryAfterClose) {
                    pendingRetryAfterClose = false
                    // 等待当前轮次彻底退出，避免在状态切换回调中重入。
                    post { if (isAttachedToWindow && !noMore) refreshLayout.autoLoadMore() }
                }
            }
            RefreshState.PullUpToLoad, RefreshState.ReleaseToLoad, RefreshState.PullUpCanceled,
            RefreshState.LoadReleased, RefreshState.Loading -> render(newState)
            else -> Unit
        }
    }

    override fun onFinish(refreshLayout: RefreshLayout, success: Boolean): Int {
        if (success || noMore) return 0
        render(RefreshState.LoadFinish)
        binding.loadMoreLoadFailView.setOnClickListener {
            if (pendingRetryAfterClose || noMore) return@setOnClickListener
            pendingRetryAfterClose = true
            refreshLayout.closeHeaderOrFooter()
        }
        return 1200
    }

    private fun render(state: RefreshState) = with(binding) {
        val failed = state == RefreshState.LoadFinish
        val loading = state == RefreshState.LoadReleased || state == RefreshState.Loading
        loadMoreLoadEndView.isVisible = noMore
        loadMoreLoadFailView.isVisible = !noMore && failed
        loadMoreLoadingView.isVisible = !noMore && !failed
        loadingProgress.isVisible = loading
        loadingText.setText(when {
            loading -> R.string.brvah_loading
            state == RefreshState.ReleaseToLoad -> R.string.load_more_release
            else -> R.string.load_more_pull_up
        })
    }

    override fun onDetachedFromWindow() {
        pendingRetryAfterClose = false
        super.onDetachedFromWindow()
    }
}
