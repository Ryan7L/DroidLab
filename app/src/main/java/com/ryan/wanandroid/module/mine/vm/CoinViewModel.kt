package com.ryan.wanandroid.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.mine.model.CoinRecordBean
import com.ryan.wanandroid.module.mine.model.MineRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class CoinViewModel: BaseViewModel() {

    private val _coinState = MutableStateFlow<Result<Int>?>(null)

    private val _coinRecordState = MutableStateFlow<Result<CoinRecordBean>?>(null)

    val coinState = _coinState.asStateFlow()

    val coinRecordState = _coinRecordState.asStateFlow()

    fun getCoin() {
        addToRxLife(MineRequest.getCoin(object : RequestListener<Int> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: Int) {
                viewModelScope.launch {
                    _coinState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _coinState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    fun getCoinRecordList(page: Int) {
        addToRxLife(MineRequest.getCoinRecordList(page, object : RequestListener<CoinRecordBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: CoinRecordBean) {
                viewModelScope.launch {
                    _coinRecordState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _coinRecordState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }


}