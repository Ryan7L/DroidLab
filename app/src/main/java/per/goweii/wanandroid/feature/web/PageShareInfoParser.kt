package per.goweii.wanandroid.feature.web

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** 从页面 DOM 提取到的分享信息：当前 URL、图片列表、标题、描述。 */
data class PageShareInfo(
    val url: String,
    val covers: List<String>,
    val title: String,
    val desc: String,
)

/**
 * 解析 WebView `evaluateJavascript` 回调来的分享信息 JSON 字符串。
 *
 * 回调参数本身是 JSON 编码的字符串（如 `"{\"title\":...}"`），先解一层再读字段；
 * 标题为空时回退到 [fallbackTitle]，解析失败返回标题回退、空描述与空图片列表。
 */
internal object PageShareInfoParser {
    private val json = Json { isLenient = true }
    
    fun parse(raw: String, url: String, fallbackTitle: String): PageShareInfo {
        val parsed: JsonObject? = runCatching {
            val jsonText = json.parseToJsonElement(raw).jsonPrimitive.content
            json.parseToJsonElement(jsonText).jsonObject
        }.getOrNull()
        
        val title =
            parsed?.get("title")?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
                ?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val desc = parsed?.get("desc")?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
            .orEmpty()
        val covers = buildList {
            val arr = parsed?.get("covers") as? JsonArray ?: return@buildList
            for (el in arr) {
                val src = runCatching { el.jsonPrimitive.content }.getOrNull().orEmpty()
                if (src.isNotBlank()) add(src)
            }
        }
        return PageShareInfo(url = url, covers = covers, title = title, desc = desc)
    }
}
