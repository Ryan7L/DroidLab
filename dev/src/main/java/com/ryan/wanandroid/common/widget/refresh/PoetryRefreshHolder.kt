package com.ryan.wanandroid.common.widget.refresh

import com.ryan.wanandroid.data.repository.PoetryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 诗词缓存池：为下拉刷新头预取若干条诗词文案，避免每次展示都要同步等待网络请求。
 */
object PoetryRefreshHolder {
    
    /** 缓存池最多保留的诗词条数 */
    private const val MAX_SIZE = 3
    
    /**
     * 单次填充过程中允许的最大请求尝试次数。
     * 用于防止第三方接口候选诗词池过小、连续返回重复内容时，
     * 去重逻辑导致 while 循环长时间空转甚至无法收敛。
     */
    private const val MAX_FILL_ATTEMPTS = MAX_SIZE * 3
    
    private val repo = PoetryRepository()
    
    /**
     * 缓存池是应用级单例，生命周期跟随进程，不属于任何 Activity/Fragment，
     * 所以自建一个长期存活的作用域，而不是使用会被自动取消的 viewModelScope。
     * SupervisorJob 保证某一次请求失败不会连带取消整个作用域。
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    
    /**
     * 先进先出的诗词文案缓存：get() 取第一条，成功请求后追加到末尾，
     * refresh() 时丢弃最旧的一条腾出位置。
     *
     * 读写都假设发生在主线程——写入侧的协程作用域用的是 Dispatchers.Main.immediate，
     * 调用方（如 PoetryRefreshHeader）也应在主线程调用 get()，
     * 避免跨线程访问引入可见性问题。
     */
    private val cache = mutableListOf<String>()
    
    /**
     * 同一时间只允许一条填充协程在跑。
     * 如果 refresh() 在上一轮填充还没结束时被再次调用，
     * 这层守卫可以避免并发发起多条互相竞争的请求链。
     */
    private var fillingJob: Job? = null
    
    init {
        // 单例首次被访问（即整个应用第一次用到诗词刷新头）时，立即预取一轮
        refresh()
    }
    
    /**
     * 淘汰一条最旧的缓存，并重新触发填充，让缓存池逐步补齐到 MAX_SIZE。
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
    
    /**
     * 持续请求诗词，直到缓存池填满、请求失败、或达到最大尝试次数为止。
     *
     * 用 while 循环表达"连续请求直到满足条件"，
     * 比原 Java 版本"在 onSuccess 回调里递归调用 request()"更直观，
     * 不需要靠回调嵌套模拟顺序执行的语义。
     */
    private fun fillCache() {
        if (fillingJob?.isActive == true) return
        
        fillingJob = scope.launch {
            var attempts = 0
            while (cache.size < MAX_SIZE && attempts < MAX_FILL_ATTEMPTS) {
                attempts++
                
                // 拿不到结果（网络失败/业务失败）直接停止本轮填充，
                // 不做重试，等下一次 refresh() 被触发时再继续尝试
                val poetry = repo.getPoetry().getOrNull() ?: break
                
                // 跳过与缓存池中已有内容重复的诗词，避免用户连续两次刷新
                // 看到的是同一句话；重复项不计入 cache.size，所以需要上面的
                // attempts 上限兜底，防止诗词池太小时反复请求到重复内容
                if (poetry.quotes !in cache) {
                    cache.add(poetry.quotes)
                }
            }
        }
    }
}