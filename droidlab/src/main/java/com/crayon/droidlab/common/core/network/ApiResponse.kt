package com.crayon.droidlab.common.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 统一服务端响应包装类
 *
 * [新增] 补全了原框架缺失的响应解包层。
 *
 * 大多数服务端会将业务数据包在统一结构中返回，例如：
 * ```json
 * { "code": 0, "message": "ok", "data": { ... } }
 * ```
 * 此类将该结构建模，配合 [unwrap] 扩展函数可在协程中自动解包，
 * 业务错误会被转换为 [ApiException] 抛出，上层只需处理成功数据。
 *
 * 使用示例（Retrofit 接口定义）：
 * ```kotlin
 * @GET("user/info")
 * suspend fun getUserInfo(): ApiResponse<UserInfo>
 * ```
 *
 * 使用示例（调用层）：
 * ```kotlin
 * val userInfo = userService.getUserInfo().unwrap()
 * ```
 *
 * @param T 实际业务数据类型
 * @param code    业务状态码，0 或 200（取决于服务端约定）表示成功
 * @param message 服务端返回的描述信息
 * @param data    业务数据，失败时可能为 null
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

/**
 * 解包扩展函数：将 [ApiResponse] 转换为业务数据或抛出 [ApiException]
 *
 * - 业务成功且 data 非空：直接返回 data
 * - 业务成功但 data 为空：抛出 [ApiException]（code = -1）
 * - 业务失败：将服务端 code + message 封装为 [ApiException] 抛出
 *
 * 配合协程 try/catch 或 Flow.catch 使用，上层无需关心响应结构：
 * ```kotlin
 * try {
 *     val userInfo = userService.getUserInfo().unwrap()
 *     // 处理成功数据
 * } catch (e: ApiException) {
 *     // 统一处理业务错误
 * }
 * ```
 */
fun <T> ApiResponse<T>.unwrap(): T {
    if (!isSuccess) {
        throw ApiException(code, message)
    }
    return data ?: throw ApiException(-1, "Response data is null")
}

/**
 * 带默认值的安全解包：data 为 null 时返回 defaultValue，不抛出异常
 *
 * 适用于列表等允许为空的场景：
 * ```kotlin
 * val list = response.unwrapOrDefault(emptyList())
 * ```
 */
fun <T> ApiResponse<T>.unwrapOrDefault(defaultValue: T): T {
    if (!isSuccess) {
        throw ApiException(code, message)
    }
    return data ?: defaultValue
}