package com.ryan.wanandroid.common.core.web.wan.cache

import com.ryan.wanandroid.common.core.web.core.cache.BaseDiskCache
import com.ryan.wanandroid.common.core.web.core.network.WebHttpClient
import com.ryan.wanandroid.common.core.web.core.network.WebHttpClient.stringRespBody
import com.ryan.wanandroid.common.core.web.wan.cache.HtmlCacheManager.autoPrefetchEnabled
import com.ryan.wanandroid.common.core.web.wan.cache.HtmlCacheManager.get
import com.ryan.wanandroid.common.core.web.wan.cache.HtmlCacheManager.save
import com.ryan.wanandroid.common.core.web.wan.cache.HtmlCacheManager.submit
import com.ryan.wanandroid.common.core.web.wan.cache.HtmlCacheManager.submitJobs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 文章 HTML 的磁盘缓存。
 *
 * 主要服务于阅读模式
 * 命中缓存时可以省去一次网络请求，直接用磁盘上的 HTML 插入阅读模式样式后返回给 WebView。
 *
 * 提供两种缓存写入路径：
 * 1. **被动写入**：拦截器自己请求网络拿到 HTML 后调用 [save] 存一份，供下次同 url 命中；
 * 2. **主动预抓取**：通过 [submit] 提前把列表页文章的 HTML 抓下来存好，用户点开时可以直接命中缓存。
 *    目前 [autoPrefetchEnabled] 为 false，这条路径处于关闭状态（见该字段注释）。
 *
 * 继承 [BaseDiskCache]，磁盘读写、key 的 md5 化、并发加锁等通用逻辑都由基类负责，
 * 这里只需要声明缓存目录和容量上限，自己只关心"HTML 缓存"这一层业务语义。
 */
object HtmlCacheManager : BaseDiskCache(dirName = "web/html", maxSize = DISK_MAX_SIZE) {
    
    /**
     * 是否自动预抓取列表页文章的 HTML 并缓存。
     * 目前关闭：预抓取会在用户还未点开文章时就产生额外网络请求，
     * 命中率和流量成本的权衡还没有最终定论，先保留开关，需要时改成 true 即可，
     * 不用再靠"不可达代码"的方式禁用。
     */
    private const val autoPrefetchEnabled = false
    
    // 用自持有的 SupervisorJob 作用域替代 GlobalScope：
    // 后台预抓取任务之间互不影响（一个失败不取消其他），且整体可在需要时统一 cancel
    // （比如内存告急、退出登录时清理所有进行中的缓存任务），GlobalScope 做不到这点。
    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    /**
     * 正在进行中的预抓取任务，key 为文章 url，value 为对应的协程 [Job]。
     *
     * 存在的意义：
     * - 防止同一个 url 被重复 [submit]，产生多次重复的预抓取网络请求；
     * - [get] 被调用（即用户实际点开了该文章）时，可以据此找到并取消掉正在进行中的
     *   预抓取任务，因为接下来 [get] 自己会同步走一次网络请求兜底，预抓取的结果已经没有意义，
     *   继续跑只会浪费网络资源。
     */
    private val submitJobs = hashMapOf<String, Job>()
    
    /**
     * 预抓取指定 url 的文章 HTML 并异步存入磁盘缓存，用于列表页"提前抓取，用户点开即命中"的场景。
     *
     * 若 [autoPrefetchEnabled] 为 false，方法直接返回，不做任何事（当前默认状态，见该字段注释）。
     *
     * 内部用 `synchronized(this)` 保护 [submitJobs] 的读写，避免列表页快速滑动时
     * 同一个 url 被并发 [submit] 多次而重复发起网络请求。
     *
     * 抓取前会先用 [hasCached] 检查是否已经缓存过，命中则跳过网络请求；
     * 未命中才会真正发起网络请求，并在成功后通过 [save] 写入磁盘缓存。
     *
     * 任务完成（无论成功、失败还是被取消）后都会通过 [Job.invokeOnCompletion] 从
     * [submitJobs] 中移除自身，避免 map 无限增长，也避免残留的旧 Job 引用干扰后续判断。
     *
     * @param url 文章 url，作为缓存 key 与任务追踪 key
     */
    fun submit(url: String) {
        //暂时不允许缓存
        if (!autoPrefetchEnabled) return
        synchronized(this) {
            if (submitJobs.containsKey(url)) return
            cacheScope.launch {
                if (!hasCached(url)) {
                    WebHttpClient.request(url, WebHttpClient.DEFAULT_USER_AGENT, null, "GET")
                        .stringRespBody()
                        ?.let { save(url, it) }
                }
            }.also { job ->
                submitJobs[url] = job
                job.invokeOnCompletion { submitJobs.remove(url) }
            }
        }
    }
    
    /**
     * 读取指定 url 的文章 HTML 缓存。
     *
     * 调用前会先取消该 url 上可能正在进行中的预抓取任务（见 [submitJobs]）——
     * 用户已经实际点开了文章，说明马上要同步走一次真实的缓存/网络流程，
     * 预抓取任务如果还在跑，其结果既不能被同步等待，继续占用网络资源也没有意义。
     *
     * @param url 文章 url
     * @return 缓存的 HTML 内容；未命中磁盘缓存时返回 null
     */
    fun get(url: String): String? {
        synchronized(this) { submitJobs[url]?.cancel() }
        return getFromDisk(url)
    }
    
    /**
     * 将文章 HTML 写入磁盘缓存。
     *
     * 典型调用方是 [com.ryan.wanandroid.common.core.web.interceptor.WebReadingModeInterceptor]：
     * 缓存未命中、发起网络请求拿到 HTML 后，回调此方法把结果存一份，供下次同 url 直接命中。
     *
     * @param url 文章 url，作为缓存 key
     * @param html 文章 HTML 原始内容
     */
    fun save(url: String, html: String) = saveToDisk(url, html)
}

/** HTML 磁盘缓存的容量上限：10 MB。 */
private const val DISK_MAX_SIZE = 10 * 1024 * 1024L
