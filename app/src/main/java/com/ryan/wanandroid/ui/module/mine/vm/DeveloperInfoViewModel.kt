package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.common.base.mvvm.vm.emitError
import com.ryan.wanandroid.common.base.mvvm.vm.emitSuccess
import com.ryan.wanandroid.http.RequestCallback
import com.ryan.wanandroid.model.dto.DeveloperInfoDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.DeveloperInfoModel
import com.ryan.wanandroid.http.request.MineRequest
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DeveloperInfoViewModel : BaseViewModel() {

    private val _aboutMeState = createUiStateFlow<DeveloperInfoModel>()

    val aboutMeState = _aboutMeState.asStateFlow()

    fun getAboutMe() {
        MineRequest.getAboutMe(rxLife!!, object : RequestCallback<DeveloperInfoDto>() {
            override fun onSuccess(code: Int, data: DeveloperInfoDto) {
                viewModelScope.launch {
                    _aboutMeState.emitSuccess(data.toModel())
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _aboutMeState.emitError(msg,code)
                }
            }
        })
    }


}