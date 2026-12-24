package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.network.error.ApiException
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.data.mapper.toBannerModels
import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.api.DeveloperApi
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.BannerModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * 首页数据仓库：提供双源合并轮播图（Developer 推荐 + WanAndroid 官方）、置顶文章、首页文章分页及收藏状态切换。
 */
class HomeRepository(
    private val wanApi: WanApi = ApiManager.wanApi,
    private val developerApi: DeveloperApi = ApiManager.developerApi,
    private val articleRepository: ArticleRepository = ArticleRepository(wanApi),
) {

    /**
     * 并发拉取开发者推荐 Banner（[DeveloperApi.getRecommends]）与玩安卓官方 Banner（[WanApi.getBanners]）并合并：
     * - 开发者推荐 Banner 排在前面，玩安卓官方 Banner 排在后面；
     * - 任一来源成功即降级返回可用部分，两个来源均失败时返回 [AppResult.Error]。
     */
    suspend fun getBanners(): AppResult<List<BannerModel>> = coroutineScope {
        val developerDeferred = async { fetchDeveloperBanners() }
        val wanDeferred = async { fetchWanBanners() }
        mergeBannerResults(
            developerResult = developerDeferred.await(),
            wanResult = wanDeferred.await(),
        )
    }

    /** 拉取首页置顶文章列表（全部标记为 `isTop = true`）。 */
    suspend fun getTopArticles(): AppResult<List<ArticleModel>> = runNetworkCall {
        wanApi.getTopArticles()
            .requireData()
            .map { it.toDomain(isTop = true) }
    }

    /** 拉取首页文章分页列表（[page] 为 0-based 页码）。 */
    suspend fun getArticles(page: Int): AppResult<PageModel<ArticleModel>> = runNetworkCall {
        wanApi.getArticles(page = page)
            .requireData()
            .toDomain { it.toDomain(isTop = false) }
    }

    /** 收藏指定站内文章（需登录）。 */
    suspend fun collectArticle(articleId: Int): AppResult<Unit> = articleRepository.collectArticle(articleId)

    /** 从首页/文章列表取消收藏指定站内文章（需登录，传入原文章 ID）。 */
    suspend fun uncollectArticle(articleId: Int): AppResult<Unit> = articleRepository.uncollectArticle(articleId)

    private suspend fun fetchWanBanners(): AppResult<List<BannerModel>> = runNetworkCall {
        wanApi.getBanners()
            .requireData()
            // 仅保留服务端配置可见且图片地址有效的 Banner，并按 order 升序排列
            .filter { it.isVisible == BANNER_VISIBLE && it.imagePath.isNotBlank() }
            .sortedBy { it.order }
            .map { it.toDomain() }
    }

    private suspend fun fetchDeveloperBanners(): AppResult<List<BannerModel>> = runNetworkCall {
        val response = developerApi.getRecommends()
        if (!response.isSuccess || response.data == null) {
            throw ApiException(
                code = response.code,
                displayMessage = response.msg.ifBlank { "获取推荐轮播失败" },
            )
        }
        response.data.toBannerModels(includeFooter = false)
    }

    /**
     * 合并双源 Banner 结果：双源均失败时优先保留官方接口错误码与异常，否则按“开发者推荐优先、官方其后”拼接。
     */
    private fun mergeBannerResults(
        developerResult: AppResult<List<BannerModel>>,
        wanResult: AppResult<List<BannerModel>>,
    ): AppResult<List<BannerModel>> {
        if (developerResult is AppResult.Error && wanResult is AppResult.Error) {
            return AppResult.Error(
                message = "轮播图加载失败（dev=${developerResult.message}, wan=${wanResult.message}）",
                code = wanResult.code,
                throwable = wanResult.throwable ?: developerResult.throwable,
            )
        }
        val mergedBanners = buildList {
            if (developerResult is AppResult.Success) {
                addAll(developerResult.data)
            }
            if (wanResult is AppResult.Success) {
                addAll(wanResult.data)
            }
        }
        return AppResult.Success(mergedBanners)
    }

    companion object {
        private const val BANNER_VISIBLE = 1

        @Volatile
        private var instance: HomeRepository? = null

        /** 获取全局 [HomeRepository] 单例。 */
        fun getInstance(): HomeRepository = instance ?: synchronized(this) {
            instance ?: HomeRepository(
                wanApi = ApiManager.wanApi,
                developerApi = ApiManager.developerApi,
            ).also { instance = it }
        }
    }
}
