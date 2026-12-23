package per.goweii.refactory.event

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import per.goweii.refactory.auth.AuthManager
import per.goweii.wanandroid.core.receiver.LoginNotifier
import per.goweii.wanandroid.event.BannerAutoSwitchEnableEvent
import per.goweii.wanandroid.event.CloseSecondFloorEvent
import per.goweii.wanandroid.event.CollectionEvent
import per.goweii.wanandroid.event.HomeActionBarEvent
import per.goweii.wanandroid.event.LoginEvent
import per.goweii.wanandroid.event.SettingChangeEvent
import per.goweii.wanandroid.utils.UserUtils
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 新旧事件系统过渡期桥接器（Phase 6 移除旧 EventBus 后一并删除）。
 *
 * 收藏和登录双向同步。SharedFlow 可能延迟分发，来源标记随事件传递。
 * 主线程发给 EventBus 的事件同步回调，仅在 post 期间屏蔽回送。
 */
object LegacyEventBridge {

    private val installed = AtomicBoolean(false)
    private val bridgeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var postingToLegacy = false

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollection(event: CollectionEvent) {
        // 只有收藏记录 ID 的事件无法对应到原文章。
        if (postingToLegacy || event.articleId <= 0) return
        AppEventBus.tryPost(
            AppEvent.ArticleCollectChanged(event.articleId.toLong(), event.isCollect, fromLegacy = true)
        )
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onLogin(event: LoginEvent) {
        if (!postingToLegacy) {
            AppEventBus.tryPost(AppEvent.AuthStateChanged(event.isLogin, fromLegacy = true))
            if (!event.isLogin) {
                bridgeScope.launch {
                    try {
                        AuthManager.getInstance().clearLocalSessionForLegacySync()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCloseSecondFloor(event: CloseSecondFloorEvent) {
        AppEventBus.tryPost(AppEvent.CloseSecondFloor)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onBannerAutoSwitch(event: BannerAutoSwitchEnableEvent) {
        AppEventBus.tryPost(AppEvent.BannerAutoSwitch(event.isEnable))
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onSettingChanged(event: SettingChangeEvent) {
        if (event.isShowTopChanged || event.isShowBannerChanged) {
            AppEventBus.tryPost(
                AppEvent.HomeSettingChanged(
                    showTopChanged = event.isShowTopChanged,
                    showBannerChanged = event.isShowBannerChanged,
                ),
            )
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    fun onHomeActionBarConfig(event: HomeActionBarEvent) {
        event.removeSticky()
        AppEventBus.tryPost(
            AppEvent.HomeActionBarConfig(
                homeTitle = event.homeTitle,
                actionBarBgColor = event.actionBarBgColor,
                actionBarBgImageUrl = event.actionBarBgImageUrl,
                secondFloorBgImageUrl = event.secondFloorBgImageUrl,
                secondFloorBgImageBlurPercent = event.secondFloorBgImageBlurPercent,
            ),
        )
    }

    private inline fun postToLegacy(post: () -> Unit) {
        postingToLegacy = true
        try {
            post()
        } finally {
            postingToLegacy = false
        }
    }

    fun install() {
        if (!installed.compareAndSet(false, true)) return
        EventBus.getDefault().register(this)

        // 冷启动时若 AuthManager 已恢复有效登录态，同步一次给尚未迁移的旧页面读取
        runCatching { AuthManager.getInstance().currentUser }.getOrNull()?.let { user ->
            UserUtils.getInstance().syncLogin(user.id, user.username, user.email)
        }

        bridgeScope.launch {
            AppEventBus.events.collect { event ->
                when (event) {
                    is AppEvent.ArticleCollectChanged -> if (!event.fromLegacy) postToLegacy {
                        val id = (event.originId?.takeIf { it > 0 } ?: event.articleId).toInt()
                        if (event.collected) {
                            CollectionEvent.postCollectWithArticleId(id)
                        } else {
                            CollectionEvent.postUnCollectWithArticleId(id)
                        }
                    }

                    is AppEvent.AuthStateChanged -> if (!event.fromLegacy) {
                        if (event.isLoggedIn) {
                            runCatching { AuthManager.getInstance().currentUser }.getOrNull()?.let { user ->
                                UserUtils.getInstance().syncLogin(user.id, user.username, user.email)
                            }
                        } else {
                            UserUtils.getInstance().logout()
                        }
                        postToLegacy {
                            LoginEvent(event.isLoggedIn).post()
                        }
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
