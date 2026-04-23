package com.ryan.wanandroid.model.model

import com.chad.library.adapter.base.entity.MultiItemEntity
import com.google.android.gms.ads.nativead.NativeAd
import com.ryan.wanandroid.ui.adapter.ArticleAdapter

data class NativeAdModel(
    val nativeAd: NativeAd
): MultiItemEntity{
    override fun getItemType(): Int {
        return ArticleAdapter.ITEM_TYPE_AD
    }
}
