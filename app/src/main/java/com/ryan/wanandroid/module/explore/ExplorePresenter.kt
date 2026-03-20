package com.ryan.wanandroid.module.explore

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import per.goweii.rxhttp.request.exception.ExceptionHandle

class ExplorePresenter : BasePresenter<ExploreView>() {
    fun getDailyNewsFromCache() {
        DailyNewsRequest.getDailyNewsFromCache(object : RequestListener<List<DailyNewsBean>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<DailyNewsBean>) {
                if (isAttach) {
                    baseView.getDailyNewsSuccess(data)
                }
            }

            override fun onFailed(code: Int, msg: String?) {
                if (isAttach) {
                    baseView.getDailyFailed()
                }
            }

            override fun onError(handle: ExceptionHandle?) {
            }

            override fun onFinish() {
            }
        })
    }

    fun getDailyNewsFromNet() {
        DailyNewsRequest.getDailyNewsFromNet(rxLife, object : RequestListener<List<DailyNewsBean>> {
            override fun onStart() {
            }

            override fun onSuccess(code: Int, data: List<DailyNewsBean>) {
                if (isAttach) {
                    baseView.getDailyNewsSuccess(data)
                }
            }

            override fun onFailed(code: Int, msg: String?) {
                if (isAttach) {
                    baseView.getDailyFailed()
                }
            }

            override fun onError(handle: ExceptionHandle?) {
            }

            override fun onFinish() {
            }
        })
    }
}
