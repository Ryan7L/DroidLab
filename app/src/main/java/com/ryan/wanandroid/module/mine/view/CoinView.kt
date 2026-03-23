package com.ryan.wanandroid.module.mine.view

import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.module.mine.model.CoinRecordBean

interface CoinView : BaseView {
    fun getCoinSuccess(code: Int, coin: Int)
    fun getCoinFail(code: Int, msg: String)
    fun getCoinRecordListSuccess(code: Int, data: CoinRecordBean)
    fun getCoinRecordListFail(code: Int, msg: String)
}