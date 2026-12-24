package per.goweii.wanandroid.data.remote.response

import kotlinx.serialization.Serializable

/**
 * 开发者静态配置服务响应体（`code == 0` 表示成功，默认 `-1` 表示未成功或字段缺失）。
 */
@Serializable
data class DevResponse<T>(
    val code: Int = -1,
    val data: T? = null,
    val msg: String = "",
) {
    /** 是否成功（业务码为 `0`）。 */
    val isSuccess: Boolean
        get() = code == 0
}
