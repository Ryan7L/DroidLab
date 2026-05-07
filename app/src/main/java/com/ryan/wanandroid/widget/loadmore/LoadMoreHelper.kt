package com.ryan.wanandroid.widget.loadmore

import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.QuickAdapterHelper
import com.chad.library.adapter4.loadState.LoadState
import com.chad.library.adapter4.loadState.trailing.TrailingLoadStateAdapter

class LoadMoreHelper private constructor(
    adapter: BaseQuickAdapter<*, *>,
    onFailRetry: () -> Unit,
    onLoadMore: () -> Unit
) {

    val helper = QuickAdapterHelper.Builder(adapter)
        .setTrailingLoadStateAdapter(LoadMoreAdapter().apply {
            setOnLoadMoreListener(object : TrailingLoadStateAdapter.OnTrailingListener {
                override fun onFailRetry() {
                    onFailRetry()
                }

                override fun onLoad() {
                    onLoadMore()
                }

            })
        }).build().apply {
            trailingLoadState = LoadState.None
        }

    fun loadFinish(isOver: Boolean) {
        helper.trailingLoadState = LoadState.NotLoading(isOver)
    }

    fun loadError(msg: String) {
        helper.trailingLoadState = LoadState.Error(Exception(msg))
    }


    class Builder(val adapter: BaseQuickAdapter<*, *>) {
        private var onFailRetry: () -> Unit = {}
        private var onLoadMore: () -> Unit = {}
        fun onFailRetry(onFailRetry: () -> Unit) = apply {
            this.onFailRetry = onFailRetry
        }

        fun onLoadMore(onLoadMore: () -> Unit) = apply {
            this.onLoadMore = onLoadMore
        }


        fun attachTo(rv: RecyclerView): LoadMoreHelper =
            LoadMoreHelper(adapter, onFailRetry, onLoadMore).apply {

                rv.adapter = helper.adapter
            }
    }

}