package com.ryan.wanandroid.feature.login.vm

import androidx.lifecycle.viewModelScope
import com.ryan.dev.common.base.BaseViewModel
import com.ryan.dev.common.base.eventSource
import com.ryan.dev.domain.model.AuthModel
import com.ryan.wanandroid.feature.login.LoginUseCase
import com.ryan.wanandroid.feature.login.QuickLoginStore
import kotlinx.coroutines.launch

/**
 * 密码登录 / 注册。
 *
 * 结果只携带 [AuthModel]（会话用户）；「是否开启快捷登录」是 UI 流程分支，
 * 由页面根据入口决定，不塞进结果。
 */
class AuthViewModel : BaseViewModel() {

    val loginEvent = eventSource<Result<AuthModel>>()

    val registerEvent = eventSource<Result<AuthModel>>()

    /** 是否已开启快捷登录，用于登录成功后决定是否再引导。 */
    val isQuickLoginEnabled: Boolean get() = QuickLoginStore.isEnabled

    fun login(username: String, password: String) {
        viewModelScope.launch {
            loginEvent.send(LoginUseCase.login(username, password))
        }
    }

    fun register(username: String, password: String, repassword: String) {
        viewModelScope.launch {
            registerEvent.send(LoginUseCase.register(username, password, repassword))
        }
    }
}
