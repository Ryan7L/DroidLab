package com.ryan.wanandroid.oldModel.request

import androidx.annotation.IntRange
import com.google.gson.reflect.TypeToken
import com.ryan.wanandroid.http.BaseRequest
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.http.WanApi
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.oldModel.model.ArticleBean
import per.goweii.rxhttp.core.RxLife

object QuestionRequest : BaseRequest() {
    fun getQuestionListCache(@IntRange(from = 1) page: Int,
                             listener: RequestListener<PageDto<ArticleBean>>
    ) {
        cacheBean(
            WanCache.CacheKey.QUESTION_LIST(page),
            object : TypeToken<PageDto<ArticleBean>>() {},
                listener)
    }

    fun getQuestionList(rxLife: RxLife,
                        @IntRange(from = 1) page: Int,
                        listener: RequestListener<PageDto<ArticleBean>>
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