package per.goweii.wanandroid.core.web.reader.rules

import android.content.Context
import androidx.core.content.edit
import per.goweii.wanandroid.data.remote.dto.developer.ReaderRuleDto
import kotlinx.serialization.json.Json

/**
 * 本地持久化的远程阅读规则快照。
 *
 * @property rules 最近一次成功下载的规则 DTO 列表。
 * @property fetchedAt 规则成功拉取时的时间戳（毫秒）。
 */
data class CachedRemoteRules(
    val rules: List<ReaderRuleDto>,
    val fetchedAt: Long,
)

/**
 * 动态阅读规则本地快照。网络不可用时仍使用最近一次成功下发的规则。
 */
class WanReaderRuleStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** 读取本地规则快照；缺失、时间戳非法或 JSON 损坏时返回 `null`。 */
    fun load(): CachedRemoteRules? {
        val fetchedAt = preferences.getLong(KEY_FETCHED_AT, 0L)
        val rawRulesJson = preferences.getString(KEY_RULES, null)
        if (fetchedAt <= 0L || rawRulesJson.isNullOrBlank()) return null
        val rules = runCatching {
            json.decodeFromString<List<ReaderRuleDto>>(rawRulesJson)
        }.getOrNull() ?: return null
        return CachedRemoteRules(rules = rules, fetchedAt = fetchedAt)
    }

    /** 持久化最新拉取到的远程规则及其拉取时间戳（毫秒）。 */
    fun save(rules: List<ReaderRuleDto>, fetchedAt: Long) {
        preferences.edit {
            putString(KEY_RULES, json.encodeToString(rules))
                .putLong(KEY_FETCHED_AT, fetchedAt)
        }
    }

    /** 清空本地规则缓存，恢复仅依赖内置规则的状态。 */
    fun clear() {
        preferences.edit { clear() }
    }

    private companion object {
        const val PREFERENCES_NAME = "wan_reader_remote_rules"
        const val KEY_RULES = "rules"
        const val KEY_FETCHED_AT = "fetched_at"
    }
}
