package per.goweii.wanandroid.core.web.reader.discussion

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 问答阅读锚点存储（按 `questionId` 保存上次阅读的 `answerId` 与相对偏移，LRU 上限 100 条）。
 *
 * 与通用文章百分比进度分离：回答增删、排序变化或楼内回复展开时，按回答 ID 恢复更准确。
 */
class WanDiscussionAnchorStore(
    private val storage: Storage,
) {
    interface Storage {
        fun readRaw(): String?
        fun writeRaw(raw: String)
    }

    constructor(context: Context) : this(SharedPrefsStorage(context.applicationContext))

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()

    fun load(questionId: Int): DiscussionAnchor? {
        if (questionId <= 0) return null
        synchronized(lock) {
            val entries = decodeEntries()
            val hit = entries[questionId] ?: return null
            return DiscussionAnchor(hit.answerId, hit.offsetPx)
        }
    }

    fun save(questionId: Int, anchor: DiscussionAnchor) {
        if (questionId <= 0 || anchor.answerId <= 0) return
        synchronized(lock) {
            val entries = decodeEntries()
            entries.remove(questionId)
            entries[questionId] = AnchorRecord(
                questionId = questionId,
                answerId = anchor.answerId,
                offsetPx = anchor.offsetPx.coerceAtLeast(0),
            )
            while (entries.size > MAX_ENTRIES) {
                val oldest = entries.keys.firstOrNull() ?: break
                entries.remove(oldest)
            }
            val encoded = json.encodeToString(entries.values.toList())
            storage.writeRaw(encoded)
        }
    }

    /** 清除指定问答的已保存锚点（用户主动滚回题干顶部）。 */
    fun clear(questionId: Int) {
        if (questionId <= 0) return
        synchronized(lock) {
            val entries = decodeEntries()
            if (entries.remove(questionId) != null) {
                storage.writeRaw(json.encodeToString(entries.values.toList()))
            }
        }
    }

    private fun decodeEntries(): LinkedHashMap<Int, AnchorRecord> {
        val raw = storage.readRaw().orEmpty()
        val result = LinkedHashMap<Int, AnchorRecord>()
        if (raw.isBlank()) return result
        val list = runCatching { json.decodeFromString<List<AnchorRecord>>(raw) }.getOrDefault(emptyList())
        for (item in list) {
            if (item.questionId > 0 && item.answerId > 0) {
                result[item.questionId] = item
            }
        }
        return result
    }

    @Serializable
    private data class AnchorRecord(
        val questionId: Int,
        val answerId: Int,
        val offsetPx: Int = 0,
    )

    private class SharedPrefsStorage(context: Context) : Storage {
        private val prefs: SharedPreferences =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        override fun readRaw(): String? = prefs.getString(KEY_ANCHORS, null)

        override fun writeRaw(raw: String) {
            prefs.edit { putString(KEY_ANCHORS, raw) }
        }
    }

    companion object {
        private const val PREFS_NAME = "wan_discussion_anchors"
        private const val KEY_ANCHORS = "anchors_json"
        internal const val MAX_ENTRIES = 100
    }
}
