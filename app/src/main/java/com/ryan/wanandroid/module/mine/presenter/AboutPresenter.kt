package com.ryan.wanandroid.module.mine.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.main.model.MainRequest
import com.ryan.wanandroid.module.main.model.UpdateBean
import com.ryan.wanandroid.module.mine.view.AboutView
import per.goweii.rxhttp.request.exception.ExceptionHandle

class AboutPresenter : BasePresenter<AboutView>() {

    fun update(updateType: Int) {
        MainRequest.update(rxLife, object : RequestListener<UpdateBean> {
            override fun onStart() {
                showLoadingBar()
            }

            override fun onSuccess(code: Int, data: UpdateBean) {
                if (isAttach) getBaseView().updateSuccess(code, data, updateType)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) getBaseView().updateFailed(code, msg, updateType)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {
                dismissLoadingBar()
            }
        })
    }

    fun betaUpdate(updateType: Int) {
        MainRequest.betaUpdate(rxLife, object : RequestListener<UpdateBean> {
            override fun onStart() {
                showLoadingBar()
            }

            override fun onSuccess(code: Int, data: UpdateBean) {
                if (isAttach) getBaseView().betaUpdateSuccess(code, data, updateType)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) getBaseView().betaUpdateFailed(code, msg, updateType)
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {
                dismissLoadingBar()
            }
        })
    }
}