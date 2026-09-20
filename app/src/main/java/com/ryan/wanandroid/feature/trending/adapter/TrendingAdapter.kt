package com.ryan.wanandroid.feature.trending.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.viewholder.QuickViewHolder
import com.ryan.wanandroid.domain.model.TrendingModel
import com.ryan.wanandroid.R

class TrendingAdapter : BaseQuickAdapter<TrendingModel, QuickViewHolder>(TrendingDiffCallback()) {
    override fun onCreateViewHolder(
        context: Context, parent: ViewGroup, viewType: Int
    ): QuickViewHolder {
        val view = LayoutInflater.from(context).inflate(R.layout.rv_trending_item, parent, false)
        return QuickViewHolder(view)
    }
    
    override fun onBindViewHolder(
        holder: QuickViewHolder, position: Int, item: TrendingModel?
    ) {
        item ?: return
        holder.getView<TextView>(R.id.timeTv).text = item.publishTime
        holder.getView<TextView>(R.id.titleTv).text = item.title
        holder.getView<TextView>(R.id.authorTv).text = item.source
        
    }
    
}