package per.goweii.wanandroid.data.local

import android.content.Context
import kotlinx.serialization.json.Json
import per.goweii.wanandroid.core.network.NetworkConfig
import per.goweii.wanandroid.core.storage.SharedPrefsStore

/**
 * 搜索历史本地存储接口（纯接口便于 JVM 单测替换为内存实现）。
 */
interface SearchHistoryStore {
    fun getHistory(): List<String>
    fun saveHistory(history: List<String>)
}

/**
 * 基于 [SharedPrefsStore] + `kotlinx.serialization` 的搜索历史实现。
 * 沿用旧版 `search_history` / `KEY_HISTORY` 键名与 JSON 字符串数组格式，确保老用户历史记录无损衔接。
 */
class SharedPrefsSearchHistoryStore(
    context: Context,
    private val json: Json = NetworkConfig.DEFAULT_JSON,
) : SearchHistoryStore {
    
    private val prefs = SharedPrefsStore(context.applicationContext, SP_NAME)
    
    override fun getHistory(): List<String> {
        val raw =
            prefs.getStringOrNull(KEY_HISTORY)?.takeIf { it.isNotBlank() } ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<String>>(raw)
        }.getOrElse {
            prefs.clear()
            emptyList()
        }
    }
    
    override fun saveHistory(history: List<String>) {
        if (history.isEmpty()) {
            prefs.clear()
            return
        }
        prefs.putString(KEY_HISTORY, json.encodeToString(history))
    }
    
    private companion object {
        const val SP_NAME = "search_history"
        const val KEY_HISTORY = "KEY_HISTORY"
    }
}
