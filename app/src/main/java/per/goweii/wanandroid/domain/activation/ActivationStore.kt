package per.goweii.wanandroid.domain.activation

import android.content.Context
import per.goweii.wanandroid.core.storage.SharedPrefsHelper

/**
 * 本地持久化激活记录（用户 ID 与激活码成对绑定，防止换号沿用旧激活态）。
 */
data class ActivationRecord(
    val userId: String,
    val code: String,
)

/**
 * 激活记录本地存储契约。
 */
interface ActivationStore {
    /** 读取本地激活记录；若记录缺失或任一关键字段为空白，返回 `null`。 */
    fun load(): ActivationRecord?

    /** 覆盖写入新的激活记录。 */
    fun save(record: ActivationRecord)

    /** 清空本地保存的所有激活记录。 */
    fun clear()
}

/**
 * 基于 [SharedPrefsHelper] 的激活记录持久化实现。
 */
class SharedPrefsActivationStore(
    context: Context,
    prefsName: String = PREFS_NAME,
) : ActivationStore {

    private val prefs = SharedPrefsHelper(context.applicationContext, prefsName)

    override fun load(): ActivationRecord? {
        val userId = prefs.getStringOrNull(KEY_USER_ID)?.takeIf { it.isNotBlank() } ?: return null
        val code = prefs.getStringOrNull(KEY_CODE)?.takeIf { it.isNotBlank() } ?: return null
        return ActivationRecord(userId = userId, code = code)
    }

    override fun save(record: ActivationRecord) {
        prefs.edit {
            putString(KEY_USER_ID, record.userId)
            putString(KEY_CODE, record.code)
        }
    }

    override fun clear() {
        prefs.clear()
    }

    companion object {
        private const val PREFS_NAME = "wanandroid_activation_prefs"
        private const val KEY_USER_ID = "activation_user_id"
        private const val KEY_CODE = "activation_code"
    }
}
