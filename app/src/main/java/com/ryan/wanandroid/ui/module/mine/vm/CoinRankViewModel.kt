package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.CoinInfoDto
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.CoinInfoModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.http.request.MineRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class CoinRankViewModel : BaseViewModel() {
    
    private val _coinRankState = MutableStateFlow<Result<PageModel<CoinInfoModel>>?>(null)
    
    val coinRankState = _coinRankState.asStateFlow()
    
    fun getCoinRankList(page: Int) {
        addToRxLife(
            MineRequest.getCoinRankList(
                page,
                object : RequestListener<PageDto<CoinInfoDto>> {
                    override fun onStart() {}
                    
                    override fun onSuccess(code: Int, data: PageDto<CoinInfoDto>) {
                        viewModelScope.launch {
                            _coinRankState.value = Result.success(data.toModel { it.toModel() })
                            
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