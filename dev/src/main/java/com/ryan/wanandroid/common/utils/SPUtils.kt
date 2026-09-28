package com.ryan.wanandroid.common.utils

import android.content.Context
import android.content.SharedPreferences
import com.ryan.dev.common.utils.AppManager

/**
 * 共享参数类
 *
 * 用法（Kotlin / Java 均兼容）：
 *   SPUtils.getInstance().save("key", "value")
 *   SPUtils.newInstance("name").get("key", "defaultValue")
 */
class SPUtils private constructor(sp: SharedPreferences) {
    
    private val sharedPreferences: SharedPreferences = sp
    
    companion object {
        
        private val context: Context
            get() = AppManager.app
        
        private const val DEFAULT_SP_NAME_SUFFIX = "_preferences"
        
        // 默认 SharedPreferences 懒加载单例
        private val defaultSp: SharedPreferences by lazy {
            context.getSharedPreferences(
                context.packageName + DEFAULT_SP_NAME_SUFFIX,
                Context.MODE_PRIVATE
            )
        }
        
        @JvmStatic
        fun newInstance(name: String): SPUtils {
            val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            return SPUtils(sp)
        }
        
        @JvmStatic
        fun getInstance(): SPUtils {
            return SPUtils(defaultSp)
        }
    }
    
    private val editor: SharedPreferences.Editor
        get() = sharedPreferences.edit()
    
    fun clear(): SPUtils {
        editor.clear().apply()
        return this
    }
    
    fun remove(keyword: String): SPUtils {
        editor.remove(keyword).apply()
        return this
    }
    
    fun <T> save(keyword: String, value: T?): SPUtils {
        val e = editor
        when (value) {
            null -> e.remove(keyword)
            is String -> e.putString(keyword, value)
            is Int -> e.putInt(keyword, value)
            is Boolean -> e.putBoolean(keyword, value)
            is Long -> e.putLong(keyword, value)
            is Float -> e.putFloat(keyword, value)
            else -> throw IllegalArgumentException(
                "Unsupported type: ${value::class.java.name}"
            )
        }
        e.apply()
        return this
    }
    
    @Suppress("UNCHECKED_CAST")
    fun <T> get(keyword: String, defValue: T): T {
        return when (defValue) {
            is String -> sharedPreferences.getString(keyword, defValue) as T
            is Int -> sharedPreferences.getInt(keyword, defValue) as T
            is Long -> sharedPreferences.getLong(keyword, defValue) as T
            is Float -> sharedPreferences.getFloat(keyword, defValue) as T
            is Boolean -> sharedPreferences.getBoolean(keyword, defValue) as T
            else -> defValue
        }
    }
    
    fun has(keyword: String): Boolean {
        return sharedPreferences.contains(keyword)
    }
}