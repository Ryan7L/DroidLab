package per.goweii.wanandroid.utils

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.dto.developer.RecommendDto
import per.goweii.wanandroid.data.repository.DeveloperConfigRepository
import per.goweii.wanandroid.result.AppResult
import per.goweii.wanandroid.feature.main.model.RecommendBean

/**
 * 开发者推荐位与文章底部 Banner 缓存管理器（基于 [DeveloperConfigRepository] 协程接口，替代旧 `MainRequest.getRecommend`）。
 */
class RecommendManager private constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repository by lazy { DeveloperConfigRepository(ApiManager.developerApi) }

    @Volatile
    private var loading = false

    @Volatile
    private var recommendBean: RecommendBean? = null

    private val callbacks = mutableListOf<Callback>()

    @Synchronized
    fun getBean(): RecommendBean? {
        load()
        return recommendBean
    }

    @Synchronized
    fun getBean(callback: Callback) {
        if (loading) {
            callbacks.add(callback)
        } else {
            val cached = recommendBean
            if (cached != null) {
                callback.onResult(cached)
            } else {
                callbacks.add(callback)
                load()
            }
        }
    }

    @Synchronized
    fun load() {
        if (loading) return
        loading = true
        scope.launch {
            try {
                val result = repository.getRecommends()
                if (result is AppResult.Success) {
                    recommendBean = result.data.toLegacyBean()
                }
            } finally {
                val pending: List<Callback>
                val bean: RecommendBean?
                synchronized(this@RecommendManager) {
                    loading = false
                    pending = callbacks.toList()
                    callbacks.clear()
                    bean = recommendBean
                }
                pending.forEach { it.onResult(bean) }
            }
        }
    }

    private fun RecommendDto.toLegacyBean(): RecommendBean = RecommendBean().apply {
        bannerList = banners.map { item ->
            RecommendBean.BannerBean().apply {
                title = item.title
                url = item.imageUrl
                route = item.route
            }
        }
        articleFooter = RecommendBean.ArticleFooter().apply {
            title = this@toLegacyBean.articleFooter.title
            url = this@toLegacyBean.articleFooter.imageUrl
            route = this@toLegacyBean.articleFooter.route
        }
    }

    fun interface Callback {
        fun onResult(bean: RecommendBean?)
    }

    companion object {
        @Volatile
        private var instance: RecommendManager? = null

        @JvmStatic
        fun getInstance(): RecommendManager = instance ?: synchronized(this) {
            instance ?: RecommendManager().also { instance = it }
        }
    }
}
