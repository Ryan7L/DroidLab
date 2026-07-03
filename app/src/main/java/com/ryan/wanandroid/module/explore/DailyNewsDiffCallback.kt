package com.ryan.wanandroid.module.explore

import com.ryan.wanandroid.model.DailyNewsBean

/**
 * @author CuiZhen
 * @date 2020/3/7
 */
class DailyNewsDiffCallback(
    newList: List<DailyNewsBean>?
) : com.chad.library.adapter.base.diff.BaseQuickDiffCallback<DailyNewsBean>(newList) {
    override fun areItemsTheSame(oldItem: DailyNewsBean, newItem: DailyNewsBean): Boolean {
        return oldItem.url == newItem.url
    }

    override fun areContentsTheSame(oldItem: DailyNewsBean, newItem: DailyNewsBean): Boolean {
        return oldItem == newItem
    }
}