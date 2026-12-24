package per.goweii.wanandroid.core.config

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.dto.developer.RecommendDto
import per.goweii.wanandroid.data.repository.DeveloperConfigRepository
import per.goweii.wanandroid.core.result.AppResult

/**
 * 开发者推荐位与文章底部 Banner 缓存管理器（直接缓存 [RecommendDto]）。
 */
class RecommendManager private constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repository by lazy { DeveloperConfigRepository(ApiManager.developerApi) }

    @Volatile
    private var loading = false

    @Volatile
    private var recommend: RecommendDto? = null

    private val callbacks = mutableListOf<Callback>()

    @Synchronized
    fun getRecommend(): RecommendDto? {
        load()
        return recommend
    }

    @Synchronized
    fun getRecommend(callback: Callback) {
        if (loading) {
            callbacks.add(callback)
        } else {
            val cached = recommend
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
                    recommend = result.data
                }
            } finally {
                val pending: List<Callback>
                val current: RecommendDto?
                synchronized(this@RecommendManager) {
                    loading = false
                    pending = callbacks.toList()
                    callbacks.clear()
                    current = recommend
                }
                pending.forEach { it.onResult(current) }
            }
        }
    }

    fun interface Callback {
        fun onResult(recommend: RecommendDto?)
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
