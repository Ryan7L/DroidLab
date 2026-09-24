package com.ryan.wanandroid.feature.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestCallback
import com.ryan.wanandroid.model.AboutMeBean
import com.ryan.wanandroid.model.MineRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AboutMeViewModel : BaseViewModel() {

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