package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.oldModel.bean.CoinInfoBean
import com.ryan.wanandroid.oldModel.bean.PageBean
import com.ryan.wanandroid.oldModel.request.MineRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class CoinRankViewModel : BaseViewModel() {
    
    private val _coinRankState = MutableStateFlow<Result<PageBean<CoinInfoBean>>?>(null)
    
    val coinRankState = _coinRankState.asStateFlow()
    
    fun getCoinRankList(page: Int) {
        addToRxLife(
            MineRequest.getCoinRankList(
                page,
                object : RequestListener<PageBean<CoinInfoBean>> {
                    override fun onStart() {}
                    
                    override fun onSuccess(code: Int, data: PageBean<CoinInfoBean>) {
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
                })
        )
    }
    
}