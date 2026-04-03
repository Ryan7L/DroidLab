package com.ryan.wanandroid.oldModel.request

import com.ryan.wanandroid.http.BaseRequest
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.http.WanApi
import com.ryan.wanandroid.http.WanCache
import com.ryan.wanandroid.oldModel.model.NaviBean
import per.goweii.rxhttp.core.RxLife

object NaviRequest : BaseRequest() {

    @JvmStatic
    fun getNaviListCache(listener: RequestListener<List<NaviBean>>) {
        cacheList(
            WanCache.CacheKey.NAVI_LIST,
            NaviBean::class.java,
            listener
        )
    }

    @JvmStatic
    fun getNaviList(
        rxLife: RxLife,
        listener: RequestListener<List<NaviBean>>
    ) {
        cacheAndNetList(
            rxLife,
            WanApi.api().getNaviList(),
            true,
            WanCache.CacheKey.NAVI_LIST,
            NaviBean::class.java,
            listener
        )
    }
}