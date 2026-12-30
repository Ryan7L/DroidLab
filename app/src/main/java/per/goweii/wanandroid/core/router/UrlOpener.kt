package per.goweii.wanandroid.core.router

import android.content.Context
import androidx.core.net.toUri
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.feature.reader.ReaderActivity
import per.goweii.wanandroid.feature.web.WebActivity

/**
 * 统一页面路由入口：结合业务入口意图与 [ReaderRoutePolicy] 决定打开阅读模式或网页模式。
 */
class UrlOpener(
    private val url: String,
) {
    private var title: String = ""

    private var articleId: Int = 0
    private var collectId: Int = 0
    private var author: String = ""
    private var collected: Boolean = false

    private var userId: Int = 0

    private var intent: OpenModeIntent = OpenModeIntent.PREFER_WEB

    companion object {
        fun with(url: String?) = UrlOpener(url ?: "")

        fun with(article: ArticleModel) = with(article.url)
            .articleId(if (article.originId > 0) article.originId else article.id)
            .title(article.title)
            .collected(article.isCollect)
            .author(article.author.orEmpty())
            .userId(article.userId)
            .preferReader()
    }

    fun title(title: String) = apply {
        this.title = title
    }

    fun articleId(articleId: Int) = apply {
        this.articleId = articleId
    }

    fun collectId(collectId: Int) = apply {
        this.collectId = collectId
    }

    fun author(author: String) = apply {
        this.author = author
    }

    fun collected(collected: Boolean) = apply {
        this.collected = collected
    }

    fun userId(userId: Int) = apply {
        this.userId = userId
    }

    /** 声明内容阅读入口意图（除网页专属黑名单外默认进入阅读模式）。 */
    fun preferReader() = apply {
        if (this.intent != OpenModeIntent.FORCE_WEB) {
            this.intent = OpenModeIntent.PREFER_READER
        }
    }

    /** 声明功能型页面或显式网页意图（始终进入网页模式）。 */
    fun forceWeb() = apply {
        this.intent = OpenModeIntent.FORCE_WEB
    }

    fun open(context: Context?) {
        context ?: return
        var normalizedUrl = this.url.trim()
        if (normalizedUrl.toUri().host == "www.wanandroid.com") {
            normalizedUrl = normalizedUrl.replace("www.wanandroid.com", "wanandroid.com")
        }
        val effectiveIntent = when {
            intent == OpenModeIntent.FORCE_WEB -> OpenModeIntent.FORCE_WEB
            intent == OpenModeIntent.PREFER_READER || articleId > 0 -> OpenModeIntent.PREFER_READER
            else -> OpenModeIntent.PREFER_WEB
        }
        when (ReaderRoutePolicy.decide(normalizedUrl, effectiveIntent)) {
            OpenDestination.READER -> ReaderActivity.start(
                context = context,
                url = normalizedUrl,
                title = title,
                articleId = if (articleId > 0) articleId else -1,
                collected = collected,
                userName = author,
                userId = if (userId > 0) userId else -1,
                collectId = if (collectId > 0) collectId else -1,
            )

            OpenDestination.WEB -> WebActivity.start(
                context = context,
                url = normalizedUrl,
                title = title,
                articleId = articleId,
                collectId = collectId,
                collected = collected,
            )
        }
    }
}
