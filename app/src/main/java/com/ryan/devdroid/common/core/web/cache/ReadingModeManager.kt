package com.ryan.devdroid.common.core.web.cache

import com.ryan.wanandroid.http.WanApi
import com.ryan.wanandroid.module.main.model.WebArticleUrlRegexBean
import per.goweii.rxhttp.request.RxRequest

object ReadingModeManager {
    private val urlRegexList = arrayListOf<WebArticleUrlRegexBean>()

    fun setup() {
        RxRequest.create(WanApi.api().webArticleUrlRegex)
                .request(object : RxRequest.ResultCallback<List<WebArticleUrlRegexBean>> {
                    override fun onSuccess(code: Int, data: List<WebArticleUrlRegexBean>) {
                        urlRegexList.clear()
                        urlRegexList.addAll(data)
                    }

                    override fun onFailed(code: Int, msg: String) {
                    }
                })
    }

    fun getUrlRegexBeanForHost(host: String?): WebArticleUrlRegexBean? {
        if (urlRegexList.isEmpty()) return null
        host ?: return null
        return urlRegexList.firstOrNull { host.contains(it.host) }
    }
}