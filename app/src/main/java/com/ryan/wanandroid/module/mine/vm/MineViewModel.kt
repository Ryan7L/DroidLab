package com.ryan.wanandroid.module.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.mine.model.MineRequest
import com.ryan.wanandroid.module.mine.model.UserInfoBean
import com.ryan.wanandroid.utils.UserUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle
class MineViewModel: BaseViewModel() {

    private val _userInfoState = MutableStateFlow<Result<UserInfoBean>?>(null)
    private val _unreadMsgCountState = MutableStateFlow(0)

    val userInfoState = _userInfoState.asStateFlow()
    val unreadMsgCountState = _unreadMsgCountState.asStateFlow()

    /**
     * 退出登录：清空所有状态
     */
    fun logout(){
        viewModelScope.launch {
            _userInfoState.value = null
            _unreadMsgCountState.value = 0
        }
    }

    fun getUserInfo() {
        addToRxLife(MineRequest.getUserInfo(object : RequestListener<UserInfoBean> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: UserInfoBean?) {
                viewModelScope.launch {
                    if (data != null) {
                        _userInfoState.value = Result.success(data)
                    } else {
                        _userInfoState.value = Result.failure(Exception("data is null"))
                    }
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _userInfoState.value = Result.failure(Exception(msg))
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }

    fun getMessageUnreadCount() {
        if (!UserUtils.getInstance().isLogin()) {
            viewModelScope.launch {
                _unreadMsgCountState.value = 0
            }
            return
        }

        addToRxLife(MineRequest.getMessageUnreadCount(object : RequestListener<Int> {
            override fun onStart() {}

            override fun onSuccess(code: Int, data: Int?) {
                viewModelScope.launch {
                    _unreadMsgCountState.value = data ?: 0
                }
            }

            override fun onFailed(code: Int, msg: String) {
                viewModelScope.launch {
                    _unreadMsgCountState.value = 0
                }
            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {}
        }))
    }
}