package com.ryan.dev.common.network

/**
 * 网络请求异常封装类
 *
 * 将业务层错误（服务器返回的错误码和错误信息）统一封装为 Throwable，
 * 便于在协程或 RxJava 的错误处理链中统一捕获和处理。
 *
 * @param code           业务错误码（由服务端定义，如 401、403、500 等）
 * @param displayMessage 展示给用户的友好提示信息
 * @param message        内部调试用的原始错误信息（可选，默认与 displayMessage 相同）
 */
class ApiException : Throwable {

    val code: Int
    val displayMessage: String

    /**
     * 简化构造：内部 message 与 displayMessage 相同
     */
    constructor(code: Int, displayMessage: String?) : super(displayMessage) {
        this.code = code
        this.displayMessage = displayMessage ?: "Unknown error"
    }

    /**
     * 完整构造：区分内部 message 与展示给用户的 displayMessage
     *
     * @param message        内部调试信息（会传入 Throwable.message）
     * @param displayMessage 用户可见的友好提示
     */
    constructor(code: Int, message: String?, displayMessage: String?) : super(message) {
        this.code = code
        this.displayMessage = displayMessage ?: message ?: "Unknown error"
    }

    override fun toString(): String {
        return "ApiException(code=$code, displayMessage='$displayMessage', message='$message')"
    }
}

/**
 * 业务语义异常基类。
 *
 * 与 [ApiException]（服务端 code ≠ 0）区分：这类异常在发起请求前
 * 或编排过程中产生，携带可分支的类型而非纯字符串。
 */
sealed class BusinessException(message: String) : Exception(message) {

    /** 未登录 */
    class NotLoggedIn : BusinessException("未登录")

    /** 不在内测名单内 */
    class NotBetaUser : BusinessException("当前用户不在测试名单内")
}