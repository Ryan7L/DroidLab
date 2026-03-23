package com.ryan.wanandroid.module.mine.presenter

import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.mine.model.CoinRankBean
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.module.mine.view.CoinRankView
import per.goweii.rxhttp.request.exception.ExceptionHandle

class CoinRankPresenter : BasePresenter<CoinRankView>() {

    fun getCoinRankList(page: Int) {
        addToRxLife(MineRequest.getCoinRankList(page, object : RequestListener<CoinRankBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: CoinRankBean) {
                if (isAttach) getBaseView().getCoinRankListSuccess(code, data)
            }

            override fun onFailed(code: Int, msg: String) {
                if (isAttach) getBaseView().getCoinRankListFail(code, msg)
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }
}