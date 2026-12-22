package per.goweii.refactory.event

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import per.goweii.wanandroid.core.receiver.LoginNotifier
import per.goweii.wanandroid.event.CollectionEvent
import per.goweii.wanandroid.event.LoginEvent
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 新旧事件系统过渡期桥接器（Phase 6 移除旧 EventBus 后一并删除）。
 *
 * 将新架构 [AppEventBus] 中的关键状态变更同步给尚未迁移的旧 MVP 页面（EventBus / LoginNotifier），
 * 确保新旧页面并存期间收藏状态与登录态保持一致。
 */
object LegacyEventBridge {

    private val installed = AtomicBoolean(false)
    private val bridgeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun install() {
        if (!installed.compareAndSet(false, true)) return

        bridgeScope.launch {
            AppEventBus.events.collect { event ->
                when (event) {
                    is AppEvent.ArticleCollectChanged -> {
                        if (event.collected) {
                            CollectionEvent.postCollectWithArticleId(event.articleId.toInt())
                        } else {
                            CollectionEvent.postUnCollectWithArticleId(event.articleId.toInt())
                        }
                    }
                    is AppEvent.AuthStateChanged -> {
                        LoginEvent(event.isLoggedIn).post()
                    }
                    is AppEvent.AuthExpired -> {
                        LoginNotifier.sendNotLogin()
                    }
                    else -> Unit
                }
            }
        }
    }
}
