package com.ryan.dev.utils.session

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.ryan.wanandroid.model.UserEntity

/**
 * 登录会话持久化。独立 SP 文件，只负责会话字段的读写与清理。
 */
class UserSessionStore(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences(SP_NAME, Context.MODE_PRIVATE)

    private val gson = Gson()

    fun load(): UserEntity? {
        val json = sp.getString(KEY_USER, null)?.takeIf { it.isNotEmpty() } ?: return null
        return try {
            gson.fromJson(json, UserEntity::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun save(entity: UserEntity) {
        sp.edit().putString(KEY_USER, gson.toJson(entity)).apply()
    }

    fun clear() {
        sp.edit().remove(KEY_USER).apply()
    }

    private companion object {
        const val SP_NAME = "user_session"
        const val KEY_USER = "user_entity"
    }
}
