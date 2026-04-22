package com.ryan.wanandroid.oldModel.request

import androidx.annotation.IntRange
import com.google.gson.reflect.TypeToken
import com.ryan.wanandroid.http.BaseRequest
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.http.WanApi
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.oldModel.bean.PageBean
import com.ryan.wanandroid.oldModel.model.ArticleBean
import per.goweii.rxhttp.core.RxLife

object QuestionRequest : BaseRequest() {
    fun getQuestionListCache(@IntRange(from = 1) page: Int,
                             listener: RequestListener<PageBean<ArticleBean>>
    ) {
        cacheBean(
            WanCache.CacheKey.QUESTION_LIST(page),
            object : TypeToken<PageBean<ArticleBean>>() {},
                listener)
    }

    fun getQuestionList(rxLife: RxLife,
                        @IntRange(from = 1) page: Int,
                        listener: RequestListener<PageBean<ArticleBean>>
    ) {
        if (page == 1) {
            netBean(rxLife,
                    WanApi.api().getQuestionList(page),
                    WanCache.CacheKey.QUESTION_LIST(page),
                    listener)
        } else {
            rxLife.add(request(WanApi.api().getQuestionList(page), listener))
        }
    }
}