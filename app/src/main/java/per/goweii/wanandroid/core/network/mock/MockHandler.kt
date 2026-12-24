package per.goweii.wanandroid.core.network.mock

import okhttp3.Request
import okhttp3.Response

/**
 * 单个接口 Mock 处理器。
 */
interface MockHandler {

    /** 判断该处理器是否拦截当前请求。 */
    fun match(request: Request): Boolean

    /** 构造模拟响应（仅在 [match] 返回 true 时调用）。 */
    fun response(request: Request): Response
}
