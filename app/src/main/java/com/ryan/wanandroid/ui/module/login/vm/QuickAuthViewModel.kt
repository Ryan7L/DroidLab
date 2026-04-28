package com.ryan.wanandroid.ui.module.login.vm

import androidx.lifecycle.viewModelScope
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.base.mvvm.vm.UiState
import com.ryan.droidlab.utils.Base64Utils.decodeToBytes
import com.ryan.droidlab.utils.Base64Utils.decodeToString
import com.ryan.droidlab.utils.Base64Utils.encodeToBytes
import com.ryan.droidlab.utils.Base64Utils.encodeToString
import com.ryan.droidlab.utils.SPUtils
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.model.dto.AuthDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.UserEntity
import com.ryan.wanandroid.model.model.LoginInfoEntity
import com.ryan.wanandroid.http.request.LoginRequest
import com.ryan.wanandroid.utils.UserUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle
import javax.crypto.Cipher

class QuickAuthViewModel: BaseViewModel() {

    private val _loginEvent =
        MutableSharedFlow<Result<UserEntity>>()//createEvent<UiState<UserEntity>>(1)//MutableSharedFlow<Result<UserEntity>>()

    val loginEvent = _loginEvent.asSharedFlow()
    private val spUtils = SPUtils.newInstance("authInfo")

    val loginInfo: String
        get() = spUtils.get("loginInfo", "")
    val cipherIV: String
        get() = spUtils.get("cipherIV", "")

    fun encodeAndSaveLoginInfo(cipher: Cipher, loginInfoEntity: LoginInfoEntity?): Boolean {
        return if (loginInfoEntity == null || loginInfoEntity.isEmpty) {
            false
        } else try {
            val loginInfoStr = loginInfoEntity.toJson()
            val loginInfoBytes = encodeToBytes(loginInfoStr)
            val loginInfoEncodeBytes = cipher.doFinal(loginInfoBytes)
            val loginInfoEncodeStr = encodeToString(loginInfoEncodeBytes)
            val ivBytes = cipher.iv
            val ivStr = encodeToString(ivBytes)
            spUtils.save(SP_KEY_LOGIN_INFO, loginInfoEncodeStr)
            spUtils.save(SP_KEY_CIPHER_IV, ivStr)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun decodeLoginInfo(cipher: Cipher, loginInfoStr: String?): LoginInfoEntity? {
        return try {
            val loginInfoBytes = decodeToBytes(loginInfoStr)
            val loginInfoDecodedBytes = cipher.doFinal(loginInfoBytes)
            val loginInfoJson = decodeToString(loginInfoDecodedBytes)
            LoginInfoEntity.fromJson(loginInfoJson)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun login(username: String, password: String) {
        addToRxLife(LoginRequest.login(username, password, object : RequestListener<AuthDto> {
            override fun onStart() {
//                showLoadingDialog()
                viewModelScope.launch {
//                    _loginEvent.emit(UiState.Loading(UiState.Loading.Type.DIALOG))
                }
            }

            override fun onSuccess(code: Int, data: AuthDto) {
                UserUtils.getInstance().login(data.toModel())
                viewModelScope.launch {
//                    _loginEvent.emit(UiState.Success(UserUtils.getInstance().loginUser))
                    _loginEvent.emit(Result.success(UserUtils.getInstance().loginUser))
                }
            }

            override fun onFailed(code: Int, msg: String) {
                UserUtils.getInstance().logout()
                viewModelScope.launch {
//                    _loginEvent.emit(UiState.Error(msg, code))
                    _loginEvent.emit(Result.failure(Exception(msg)))
                }

            }

            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {
//                dismissLoadingDialog()
            }
        }))
    }

    companion object {
        private const val SP_KEY_LOGIN_INFO = "loginInfo"
        private const val SP_KEY_CIPHER_IV = "cipherIV"
    }
}