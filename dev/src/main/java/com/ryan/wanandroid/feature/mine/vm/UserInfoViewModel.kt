package com.ryan.wanandroid.feature.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.dev.utils.session.UserSessionManager
import com.ryan.wanandroid.model.UserEntity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class UserInfoViewModel: BaseViewModel() {

    private val _goLoginEvent = MutableSharedFlow<Unit>()

    private val _userInfoState = MutableStateFlow<UserEntity?>(null)

    val loginEvent = _goLoginEvent.asSharedFlow()

    val userInfoState = _userInfoState.asStateFlow()

    fun getUserInfo(){
        if (!UserSessionManager.get().isLoggedIn) {
            viewModelScope.launch {
                _goLoginEvent.emit(Unit)
            }
            return

        }
        UserSessionManager.get().loginUser.let {
            viewModelScope.launch {
                _userInfoState.value = it
            }
        }
    }
}