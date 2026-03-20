package com.ryan.wanandroid.module.navigation.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.navigation.model.NaviBean
import com.ryan.wanandroid.module.navigation.model.NaviRequest
import com.ryan.wanandroid.module.navigation.view.NaviView
import per.goweii.rxhttp.request.exception.ExceptionHandle

class NaviPresenter : BasePresenter<NaviView>() {

    fun getKnowledgeListCache() {
        NaviRequest.getNaviListCache(object : RequestListener<List<NaviBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<NaviBean>) {
                if (isAttach) getBaseView().getNaviListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {}

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }

    fun getKnowledgeList() {
        NaviRequest.getNaviList(rxLife, object : RequestListener<List<NaviBean>> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: List<NaviBean>) {
                if (isAttach) getBaseView().getNaviListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) getBaseView().getNaviListFail(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        })
    }
}