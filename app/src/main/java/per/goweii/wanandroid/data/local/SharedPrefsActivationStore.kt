package per.goweii.wanandroid.data.local

import android.content.Context
import per.goweii.wanandroid.core.storage.SharedPrefsHelper
import per.goweii.wanandroid.domain.activation.ActivationRecord
import per.goweii.wanandroid.domain.activation.ActivationStore

/**
 * 基于 [SharedPrefsHelper] 的激活记录持久化实现（文件名、键名保持不变以读取旧记录）。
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
