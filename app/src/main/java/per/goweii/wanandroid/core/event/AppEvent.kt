package per.goweii.wanandroid.core.event

/**
 * 全局强类型事件密封接口，集中收口所有经由 [AppEventBus] 广播的跨模块事件。
 *
 * 设计约定：
 * - 持续性状态（如主题设置、网络连接状态）优先使用单一数据源 `StateFlow`（如 `AppSettingsDataStore` / `NetworkMonitor`）。
 * - 跨页面数据同步（如 [ArticleCollectChanged]、[AuthStateChanged]）建议在 `ViewModel.viewModelScope` 中订阅，
 *   避免页面退到后台（STOPPED）时漏收事件。
 * - 仅当前前台页面需要响应的指令（如 [ScrollToTop]、[AuthExpired]、[GlobalMessage]）可在 Activity / Fragment 中
 *   通过 `observeEvent`（基于 `repeatOnLifecycle(STARTED)`）订阅。
 */
sealed interface AppEvent {
    
    /**
     * 文章收藏状态变更事件。
     *
     * @property articleId 文章 ID
     * @property collected 最新收藏状态（true=已收藏，false=已取消）
     * @property originId  我的收藏列表中的原始文章 ID（部分取消收藏接口返回该字段）
     * @property collectId 仅"我的收藏"取消站外收藏（无 originId）时携带的收藏记录 ID
     */
    data class ArticleCollectChanged(
        val articleId: Long,
        val collected: Boolean,
        val originId: Long? = null,
        val collectId: Long? = null,
        internal val fromLegacy: Boolean = false,
    ) : AppEvent
    
    /**
     * 用户登录态变更事件。
     */
    data class AuthStateChanged(
        val isLoggedIn: Boolean,
        val username: String? = null,
        internal val fromLegacy: Boolean = false,
    ) : AppEvent
    
    /**
     * 登录态失效通知（例如服务端返回 WanAndroid 错误码 -1001）。
     */
    data class AuthExpired(
        val reason: String? = null,
    ) : AppEvent
    
    /**
     * 列表回到顶部指令（例如双击底部导航栏当前 Tab）。
     */
    data class ScrollToTop(
        val tabIndex: Int,
    ) : AppEvent
    
    /**
     * 全局轻量提示消息（仅当前前台页面展示）。
     */
    data class GlobalMessage(
        val message: String,
    ) : AppEvent
    
    /** 关闭首页二楼（教程页）抽屉。 */
    data object CloseSecondFloor : AppEvent
    
    /** 控制首页 Banner 自动轮播开关（滑动外层 ViewPager 时暂停）。 */
    data class BannerAutoSwitch(
        val enabled: Boolean,
    ) : AppEvent
    
    /** 首页及底栏显示设置变更（问答 Tab / 置顶文章 / Banner 开关）。 */
    data class HomeSettingChanged(
        val showTopChanged: Boolean = false,
        val showBannerChanged: Boolean = false,
        val showQaChanged: Boolean = false,
    ) : AppEvent
    
    /** 首页顶栏与二楼背景远程配置更新。 */
    data class HomeActionBarConfig(
        val homeTitle: String? = null,
        val actionBarBgColor: String? = null,
        val actionBarBgImageUrl: String? = null,
        val secondFloorBgImageUrl: String? = null,
        val secondFloorBgImageBlurPercent: Float = 0f,
    ) : AppEvent
    
    /** 未读站内消息被阅读/状态变化通知（触发我的页重新拉取未读数）。 */
    data object MessageUnreadUpdated : AppEvent
    
    /** 未读站内消息数量最新值（供主框架底栏红点及我的页铃铛角标同步）。 */
    data class MessageUnreadCountChanged(
        val count: Int,
    ) : AppEvent
    
    /** 收藏网址变更事件（新增/取消收藏网址）。 */
    data class WebsiteCollectChanged(
        val collectId: Int,
        val collected: Boolean,
        internal val fromLegacy: Boolean = false,
    ) : AppEvent
    
    /** 成功发布一篇新分享文章（触发我的分享与广场刷新）。 */
    data object ArticleShared : AppEvent
    
    /** 删除了自己分享的文章（同步我的分享与广场列表）。 */
    data class ArticleDeleted(
        val articleId: Int,
    ) : AppEvent
    
    /** 删除了指定站内消息（同步未读与已读列表）。 */
    data class MessageDeleted(
        val messageId: Int,
    ) : AppEvent
}
