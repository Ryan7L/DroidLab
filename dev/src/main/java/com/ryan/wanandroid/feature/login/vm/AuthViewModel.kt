package com.ryan.wanandroid.feature.login.vm

import androidx.lifecycle.viewModelScope
import com.ryan.dev.utils.session.UserSessionManager
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.LoginBean
import com.ryan.wanandroid.model.LoginRequest
import com.ryan.wanandroid.model.UserEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class AuthViewModel: BaseViewModel() {

    private val _loginState = MutableStateFlow<Result<AuthResult>?>(null)
    val loginState = _loginState.asStateFlow()

    private val _registerState = MutableStateFlow<Result<AuthResult>?>(null)
    val registerState = _registerState.asStateFlow()


    fun login(username: String, password: String, isBiometric: Boolean) {
        addToRxLife(LoginRequest.login(username, password, object : RequestListener<LoginBean> {
            override fun onStart() {
                showLoadingDialog()
            }

            override fun onSuccess(code: Int, data: LoginBean) {
                UserSessionManager.get().onLoginSuccess(data)
                viewModelScope.launch {
                    _loginState.value = Result.success(
                        AuthResult(UserSessionManager.get().loginUser!!,username,password,isBiometric)
                    )
                }
                dismissLoadingDialog()
            }

            override fun onFailed(code: Int, msg: String) {
                UserSessionManager.get().logout()
                viewModelScope.launch {
                    _loginState.value = Result.failure(Exception(msg))
                }

                dismissLoadingDialog()
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }

    fun register(username: String, password: String, repassword: String) {
        addToRxLife(LoginRequest.register(username, password, repassword, object : RequestListener<LoginBean> {
            override fun onStart() {
                showLoadingDialog()
            }

            override fun onSuccess(code: Int, data: LoginBean) {
                UserSessionManager.get().onLoginSuccess(data)
                viewModelScope.launch {
                    _registerState.value =   Result.success(
                        AuthResult(UserSessionManager.get().loginUser!!,username,password,false)
                    )
                }

                dismissLoadingDialog()
            }

            override fun onFailed(code: Int, msg: String) {
                UserSessionManager.get().logout()
                viewModelScope.launch {
                    _registerState.value = Result.failure(Exception(msg))
                }
                dismissLoadingDialog()
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }

}

data class AuthResult(val data: UserEntity,val userName: String,val pwd: String,val isBiometric: Boolean)