package per.goweii.wanandroid.feature.web

import androidx.annotation.StringRes

/** 与 WebView 历史一起保存，恢复到其他网页时仍保留初始文章的重定向别名。 */
data class WebNavigationSnapshot(
    val url: String,
    val title: String,
    val initialAlias: String?,
    val initialNavigationCompleted: Boolean = false,
)

/**
 * 原网页一次导航的发起源，用于区分「初始文章加载/重定向」与「用户主动切页」。
 */
enum class NavigationSource {
    INITIAL,
    ADDRESS_BAR,
    USER_LINK,
    HISTORY,
    RELOAD,
}

/**
 * 原网页当前页面的身份模型。
 *
 * 将「用户输入/待导航地址」与「当前实际展示页面的身份」解耦，并在初始合法重定向（如 http→https、www 跳转）时保留原文章 ID。
 */
data class WebPageIdentity(
    val requestedUrl: String = "",
    val currentUrl: String = "",
    val articleId: Int = -1,
    val collectId: Int = -1,
)

/**
 * 网页主文档加载错误或 HTTP 4xx/5xx 错误快照（用于展示 M3 错误覆盖层）。
 */
data class WebPageErrorState(
    val statusCode: Int? = null,
    val description: String = "",
    val url: String = "",
)

/**
 * 原网页浏览页 UI 状态快照。
 *
 * @property currentUrl 当前 WebView 实际承载的页面地址（仅在真正开始导航后更新）。
 * @property pendingUrl 用户刚从地址栏提交但尚未确认放行的目标地址；导航被拦截时清空而不污染当前页面状态。
 */
data class WebUiState(
    val currentUrl: String = "",
    val currentTitle: String = "",
    val pendingUrl: String? = null,
    val collected: Boolean = false,
    val readLater: Boolean = false,
    val isLoading: Boolean = false,
    val loadProgress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isCollectInFlight: Boolean = false,
    val errorState: WebPageErrorState? = null,
)

/**
 * 原网页浏览页一次性事件。
 */
sealed interface WebUiEvent {
    data class ShowMessage(val text: String) : WebUiEvent
    data class ShowMessageRes(@StringRes val resId: Int) : WebUiEvent
}
