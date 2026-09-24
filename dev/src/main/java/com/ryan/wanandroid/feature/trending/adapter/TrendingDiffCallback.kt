package com.ryan.wanandroid.feature.trending.adapter

import androidx.recyclerview.widget.DiffUtil
import com.ryan.wanandroid.domain.model.TrendingModel

class TrendingDiffCallback : DiffUtil.ItemCallback<TrendingModel>() {
    /**
     * 判断两个 item 是否代表"同一条数据"（身份判断，不是内容判断）。
     *
     * TrendingModel 没有专门的唯一 id 字段，这里选用 [TrendingModel.url] 作为身份标识：
     * - title 可能重复（比如不同来源转载同一篇文章、标题党式的雷同标题）
     * - url 指向具体文章/链接，同一条资讯的 url 基本不会变，唯一性最可靠
     *
     * 如果后续接口返回里有专门的 id 字段（比如第三方接口给的资讯 id），
     * 应该优先换成 id 比较，比 url 字符串比较更快也更准确。
     */
    override fun areItemsTheSame(oldItem: TrendingModel, newItem: TrendingModel): Boolean {
        return oldItem.url == newItem.url
    }
    
    /**
     * 在确认是"同一条数据"（areItemsTheSame 为 true）的前提下，
     * 判断内容是否发生变化，决定要不要触发 notifyItemChanged。
     *
     * data class 自动生成的 equals() 会逐字段比较，直接复用即可，
     * 不需要手写每个字段的比较——这也是本类用 data class 而非普通 class 的原因之一。
     */
    override fun areContentsTheSame(oldItem: TrendingModel, newItem: TrendingModel): Boolean {
        return oldItem == newItem
    }
    
}