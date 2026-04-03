package com.ryan.wanandroid.ui.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestCallback
import com.ryan.wanandroid.oldModel.model.AboutMeBean
import com.ryan.wanandroid.oldModel.request.MineRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DeveloperInfoViewModel : BaseViewModel() {

    private val _aboutMeState = MutableStateFlow<Result<AboutMeBean>?>(null)

    val aboutMeState = _aboutMeState.asStateFlow()

    fun getAboutMe() {
        MineRequest.getAboutMe(rxLife!!, object : RequestCallback<AboutMeBean>() {
            override fun onSuccess(code: Int, data: AboutMeBean) {
                viewModelScope.launch {
                    _aboutMeState.value = Result.success(data)
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _aboutMeState.value = Result.failure(
                        Exception(msg)
                    )
                }
            }
        })
    }


}