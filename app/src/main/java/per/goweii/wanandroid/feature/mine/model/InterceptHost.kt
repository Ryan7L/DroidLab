package per.goweii.wanandroid.feature.mine.model

import kotlinx.serialization.Serializable

/**
 * 网页域名黑/白名单配置项（按 [host] 判等，字段名兼容旧版 SP JSON 缓存）。
 */
@Serializable
class InterceptHost(
    var host: String = "",
    var custom: Boolean = false,
    var enable: Boolean = true,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InterceptHost) return false
        return host == other.host
    }

    override fun hashCode(): Int = host.hashCode()
}
