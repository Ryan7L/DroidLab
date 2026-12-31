package per.goweii.wanandroid.feature.reader.delegate

import android.webkit.WebView
import org.json.JSONObject
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionAnchor
import per.goweii.wanandroid.core.web.reader.discussion.DiscussionLoadState
import per.goweii.wanandroid.core.web.reader.discussion.WanDiscussionBridge
import per.goweii.wanandroid.feature.reader.ReaderPageState

/**
 * 阅读页讨论区与阅读位置渲染委托（UI 层组件，负责协调 WebView DOM 就绪、渐进式局部刷新与锚点恢复）。
 *
 * - 修复 Activity 重建或后台恢复时已有 `discussionSectionHtml` 未被应用导致永停加载态的问题；
 * - 通过 `evaluateJavascript` 回调确认 JS 实际完成 DOM 替换后再通知 ViewModel 解锁阅读进度落盘；
 * - 锚点恢复失败（如原回答被删除）自动降级回历史百分比恢复；
 * - 退出前主动 flush 当前回答锚点，避免快速滑动后丢失最后位置。
 */
class ReaderDiscussionDelegate(
    private val onRetryAnswers: () -> Unit,
    private val onAnswerAnchor: (answerId: Int, offsetPx: Int) -> Unit,
    private val onDiscussionDomApplied: (revision: Int) -> Unit,
) {
    private data class PendingDiscussionPatch(
        val sectionHtml: String,
        val revision: Int,
        val restoreAnchor: DiscussionAnchor?,
        val fallbackProgress: Float,
    )
    
    private val bridge = WanDiscussionBridge(
        object : WanDiscussionBridge.Callbacks {
            override fun onRetryAnswers() = this@ReaderDiscussionDelegate.onRetryAnswers()
            override fun onAnswerAnchor(answerId: Int, offsetPx: Int) =
                this@ReaderDiscussionDelegate.onAnswerAnchor(answerId, offsetPx)
        },
    )
    
    private var lastRenderedHtml: String? = null
    private var lastDiscussionRevision: Int = -1
    private var isDomReady: Boolean = false
    private var pendingPatch: PendingDiscussionPatch? = null
    private var pendingRestoreProgress: Float = 0f
    private var pendingRestoreAnchor: DiscussionAnchor? = null
    private var initialReadyRevision: Int? = null
    
    fun attachWebView(webView: WebView) {
        bridge.attach(webView)
    }
    
    fun detachWebView() {
        bridge.detach()
    }
    
    /** 切换至降级原网页或重置宿主时清空本地 DOM 同步状态。 */
    fun resetForFallback() {
        lastRenderedHtml = null
        lastDiscussionRevision = -1
        isDomReady = false
        pendingPatch = null
        pendingRestoreProgress = 0f
        pendingRestoreAnchor = null
        initialReadyRevision = null
    }
    
    /**
     * 消费 [ReaderPageState.Content]：
     * - 首次或整页 HTML 变更时回调 [loadFullHtml]；若此时状态中已携带渐进式回答片段（例如 Activity 重建），
     *   同步排入 [pendingPatch]，待 `onPageFinished` 后立刻补齐回答区，避免停留在加载占位；
     * - 仅回答版本号递增时原地执行 DOM 替换，不重刷题干。
     */
    fun onContentState(
        state: ReaderPageState.Content,
        webView: WebView?,
        restoreProgress: Float = state.restoreProgress,
        restoreAnchor: DiscussionAnchor? = state.restoreAnchor,
        loadFullHtml: (String) -> Unit,
    ) {
        if (lastRenderedHtml != state.renderedHtml) {
            lastRenderedHtml = state.renderedHtml
            lastDiscussionRevision = state.discussionRevision
            isDomReady = false
            pendingRestoreProgress = restoreProgress
            pendingRestoreAnchor = restoreAnchor
            pendingPatch = state.discussionSectionHtml?.let { html ->
                PendingDiscussionPatch(
                    sectionHtml = html,
                    revision = state.discussionRevision,
                    restoreAnchor = restoreAnchor,
                    fallbackProgress = restoreProgress,
                )
            }
            initialReadyRevision = if (
                pendingPatch == null &&
                state.discussion?.loadState == DiscussionLoadState.READY
            ) {
                state.discussionRevision
            } else {
                null
            }
            loadFullHtml(state.renderedHtml)
            return
        }
        
        val sectionHtml = state.discussionSectionHtml
        if (state.discussionRevision != lastDiscussionRevision && sectionHtml != null) {
            lastDiscussionRevision = state.discussionRevision
            val patch = PendingDiscussionPatch(
                sectionHtml = sectionHtml,
                revision = state.discussionRevision,
                restoreAnchor = restoreAnchor,
                fallbackProgress = restoreProgress,
            )
            if (isDomReady && webView != null) {
                dispatchPatch(webView, patch)
            } else {
                pendingPatch = patch
            }
        }
    }
    
    /** 阅读页 `onPageFinished` 回调：若存在待应用回答片段则立即打补丁，否则恢复保存的位置并确认 DOM 就绪。 */
    fun onPageFinished(webView: WebView?) {
        isDomReady = true
        val queued = pendingPatch
        pendingPatch = null
        if (queued != null && webView != null) {
            dispatchPatch(webView, queued)
            return
        }
        val readyRev = initialReadyRevision
        initialReadyRevision = null
        if (readyRev != null) {
            onDiscussionDomApplied(readyRev)
        }
        if (webView != null) {
            restoreSavedPosition(webView)
        }
    }
    
    /** 渲染进程崩溃重建完成后恢复最新回答片段（如有）及当前阅读位置。 */
    fun onRendererRecovered(
        webView: WebView?,
        content: ReaderPageState.Content?,
        sessionAnchor: DiscussionAnchor?,
        sessionProgress: Float?,
    ) {
        if (webView == null) return
        val anchor = sessionAnchor ?: content?.restoreAnchor
        // 0f 是“用户主动滚回顶部”的有效位置，不能当作没有值而回退历史 restoreProgress。
        val fallback = sessionProgress ?: content?.restoreProgress ?: 0f
        val latestSection = content?.discussionSectionHtml
        if (latestSection != null) {
            dispatchPatch(
                webView,
                PendingDiscussionPatch(
                    sectionHtml = latestSection,
                    revision = content.discussionRevision,
                    restoreAnchor = anchor,
                    fallbackProgress = fallback,
                ),
            )
            return
        }
        pendingRestoreAnchor = anchor
        pendingRestoreProgress = fallback
        restoreSavedPosition(webView)
    }
    
    /** 页面暂停前主动触发 JS 刷出当前回答锚点，避免快速滑动后漏报最后位置。 */
    fun flushAnchor(webView: WebView?) {
        if (!isDomReady || webView == null) return
        webView.evaluateJavascript("window.__wanFlushAnchor && window.__wanFlushAnchor();", null)
    }
    
    /** 返回键优先关闭已展开的问答目录弹层；未展开时执行 [onNotHandled]。 */
    fun tryCloseIndexDialog(webView: WebView?, onNotHandled: () -> Unit) {
        if (!isDomReady || webView == null) {
            onNotHandled()
            return
        }
        webView.evaluateJavascript("window.__readerCloseIndex && window.__readerCloseIndex()") { closed ->
            if (closed != "true") {
                onNotHandled()
            }
        }
    }
    
    private fun dispatchPatch(webView: WebView, patch: PendingDiscussionPatch) {
        val quotedHtml = JSONObject.quote(patch.sectionHtml)
        val anchorId = patch.restoreAnchor?.answerId ?: 0
        val offsetPx = patch.restoreAnchor?.offsetPx ?: 0
        val fallback = patch.fallbackProgress
        pendingRestoreAnchor = null
        pendingRestoreProgress = 0f
        webView.evaluateJavascript(
            "window.__wanUpdateDiscussion && window.__wanUpdateDiscussion($quotedHtml, $anchorId, $offsetPx, $fallback);",
        ) { result ->
            if (result == "true") {
                onDiscussionDomApplied(patch.revision)
            }
        }
    }
    
    private fun restoreSavedPosition(webView: WebView) {
        val anchor = pendingRestoreAnchor
        val progress = pendingRestoreProgress
        pendingRestoreAnchor = null
        pendingRestoreProgress = 0f
        if (anchor != null) {
            webView.evaluateJavascript(
                "window.__wanRestoreAnswerAnchor && window.__wanRestoreAnswerAnchor(${anchor.answerId}, ${anchor.offsetPx}, $progress);",
                null,
            )
            return
        }
        if (progress > 0f) {
            webView.evaluateJavascript(
                "window.__readerRestoreProgress && window.__readerRestoreProgress($progress);",
                null,
            )
        }
    }
}
