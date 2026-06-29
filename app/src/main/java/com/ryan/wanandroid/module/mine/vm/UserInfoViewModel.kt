package com.ryan.wanandroid.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.module.login.model.UserEntity
import com.ryan.wanandroid.utils.UserUtils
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
        if (!UserUtils.getInstance().isLogin) {
            viewModelScope.launch {
                _goLoginEvent.emit(Unit)
            }
            return

        }
        UserUtils.getInstance().loginUser.let {
            viewModelScope.launch {
                _userInfoState.value = it
            }
        }
    }
}