package com.ryan.wanandroid.http.request

import com.ryan.wanandroid.http.BaseRequest
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.http.WanApi
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.model.dto.NaviDto
import per.goweii.rxhttp.core.RxLife

object NaviRequest : BaseRequest() {

    @JvmStatic
    fun getNaviListCache(listener: RequestListener<List<NaviDto>>) {
        cacheList(
            WanCache.CacheKey.NAVI_LIST,
            NaviDto::class.java,
            listener
        )
    }

    @JvmStatic
    fun getNaviList(
        rxLife: RxLife,
        listener: RequestListener<List<NaviDto>>
    ) {
        cacheAndNetList(
            rxLife,
            WanApi.api().getNaviList(),
            true,
            WanCache.CacheKey.NAVI_LIST,
            NaviDto::class.java,
            listener
        )
    }
}