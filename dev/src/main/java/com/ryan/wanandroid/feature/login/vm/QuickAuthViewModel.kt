package com.ryan.wanandroid.feature.login.vm

import androidx.lifecycle.viewModelScope
import com.ryan.dev.common.base.BaseViewModel
import com.ryan.dev.common.base.eventSource
import com.ryan.dev.domain.model.AuthModel
import com.ryan.dev.domain.model.LoginCredentials
import com.ryan.wanandroid.common.ext.decodeBase64ToBytes
import com.ryan.wanandroid.common.ext.decodeBase64ToString
import com.ryan.wanandroid.common.ext.encodeBase64ToBytes
import com.ryan.wanandroid.common.ext.encodeBase64ToString
import com.ryan.wanandroid.feature.login.LoginUseCase
import com.ryan.wanandroid.feature.login.QuickLoginStore
import kotlinx.coroutines.launch
import javax.crypto.Cipher

/**
 * 快捷登录：本地只保存凭据密文，解锁后走 [LoginUseCase] 完成登录。
 */
class QuickAuthViewModel : BaseViewModel() {

    val loginEvent = eventSource<Result<AuthModel>>()

    val isQuickLoginEnabled: Boolean get() = QuickLoginStore.isEnabled

    fun encodeAndSaveLoginInfo(cipher: Cipher, credentials: LoginCredentials?): Boolean {
        if (credentials == null || credentials.isEmpty) return false
        return try {
            val plainBytes = credentials.toJson().encodeToByteArray()
            val encodeBytes = cipher.doFinal(plainBytes)
            QuickLoginStore.save(encodeBytes.encodeBase64ToString(), cipher.iv.encodeBase64ToString())
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * 清除本地保存的快捷登录加密信息（凭据密文 + IV）。
     *
     * 调用时机：密钥被系统标记为永久失效（通常因为用户在系统设置中新增/删除了指纹或人脸录入）。
     */
    fun clearSavedLoginInfo() {
        QuickLoginStore.clear()
    }

    fun decodeLoginInfo(cipher: Cipher, loginInfoStr: String?): LoginCredentials? {
        return try {
            val encodeBytes = loginInfoStr?.decodeBase64ToBytes() ?: return null
            val plain = cipher.doFinal(encodeBytes).decodeBase64ToString()
            LoginCredentials.fromJson(plain)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun login(username: String, password: String) {
        viewModelScope.launch {
            loginEvent.send(LoginUseCase.login(username, password))
        }
    }
}
