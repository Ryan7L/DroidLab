package per.goweii.wanandroid.core.config

import kotlinx.serialization.json.Json
import per.goweii.wanandroid.feature.mine.model.InterceptHost

/**
 * 域名拦截黑白名单 JSON 编解码器（直接序列化 [InterceptHost]，兼容旧版字段结构）。
 */
internal object InterceptHostCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @JvmStatic
    fun decode(raw: String?): List<InterceptHost>? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            json.decodeFromString<List<InterceptHost>>(raw)
        }.getOrNull()
    }

    @JvmStatic
    fun encode(hosts: List<InterceptHost>): String {
        return json.encodeToString(hosts)
    }
}
