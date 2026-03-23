package com.ryan.wanandroid.module.mine.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.mine.model.CoinRecordBean
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.module.mine.view.CoinView
import per.goweii.rxhttp.request.exception.ExceptionHandle

class CoinPresenter : BasePresenter<CoinView>() {

    fun getCoin() {
        addToRxLife(MineRequest.getCoin(object : RequestListener<Int> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: Int) {
                if (isAttach) getBaseView().getCoinSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) getBaseView().getCoinFail(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    fun getCoinRecordList(page: Int) {
        addToRxLife(MineRequest.getCoinRecordList(page, object : RequestListener<CoinRecordBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: CoinRecordBean) {
                if (isAttach) getBaseView().getCoinRecordListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) getBaseView().getCoinRecordListFail(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }
}