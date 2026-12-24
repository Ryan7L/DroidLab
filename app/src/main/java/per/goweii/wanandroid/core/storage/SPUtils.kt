package per.goweii.wanandroid.core.storage

import android.content.Context
import android.content.SharedPreferences
import per.goweii.wanandroid.core.util.Utils

/**
 * 共享参数封装（原 `SPUtils.java` 的 Kotlin 化，保留 Java 调用兼容）。
 */
class SPUtils private constructor(private val sp: SharedPreferences) {

    private val editor: SharedPreferences.Editor get() = sp.edit()

    fun clear(): SPUtils {
        editor.clear().apply()
        return this
    }

    fun remove(keyword: String): SPUtils {
        editor.remove(keyword).apply()
        return this
    }

    fun <T> save(keyword: String, value: T): SPUtils {
        val editor = editor
        when (value) {
            null -> editor.remove(keyword).apply()
            is String -> editor.putString(keyword, value).apply()
            is Int -> editor.putInt(keyword, value).apply()
            is Boolean -> editor.putBoolean(keyword, value).apply()
            is Long -> editor.putLong(keyword, value).apply()
            is Float -> editor.putFloat(keyword, value).apply()
        }
        return this
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> get(keyword: String, defValue: T): T = when (defValue) {
        is String -> sp.getString(keyword, defValue) as T
        is Int -> sp.getInt(keyword, defValue) as T
        is Long -> sp.getLong(keyword, defValue) as T
        is Float -> sp.getFloat(keyword, defValue) as T
        is Boolean -> sp.getBoolean(keyword, defValue) as T
        else -> defValue
    }

    fun has(keyword: String): Boolean = sp.contains(keyword)

    companion object {
        private val defaultSp: SharedPreferences by lazy {
            Utils.getAppContext()
                .getSharedPreferences(Utils.getAppContext().packageName + "_preferences", Context.MODE_PRIVATE)
        }

        @JvmStatic
        fun newInstance(name: String): SPUtils =
            SPUtils(Utils.getAppContext().getSharedPreferences(name, Context.MODE_PRIVATE))

        @JvmStatic
        fun getInstance(): SPUtils = SPUtils(defaultSp)
    }
}
