package per.goweii.wanandroid.core.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * 传统 SharedPreferences 轻量封装类。
 *
 * 适用场景：必须在主线程同步读取的极轻量键值（如冷启动前同步读取主题色覆盖层 / 夜间模式缓存，或旧数据迁移）；
 * 常规业务设置请优先使用异步响应式的 [AppSettingsDataStore]。
 * 写入方法默认 `commit = false`（异步 `apply()`）；仅在进程即将退出等需同步落盘场景传 `commit = true`。
 */
class SharedPrefsHelper(
    context: Context,
    name: String = DEFAULT_PREFS_NAME,
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    fun getString(key: String, defaultValue: String = ""): String =
        prefs.getString(key, defaultValue) ?: defaultValue

    fun getStringOrNull(key: String): String? =
        prefs.getString(key, null)

    fun putString(key: String, value: String?, commit: Boolean = false) {
        prefs.edit(commit = commit) { putString(key, value) }
    }

    fun getInt(key: String, defaultValue: Int = 0): Int =
        prefs.getInt(key, defaultValue)

    fun putInt(key: String, value: Int, commit: Boolean = false) {
        prefs.edit(commit = commit) { putInt(key, value) }
    }

    fun getLong(key: String, defaultValue: Long = 0L): Long =
        prefs.getLong(key, defaultValue)

    fun putLong(key: String, value: Long, commit: Boolean = false) {
        prefs.edit(commit = commit) { putLong(key, value) }
    }

    fun getFloat(key: String, defaultValue: Float = 0f): Float =
        prefs.getFloat(key, defaultValue)

    fun putFloat(key: String, value: Float, commit: Boolean = false) {
        prefs.edit(commit = commit) { putFloat(key, value) }
    }

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean =
        prefs.getBoolean(key, defaultValue)

    fun putBoolean(key: String, value: Boolean, commit: Boolean = false) {
        prefs.edit(commit = commit) { putBoolean(key, value) }
    }

    /**
     * 返回防御性拷贝，避免直接修改 SharedPreferences 内部缓存的 Set 实例。
     */
    fun getStringSet(key: String, defaultValue: Set<String> = emptySet()): Set<String> =
        prefs.getStringSet(key, null)?.toSet() ?: defaultValue

    fun putStringSet(key: String, value: Set<String>, commit: Boolean = false) {
        prefs.edit(commit = commit) { putStringSet(key, value.toSet()) }
    }

    fun contains(key: String): Boolean = prefs.contains(key)

    fun edit(
        commit: Boolean = false,
        action: SharedPreferences.Editor.() -> Unit,
    ) {
        prefs.edit(commit = commit, action = action)
    }

    fun remove(key: String, commit: Boolean = false) {
        prefs.edit(commit = commit) { remove(key) }
    }

    fun clear(commit: Boolean = false) {
        prefs.edit(commit = commit) { clear() }
    }

    companion object {
        const val DEFAULT_PREFS_NAME = "wanandroid_shared_prefs"
    }
}
