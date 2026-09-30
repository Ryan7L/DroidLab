package com.ryan.wanandroid.feature.login

import com.ryan.dev.utils.Prefs

/**
 * 快捷登录密文本地存取（凭据密文 + IV）。
 * Auth / QuickAuth 两侧共用，避免 SP 键值散落。
 */
object QuickLoginStore {
    
    
    private val prefs = Prefs.named("authInfo")
    val cipherText: String
        get() = prefs.getString(KEY_LOGIN_INFO)
    
    val cipherIV: String
        get() = prefs.getString(KEY_CIPHER_IV)
    
    val isEnabled: Boolean
        get() = cipherText.isNotEmpty() && cipherIV.isNotEmpty()
    
    fun save(cipherText: String, cipherIV: String) {
        prefs.putAll(KEY_LOGIN_INFO to cipherText, KEY_CIPHER_IV to cipherIV)
    }
    
    fun clear() {
        prefs.remove(KEY_LOGIN_INFO)
        prefs.remove(KEY_CIPHER_IV)
    }
    
    private const val KEY_LOGIN_INFO = "loginInfo"
    private const val KEY_CIPHER_IV = "cipherIV"
}
