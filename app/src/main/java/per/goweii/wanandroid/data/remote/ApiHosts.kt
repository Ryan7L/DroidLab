package per.goweii.wanandroid.data.remote

/**
 * 项目内所有外部服务的域名标识（供 `RetrofitClient` 路由）、基础地址与 Token 头常量。
 */
object ApiHosts {
    /** WanAndroid 官方开放 API。 */
    const val WAN_ANDROID = "wanandroid"
    const val WAN_ANDROID_BASE_URL = "https://www.wanandroid.com/"

    /** 今日诗词 API 及 `TokenInterceptor` 所需的 Host / 请求头 / Token 存储键。 */
    const val POETRY = "poetry"
    const val POETRY_BASE_URL = "https://v2.jinrishici.com/"
    const val POETRY_HOST = "v2.jinrishici.com"
    const val POETRY_TOKEN_HEADER = "X-User-Token"
    const val POETRY_TOKEN_NAME = "poetry"

    /** 每日热点新闻聚合第三方 API（Orz News）。 */
    const val TRENDING = "trending"
    const val TRENDING_BASE_URL = "https://news.orz.ai/api/v1/"

    /** 开发者远程静态 JSON 配置仓库（Gitee Raw）。 */
    const val DEVELOPER = "developer"
    const val DEVELOPER_BASE_URL =
        "https://raw.giteeusercontent.com/li-2931378099/DroidLabServer/raw/main/"
}
