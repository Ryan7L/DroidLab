package per.goweii.wanandroid.ui.widget.refresh

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import per.goweii.wanandroid.data.repository.PoetryRepository
import per.goweii.wanandroid.core.result.AppResult
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 诗词刷新头预加载缓存（基于 [PoetryRepository] 协程接口，替代旧 `MainRequest.getJinrishici` / `RxLife`）。
 */
class ShiciRefreshHolder private constructor(
    private val poetryRepository: PoetryRepository,
) {

    private val cache = CopyOnWriteArrayList<String>()
    private val requesting = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        request()
    }

    private fun request() {
        if (cache.size >= MAX_SIZE) return
        if (!requesting.compareAndSet(false, true)) return
        scope.launch {
            try {
                while (cache.size < MAX_SIZE) {
                    val result = try {
                        poetryRepository.getSentence()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        break
                    }
                    when (result) {
                        is AppResult.Success -> {
                            val content = result.data.content
                            if (!content.isNullOrBlank()) {
                                cache.add(content)
                            } else {
                                break
                            }
                        }

                        is AppResult.Error -> break
                    }
                }
            } finally {
                requesting.set(false)
            }
        }
    }

    fun refresh() {
        if (cache.size >= 2) {
            cache.removeAt(0)
        }
        request()
    }

    fun get(): String? = cache.firstOrNull()

    companion object {
        private const val MAX_SIZE = 3

        @Volatile
        private var instance: ShiciRefreshHolder? = null

        @Volatile
        private var repository: PoetryRepository? = null

        /** 由 App Startup 的 [per.goweii.wanandroid.app.startup.RefreshLayoutInitializer] 注入容器实例。 */
        fun install(repository: PoetryRepository) {
            this.repository = repository
        }

        @JvmStatic
        fun instance(): ShiciRefreshHolder = instance ?: synchronized(this) {
            instance ?: ShiciRefreshHolder(
                checkNotNull(repository) { "ShiciRefreshHolder repository must be installed first" },
            ).also { instance = it }
        }
    }
}
