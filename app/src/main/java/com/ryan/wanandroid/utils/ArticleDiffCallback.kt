package com.ryan.wanandroid.utils

import com.chad.library.adapter.base.entity.MultiItemEntity
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.NativeAdModel
import com.ryan.wanandroid.ui.adapter.ArticleAdapter

/**
 * @author CuiZhen
 * @date 2020/3/7
 */
class ArticleDiffCallback(
        newList: List<ArticleModel>?
) : com.chad.library.adapter.base.diff.BaseQuickDiffCallback<ArticleModel>(newList) {
    override fun areItemsTheSame(oldItem: ArticleModel, newItem: ArticleModel): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: ArticleModel, newItem: ArticleModel): Boolean {
        return oldItem == newItem
    }
}

class ArticleAndAdDiffCallback(
    newList: List<MultiItemEntity>?
) : com.chad.library.adapter.base.diff.BaseQuickDiffCallback<MultiItemEntity>(newList) {
    override fun areItemsTheSame(oldItem: MultiItemEntity, newItem: MultiItemEntity): Boolean {
        if (oldItem.itemType != newItem.itemType) {
            return false
        }
        if (oldItem.itemType == ArticleAdapter.ITEM_TYPE_ARTICLE) {
            oldItem as ArticleModel
            newItem as ArticleModel
            return oldItem.id == newItem.id
        } else if (oldItem.itemType == ArticleAdapter.ITEM_TYPE_AD) {
            oldItem as NativeAdModel
            newItem as NativeAdModel
            return oldItem === newItem
        }
        return false
    }

    override fun areContentsTheSame(oldItem: MultiItemEntity, newItem: MultiItemEntity): Boolean {
        if (oldItem.itemType != newItem.itemType) {
            return false
        }
        if (oldItem.itemType == ArticleAdapter.ITEM_TYPE_ARTICLE) {
            oldItem as ArticleModel
            newItem as ArticleModel
            return oldItem == newItem
        } else if (oldItem.itemType == ArticleAdapter.ITEM_TYPE_AD) {
            oldItem as NativeAdModel
            newItem as NativeAdModel
            return oldItem.nativeAd === newItem.nativeAd
        }
        return false
    }
}