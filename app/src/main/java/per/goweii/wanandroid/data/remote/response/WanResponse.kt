package per.goweii.wanandroid.data.remote.response

import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.network.error.ApiException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * WanAndroid 开放 API 统一响应包装体。
 *
 * ```json
 * {
 *     "data": {},
 *     "errorCode": 0,
 *     "errorMsg": ""
 * }
 * ```
 *
 * 注意：当服务端返回未登录（`errorCode == -1001`）或部分业务失败响应时，
 * 响应 JSON 中会完全省略 `data` 字段（如 `{"errorCode":-1001,"errorMsg":"请先登录！"}`），
 * 因此 [data] 必须带有默认值 `null` 以避免 `kotlinx.serialization` 抛出 `MissingFieldException`。
 */
@Serializable
data class WanResponse<T>(
    val data: T? = null,
    @SerialName("errorCode") val code: Int = UNKNOWN_ERROR_CODE,
    @SerialName("errorMsg") val message: String = "",
) {
    val isSuccess: Boolean
        get() = code == SUCCESS_CODE

    val isAuthExpired: Boolean
        get() = code == AUTH_EXPIRED_CODE

    /**
     * 校验业务码成功并返回非空 [data]；失败或数据为空时抛出 [ApiException]。
     */
    fun requireData(): T {
        checkSuccess()
        return data ?: throw ApiException(
            code = code,
            displayMessage = message.ifBlank { "服务端返回数据为空" },
        )
    }

    /**
     * 仅校验业务码成功（适用于 `data == null` 的操作类接口，如收藏、退出登录等）。
     */
    fun checkSuccess() {
        if (!isSuccess) {
            throw ApiException(code = code, displayMessage = message)
        }
    }

    /**
     * 转换为 [AppResult]，适用于需要非空 [data] 的查询/提交接口。
     */
    fun toAppResult(): AppResult<T> = if (isSuccess && data != null) {
        AppResult.Success(data)
    } else {
        val apiException = ApiException(
            code = if (isSuccess) UNKNOWN_ERROR_CODE else code,
            displayMessage = message.ifBlank { if (isSuccess) "服务端返回数据为空" else "请求失败（错误码：$code）" },
        )
        AppResult.Error(message = apiException.displayMessage, code = apiException.code, throwable = apiException)
    }

    companion object {
        /** 业务成功码。 */
        const val SUCCESS_CODE = 0

        /** 通用未知错误码（字段缺失或成功响应但 `data == null` 时使用）。 */
        const val UNKNOWN_ERROR_CODE = -1

        /** 未登录或登录态 Cookie 已失效错误码，触发登录门禁与会话清理。 */
        const val AUTH_EXPIRED_CODE = -1001
    }
}

/**
 * 适用于服务端成功时返回 `{"data": null, "errorCode": 0, "errorMsg": ""}` 的操作类接口。
 */
fun WanResponse<Unit>.toUnitResult(): AppResult<Unit> = if (isSuccess) {
    AppResult.Success(Unit)
} else {
    val apiException = ApiException(code = code, displayMessage = message)
    AppResult.Error(message = apiException.displayMessage, code = apiException.code, throwable = apiException)
}
