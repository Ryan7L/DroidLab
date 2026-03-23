package com.ryan.wanandroid.module.wxarticle.model

import com.ryan.wanandroid.http.BaseRequest
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.http.WanApi
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.ChapterBean
import per.goweii.rxhttp.core.RxLife

object WxRequest : BaseRequest() {

    fun getWxArticleChapters(
        rxLife: RxLife,
        listener: RequestListener<List<ChapterBean>>
    ) {
        cacheAndNetList(
            rxLife,
            WanApi.api().getWxArticleChapters(),
            WanCache.CacheKey.WXARTICLE_CHAPTERS,
            ChapterBean::class.java,
            listener
        )
    }

    fun getWxArticleListCache(
        id: Int,
        page: Int,
        listener: RequestListener<ArticleListBean>
    ) {
        cacheBean(
            WanCache.CacheKey.WXARTICLE_LIST(id, page),
            ArticleListBean::class.java,
            listener
        )
    }

    fun getWxArticleList(
        rxLife: RxLife,
        refresh: Boolean,
        id: Int,
        page: Int,
        listener: RequestListener<ArticleListBean>
    ) {
        if (page == 1) {
            cacheAndNetBean(
                rxLife,
                WanApi.api().getWxArticleList(id, page),
                refresh,
                WanCache.CacheKey.WXARTICLE_LIST(id, page),
                ArticleListBean::class.java,
                listener
            )
        } else {
            rxLife.add(
                request(
                    WanApi.api().getWxArticleList(id, page),
                    listener
                )
            )
        }
    }

    fun getWxArticleList(
        rxLife: RxLife,
        refresh: Boolean,
        id: Int,
        page: Int,
        key: String,
        listener: RequestListener<ArticleListBean>
    ) {
        if (page == 1) {
            cacheAndNetBean(
                rxLife,
                WanApi.api().getWxArticleList(id, page, key),
                refresh,
                WanCache.CacheKey.WXARTICLE_LIST_SEARCH(id, page, key),
                ArticleListBean::class.java,
                listener
            )
        } else {
            rxLife.add(
                request(
                    WanApi.api().getWxArticleList(id, page, key),
                    listener
                )
            )
        }
    }
}