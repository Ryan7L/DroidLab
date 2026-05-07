package com.ryan.wanandroid.widget.loadmore

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.loadState.LoadState
import com.chad.library.adapter4.loadState.trailing.TrailingLoadStateAdapter
import com.ryan.wanandroid.databinding.LayoutBrvahLoadMoreBinding

class LoadMoreAdapter :
    TrailingLoadStateAdapter<LoadMoreAdapter.WanAndroidLoadMoreVH>() {

    class WanAndroidLoadMoreVH(val binding: LayoutBrvahLoadMoreBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onBindViewHolder(holder: WanAndroidLoadMoreVH, loadState: LoadState) {
        when (loadState) {
            is LoadState.NotLoading -> {
                if (loadState.endOfPaginationReached) {
                    holder.binding.loadCompleteView.visibility = View.GONE
                    holder.binding.loadingView.visibility = View.GONE
                    holder.binding.loadFailView.visibility = View.GONE
                    holder.binding.loadEndView.visibility = View.VISIBLE
                } else {
                    holder.binding.loadCompleteView.visibility = View.VISIBLE
                    holder.binding.loadingView.visibility = View.GONE
                    holder.binding.loadFailView.visibility = View.GONE
                    holder.binding.loadEndView.visibility = View.GONE
                }
            }

            is LoadState.Loading -> {
                holder.binding.loadCompleteView.visibility = View.GONE
                holder.binding.loadingView.visibility = View.VISIBLE
                holder.binding.loadFailView.visibility = View.GONE
                holder.binding.loadEndView.visibility = View.GONE
            }

            is LoadState.Error -> {
                holder.binding.loadCompleteView.visibility = View.GONE
                holder.binding.loadingView.visibility = View.GONE
                holder.binding.loadFailView.visibility = View.VISIBLE
                holder.binding.loadEndView.visibility = View.GONE
            }

            is LoadState.None -> {
                holder.binding.loadCompleteView.visibility = View.GONE
                holder.binding.loadingView.visibility = View.GONE
                holder.binding.loadFailView.visibility = View.GONE
                holder.binding.loadEndView.visibility = View.GONE
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, loadState: LoadState): WanAndroidLoadMoreVH {
        val binding =
            LayoutBrvahLoadMoreBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return WanAndroidLoadMoreVH(binding).apply {
            binding.loadFailView.setOnClickListener {
                invokeFailRetry()
            }
            binding.loadCompleteView.setOnClickListener {
                invokeLoadMore()
            }
        }
    }
}