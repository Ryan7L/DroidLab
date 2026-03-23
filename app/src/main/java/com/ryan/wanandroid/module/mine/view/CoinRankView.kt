package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.mine.model.CoinRankBean

interface CoinRankView : BaseView {
    fun getCoinRankListSuccess(code: Int, data: CoinRankBean)
    fun getCoinRankListFail(code: Int, msg: String)
}