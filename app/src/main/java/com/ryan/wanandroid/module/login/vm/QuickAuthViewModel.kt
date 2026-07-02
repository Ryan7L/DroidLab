package com.ryan.wanandroid.module.login.vm

import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.common.ext.decodeBase64ToBytes
import com.ryan.devdroid.common.ext.decodeBase64ToString
import com.ryan.devdroid.common.ext.encodeBase64ToBytes
import com.ryan.devdroid.common.ext.encodeBase64ToString
import com.ryan.devdroid.common.utils.SPUtils
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.http.RequestListener
import com.ryan.wanandroid.module.login.model.LoginBean
import com.ryan.wanandroid.module.login.model.LoginInfoEntity
import com.ryan.wanandroid.module.login.model.LoginRequest
import com.ryan.wanandroid.module.login.model.UserEntity
import com.ryan.wanandroid.utils.UserUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import per.goweii.rxhttp.request.exception.ExceptionHandle
import javax.crypto.Cipher

class QuickAuthViewModel : BaseViewModel() {
    
    private val _loginEvent = MutableSharedFlow<Result<UserEntity>>()
    
    val loginEvent = _loginEvent.asSharedFlow()
    private val spUtils = SPUtils.newInstance("authInfo")
    
    val loginInfo: String
        get() = spUtils.get(SP_KEY_LOGIN_INFO, "")
    val cipherIV: String
        get() = spUtils.get(SP_KEY_CIPHER_IV, "")
    
    fun encodeAndSaveLoginInfo(cipher: Cipher, loginInfoEntity: LoginInfoEntity?): Boolean {
        return if (loginInfoEntity == null || loginInfoEntity.isEmpty) {
            false
        } else try {
            val loginInfoStr = loginInfoEntity.toJson()
            loginInfoStr.encodeToByteArray()
            val loginInfoBytes = loginInfoStr.encodeBase64ToBytes()
            val loginInfoEncodeBytes = cipher.doFinal(loginInfoBytes)
            val loginInfoEncodeStr = loginInfoEncodeBytes.encodeBase64ToString()
            val ivBytes = cipher.iv
            val ivStr = ivBytes.encodeBase64ToString()
            spUtils.save(SP_KEY_LOGIN_INFO, loginInfoEncodeStr)
            spUtils.save(SP_KEY_CIPHER_IV, ivStr)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
    
    /**
     * 清除本地保存的快捷登录加密信息（登录信息密文 + IV）。
     *
     * 调用时机：密钥被系统标记为永久失效（通常因为用户在系统设置中新增/删除了指纹或人脸录入）。此时本地保存的密文已无法
     * 再被解密，必须清空，否则下次快捷登录会持续尝试用失效密钥解密并失败。
     */
    fun clearSavedLoginInfo() {
        spUtils.remove(SP_KEY_LOGIN_INFO)
        spUtils.remove(SP_KEY_CIPHER_IV)
    }
    
    fun decodeLoginInfo(cipher: Cipher, loginInfoStr: String?): LoginInfoEntity? {
        return try {
            val loginInfoBytes = loginInfoStr?.decodeBase64ToBytes()
            val loginInfoDecodedBytes = cipher.doFinal(loginInfoBytes)
            val loginInfoJson = loginInfoDecodedBytes.decodeBase64ToString()
            LoginInfoEntity.fromJson(loginInfoJson)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    fun login(username: String, password: String) {
        addToRxLife(LoginRequest.login(username, password, object : RequestListener<LoginBean> {
            override fun onStart() {
                showLoadingDialog()
            }
            
            override fun onSuccess(code: Int, data: LoginBean) {
                UserUtils.getInstance().login(data)
                viewModelScope.launch {
                    _loginEvent.emit(Result.success(UserUtils.getInstance().loginUser))
                }
            }
            
            override fun onFailed(code: Int, msg: String) {
                UserUtils.getInstance().logout()
                viewModelScope.launch {
                    _loginEvent.emit(Result.failure(Exception(msg)))
                }
                
            }
            
            override fun onError(handle: ExceptionHandle) {}
            override fun onFinish() {
                dismissLoadingDialog()
            }
        }))
    }
    
    companion object {
        private const val SP_KEY_LOGIN_INFO = "loginInfo"
        private const val SP_KEY_CIPHER_IV = "cipherIV"
    }
}