package per.goweii.wanandroid.utils

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import per.goweii.wanandroid.feature.mine.model.HostEntity

/**
 * 域名拦截黑白名单 JSON 编解码器（`kotlinx.serialization`，兼容旧 Gson 字段结构）。
 */
internal object HostEntityCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Serializable
    private data class HostDto(
        val host: String = "",
        val custom: Boolean = false,
        val enable: Boolean = true,
    )

    @JvmStatic
    fun decode(raw: String?): List<HostEntity>? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            json.decodeFromString<List<HostDto>>(raw).map { dto ->
                HostEntity(dto.host, dto.custom).apply { isEnable = dto.enable }
            }
        }.getOrNull()
    }

    @JvmStatic
    fun encode(hosts: List<HostEntity>): String {
        val dtos = hosts.map { HostDto(host = it.host.orEmpty(), custom = it.isCustom, enable = it.isEnable) }
        return json.encodeToString(dtos)
    }
}
