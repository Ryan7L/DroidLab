package com.crayon.droidlab.common.ui.refreshheader

import com.crayon.droidlab.data.remote.api.ApiManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 诗词缓存池：为下拉刷新头预取若干条诗词文案，避免每次展示都要同步等待网络请求。
 *
 * 使用 [com.crayon.droidlab.data.remote.repository.PoetryRepository] 获取诗词，
 * 首次访问时自动预取，缓存池耗尽后异步补充。
 */
object PoetryRefreshHolder {

    private const val MAX_SIZE = 3

    /**
     * 单次填充过程中允许的最大请求尝试次数。
     * 防止接口候选池过小、连续返回重复内容时，去重逻辑导致循环长时间空转。
     */
    private const val MAX_FILL_ATTEMPTS = MAX_SIZE * 3

    /**
     * 缓存池是应用级单例，生命周期跟随进程，不属于任何 Activity/Fragment，
     * 所以自建长期存活的作用域。SupervisorJob 保证单次失败不会取消整个作用域。
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /**
     * 先进先出的诗词文案缓存：get() 取第一条，成功请求后追加到末尾，
     * refresh() 时丢弃最旧的一条腾出位置。
     *
     * 读写都假设发生在主线程（scope 用 Dispatchers.Main.immediate，
     * 调用方如 PoetryRefreshHeader 也在主线程调用 get()）。
     */
    private val cache = mutableListOf<String>()

    /** 同一时间只允许一条填充协程在跑 */
    private var fillingJob: Job? = null

    init {
        refresh()
    }

    /**
     * 淘汰一条最旧的缓存，并重新触发填充。
     * 典型调用时机：一次下拉刷新完成后，为下一次展示准备新内容。
     */
    fun refresh() {
        if (cache.size >= 2) {
            cache.removeAt(0)
        }
        fillCache()
    }

    /**
     * 获取当前缓存池顶部的一条诗词文案；缓存池为空时返回 null，
     * 调用方需要自行处理兜底文案（参见 PoetryRefreshHeader.textOrFallback）。
     */
    fun get(): String? = cache.firstOrNull()

    private fun fillCache() {
        if (fillingJob?.isActive == true) return

        fillingJob = scope.launch {
            var attempts = 0
            while (cache.size < MAX_SIZE && attempts < MAX_FILL_ATTEMPTS) {
                attempts++

                val response = try {
                    ApiManager.poetryRepo.getSentence()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    break
                }

                val text = response.data?.content ?: break

                if (text !in cache) {
                    cache.add(text)
                }
            }
        }
    }
}
