package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.network.NetworkConfig
import per.goweii.wanandroid.core.network.error.ApiException
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.network.token.TokenManager
import per.goweii.wanandroid.data.remote.ApiHosts
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.api.PoetryApi
import per.goweii.wanandroid.data.remote.dto.poetry.SentenceDataDto

/**
 * 今日诗词数据仓库。
 *
 * 负责在首次请求前通过 [TokenManager] 获取并加密持久化 `X-User-Token`，
 * 随后拉取推荐古诗词句子并返回统一 [AppResult]。
 */
class PoetryRepository(
    private val poetryApi: PoetryApi,
    private val tokenManager: TokenManager,
) {
    init {
        // 向 TokenManager 注册按需拉取回调，首次请求或本地缓存失效时自动换取新 Token
        tokenManager.registerFetcher(TOKEN_NAME) {
            val tokenResponse = poetryApi.getToken()
            if (tokenResponse.isSuccess) tokenResponse.data?.takeIf { it.isNotBlank() } else null
        }
    }

    /**
     * 获取推荐古诗词句子（若本地尚无 Token 则自动先获取并缓存，随后由拦截器注入 `X-User-Token` 请求头）。
     */
    suspend fun getSentence(): AppResult<SentenceDataDto> = runNetworkCall {
        val token = tokenManager.getOrFetchToken(TOKEN_NAME)
        if (token.isNullOrBlank()) {
            throw ApiException(code = -1, displayMessage = "获取今日诗词 Token 失败")
        }
        val sentenceResponse = poetryApi.getSentence()
        if (!sentenceResponse.isSuccess || sentenceResponse.data == null) {
            throw ApiException(
                code = -1,
                // 优先透出服务端 warning 提示（如频控/告警），缺失时回退到 status 字段
                displayMessage = sentenceResponse.warning?.takeIf { it.isNotBlank() }
                    ?: "获取诗词失败（${sentenceResponse.status}）",
            )
        }
        sentenceResponse.data
    }

    companion object {
        /** 今日诗词 Token 在 [TokenManager] 中的存储标识。 */
        const val TOKEN_NAME: String = ApiHosts.POETRY_TOKEN_NAME

        @Volatile
        private var instance: PoetryRepository? = null

        /** 获取全局 [PoetryRepository] 单例（依赖已初始化的 [NetworkConfig.tokenManager]）。 */
        fun getInstance(): PoetryRepository = instance ?: synchronized(this) {
            instance ?: run {
                val tokenManager = checkNotNull(NetworkConfig.getInstance().tokenManager) {
                    "NetworkConfig.tokenManager must be configured before accessing PoetryRepository."
                }
                PoetryRepository(ApiManager.poetryApi, tokenManager).also { instance = it }
            }
        }
    }
}
