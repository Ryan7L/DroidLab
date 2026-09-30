package com.ryan.dev.utils.session

import com.ryan.dev.domain.model.AuthModel
import com.ryan.dev.utils.Prefs

/**
 * 登录会话持久化。独立 SP 文件，只负责会话字段的读写与清理。
 */
class UserSessionStore() {

    private val prefs = Prefs.named(SP_NAME)

    fun load(): AuthModel? {
        return prefs.getObjectOrNull<AuthModel>(KEY_USER)
    }

    fun save(model: AuthModel) {
        prefs.putObject(KEY_USER, model)
    }

    fun clear() {
        prefs.remove(KEY_USER)
    }

    private companion object {
        const val SP_NAME = "user_session"
        const val KEY_USER = "user_entity"
    }
}
