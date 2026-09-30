package com.ryan.wanandroid.core.web.wan.cache

import com.ryan.dev.data.mapper.toModel
import com.ryan.dev.data.repository.DevRepo
import com.ryan.dev.domain.model.ReaderRuleModel
import com.ryan.wanandroid.core.web.wan.cache.ReadingModeManager.setup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 阅读模式 URL 规则管理器。
 *
 * 从服务端拉取"哪些域名/URL 需要启用阅读模式"的正则规则列表，
 * 缓存在内存中供 [com.ryan.wanandroid.common.core.web.wan.plugin.ReadingModePlugin] 查询。
 *
 * 在 App 启动时由 [com.ryan.wanandroid.common.InitTasks.ReadingModeTask] 调用 [setup] 初始化。
 */
object ReadingModeManager {
    /**
     * 服务端下发的 URL 正则规则列表。
     * 使用 CopyOnWriteArrayList：写在异步回调(onSuccess)，读在 WebView IO 线程，读多写少。
     */
    private val urlRegexRules = CopyOnWriteArrayList<ReaderRuleModel>()

    private val scope: CoroutineScope by lazy {
        CoroutineScope(Dispatchers.IO)
    }
    /**
     * 从服务端拉取阅读模式 URL 规则并缓存到内存。
     * 应在 App 启动时调用（异步执行，不阻塞主线程）。
     * 失败时静默忽略，不影响页面正常加载。
     */
    fun setup() {
        scope.launch{
            DevRepo.getReaderRules().map { list-> list.map { it.toModel() } }.onSuccess {
                urlRegexRules.clear()
                urlRegexRules.addAll(it)
            }
        }
        
    }

    /**
     * 根据主机名查找匹配的阅读模式规则。
     *
     * @param host 页面的主机名（如 "www.example.com"）
     * @return 匹配的规则 bean；无匹配或规则列表为空时返回 null
     */
    fun getUrlRegexBeanForHost(host: String?): ReaderRuleModel? {
        if (urlRegexRules.isEmpty()) return null
        host ?: return null
        return urlRegexRules.firstOrNull { host.contains(it.domain) }
    }
}
