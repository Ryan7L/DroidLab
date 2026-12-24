package per.goweii.wanandroid.data.remote.response

import per.goweii.wanandroid.core.network.error.BusinessException

/**
 * 未登录或会话已失效业务异常（与 WanAndroid `-1001` 错误码对齐）。
 */
class NotLoggedInException(
    message: String = "请先登录",
) : BusinessException(
    displayMessage = message,
    code = WanResponse.AUTH_EXPIRED_CODE,
)

/**
 * 非内测用户异常（内测灰度准入校验未命中白名单时抛出）。
 */
class NotBetaUserException(
    message: String = "当前用户不在测试名单内",
) : BusinessException(displayMessage = message)
