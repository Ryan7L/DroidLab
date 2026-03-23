package com.ryan.wanandroid.module.project.model

import com.ryan.wanandroid.http.BaseRequest
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.http.WanApi
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.ChapterBean
import per.goweii.rxhttp.core.RxLife

object ProjectRequest : BaseRequest() {

    fun getProjectChapters(
        rxLife: RxLife,
        listener: RequestListener<List<ChapterBean>>
    ) {
        cacheAndNetList(
            rxLife,
            WanApi.api().getProjectChapters(),
            WanCache.CacheKey.PROJECT_CHAPTERS,
            ChapterBean::class.java,
            listener
        )
    }

    fun getProjectArticleListCache(
        id: Int,
        page: Int,
        listener: RequestListener<ArticleListBean>
    ) {
        cacheBean(
            WanCache.CacheKey.PROJECT_ARTICLE_LIST(id, page),
            ArticleListBean::class.java,
            listener
        )
    }

    fun getProjectArticleList(
        rxLife: RxLife,
        refresh: Boolean,
        id: Int,
        page: Int,
        listener: RequestListener<ArticleListBean>
    ) {
        if (page == 1) {
            cacheAndNetBean(
                rxLife,
                WanApi.api().getProjectArticleList(page, id),
                refresh,
                WanCache.CacheKey.PROJECT_ARTICLE_LIST(id, page),
                ArticleListBean::class.java,
                listener
            )
        } else {
            rxLife.add(
                request(
                    WanApi.api().getProjectArticleList(page, id),
                    listener
                )
            )
        }
    }
}