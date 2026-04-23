package com.ryan.wanandroid.ui.adapter

import com.chad.library.adapter.base.diff.BaseQuickDiffCallback
import com.ryan.wanandroid.model.model.DailyNewsModel

/**
 * @author CuiZhen
 * @date 2020/3/7
 */
class DailyNewsDiffCallback(
    newList: List<DailyNewsModel>?
) : BaseQuickDiffCallback<DailyNewsModel>(newList) {
    override fun areItemsTheSame(oldItem: DailyNewsModel, newItem: DailyNewsModel): Boolean {
        return oldItem.url == newItem.url
    }

    override fun areContentsTheSame(oldItem: DailyNewsModel, newItem: DailyNewsModel): Boolean {
        return oldItem == newItem
    }
}