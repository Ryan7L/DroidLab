package com.ryan.wanandroid.ui.module.login.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.common.base.mvvm.vm.UiState
import com.ryan.wanandroid.common.base.mvvm.vm.emitError
import com.ryan.wanandroid.common.base.mvvm.vm.emitLoading
import com.ryan.wanandroid.common.base.mvvm.vm.emitSuccess
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.AuthDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.UserEntity
import com.ryan.wanandroid.http.request.LoginRequest
import com.ryan.wanandroid.utils.UserUtils
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle

class AuthViewModel : BaseViewModel() {

    private val _loginState = createUiStateFlow<AuthResult>(UiState.Idle)
    val loginState = _loginState.asStateFlow()

    private val _registerState =
        createUiStateFlow<AuthResult>(UiState.Idle)//MutableStateFlow<Result<AuthResult>?>(null)
    val registerState = _registerState.asStateFlow()


    fun login(username: String, password: String, isBiometric: Boolean) {
        addToRxLife(LoginRequest.login(username, password, object : RequestListener<AuthDto> {
            override fun onStart() {
                viewModelScope.launch {
                    _loginState.emitLoading(UiState.Loading.Type.DIALOG)
                }
            }

            override fun onSuccess(code: Int, data: AuthDto) {
                UserUtils.getInstance().login(data.toModel())

                viewModelScope.launch {
                    _loginState.emitSuccess(
                        AuthResult(
                            UserUtils.getInstance().loginUser,
                            username,
                            password,
                            isBiometric
                        )
                    )
                }
            }

            override fun onFailed(code: Int, msg: String) {
                UserUtils.getInstance().logout()
                viewModelScope.launch {
//                    _loginState.value = UiState.Error(msg,code)
                    _loginState.emitError(msg, code)
                }
            }

            override fun onError(handle: ExceptionHandle) {}

            override fun onFinish() {}
        }))
    }

    fun register(username: String, password: String, repassword: String) {
        addToRxLife(
            LoginRequest.register(
                username, password, repassword, object : RequestListener<AuthDto> {
                    override fun onStart() {
                        _loginState.emitLoading(UiState.Loading.Type.DIALOG)
                    }

                    override fun onSuccess(code: Int, data: AuthDto) {
                        UserUtils.getInstance().login(data.toModel())
                        viewModelScope.launch {
                            _registerState.emitSuccess(
                                AuthResult(
                                    UserUtils.getInstance().loginUser, username, password, false
                                )
                            )
                        }

                    }

                    override fun onFailed(code: Int, msg: String) {
                        UserUtils.getInstance().logout()
                        viewModelScope.launch {
                            _loginState.emitError(msg, code)
                        }
                    }

                    override fun onError(handle: ExceptionHandle) {}

                    override fun onFinish() {}
                })
        )
    }

}

data class AuthResult(
    val data: UserEntity, val userName: String, val pwd: String, val isBiometric: Boolean
)