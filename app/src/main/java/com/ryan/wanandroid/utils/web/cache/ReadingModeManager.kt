package com.ryan.wanandroid.utils.web.cache

import com.ryan.wanandroid.http.WanApi
import com.ryan.wanandroid.model.dto.ArticleUrlRuleDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.ArticleUrlRuleModel
import per.goweii.rxhttp.request.RxRequest

object ReadingModeManager {
    private val urlRegexList = arrayListOf<ArticleUrlRuleModel>()

    fun setup() {
        RxRequest.create(WanApi.api().webArticleUrlRegex)
                .request(object : RxRequest.ResultCallback<List<ArticleUrlRuleDto>> {
                    override fun onSuccess(code: Int, data: List<ArticleUrlRuleDto>) {
                        urlRegexList.clear()
                        urlRegexList.addAll(data.map { it.toModel() })
                    }

                    override fun onFailed(code: Int, msg: String) {
                    }
                })
    }

    fun getUrlRegexBeanForHost(host: String?): ArticleUrlRuleModel? {
        if (urlRegexList.isEmpty()) return null
        host ?: return null
        return urlRegexList.firstOrNull { host.contains(it.host) }
    }
}