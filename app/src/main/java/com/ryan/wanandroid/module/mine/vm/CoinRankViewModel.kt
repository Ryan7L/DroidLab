package com.ryan.wanandroid.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.mine.model.CoinRankBean
import com.ryan.wanandroid.module.mine.model.MineRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class CoinRankViewModel: BaseViewModel() {

    private val _coinRankState = MutableStateFlow<Result<CoinRankBean>?>(null)

    val coinRankState = _coinRankState.asStateFlow()

    fun getCoinRankList(page: Int) {
        addToRxLife(MineRequest.getCoinRankList(page, object : RequestListener<CoinRankBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: CoinRankBean) {
                viewModelScope.launch {
                    _coinRankState.value = Result.success(data)

                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _coinRankState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

}