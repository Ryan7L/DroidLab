package com.ryan.wanandroid.ui.adapter

import com.chad.library.adapter.base.diff.BaseQuickDiffCallback
import com.ryan.wanandroid.oldModel.model.DailyNewsBean

/**
 * @author CuiZhen
 * @date 2020/3/7
 */
class DailyNewsDiffCallback(
    newList: List<DailyNewsBean>?
) : BaseQuickDiffCallback<DailyNewsBean>(newList) {
    override fun areItemsTheSame(oldItem: DailyNewsBean, newItem: DailyNewsBean): Boolean {
        return oldItem.url == newItem.url
    }

    override fun areContentsTheSame(oldItem: DailyNewsBean, newItem: DailyNewsBean): Boolean {
        return oldItem == newItem
    }
}