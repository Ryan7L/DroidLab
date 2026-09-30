package com.ryan.dev.common.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 统一服务端响应包装类。
 *
 * 大多数服务端会将业务数据包在统一结构中返回，例如：
 * ```json
 * { "code": 0, "message": "ok", "data": { ... } }
 * ```
 *
 * ## 解包约定
 *
 * 项目内**只走一条路径**：`toWanResponse()` → `BaseRepository.execute()`，
 * 由仓库层判业务码并收敛为 `Result<T>`。不要再使用 throw 风格的 unwrap。
 *
 * ```kotlin
 * suspend fun getUserInfo() = execute {
 *     userService.getUserInfo().toWanResponse()
 * }
 * ```
 *
 * @param T     实际业务数据类型
 * @param code  业务状态码，0 表示成功
 * @param message 服务端返回的描述信息
 * @param data  业务数据，失败时可能为 null
 */
@Serializable
data class ApiResponse<T>(
    @SerialName("code") val code: Int = 0,
    @SerialName("message") val message: String? = null,
    @SerialName("data") val data: T? = null
) {
    /** 是否业务成功（可根据项目实际约定修改判断条件） */
    val isSuccess: Boolean get() = code == SUCCESS_CODE

    companion object {
        /** 业务成功码，按实际项目约定修改 */
        const val SUCCESS_CODE = 0
    }
}
