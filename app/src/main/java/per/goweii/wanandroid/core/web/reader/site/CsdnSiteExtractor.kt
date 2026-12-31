package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils

/**
 * CSDN 博客内置提取器（匹配 `csdn.net` 及其子域，优先级 100）。
 * 定位 `#content_views` / `.article_content` 正文，清理展开全文遮罩、推荐流、评论与技能树等挂件，
 * 并裁剪标题尾部的站点后缀。
 */
class CsdnSiteExtractor : SiteExtractor {
    override val id: String = "csdn"
    override val version: Int = 1
    override val siteId: String = "csdn"
    override val priority: Int = 100
    
    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "csdn.net")
    
    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            "#content_views",
            ".article_content",
            "article",
        ) ?: return null
        ExtractorSupport.clean(
            content,
            ".recommend-box",
            ".hide-article-box",
            ".readall_box",
            ".article-footer",
            ".comment-box",
            ".more-toolbox",
            ".blog-footer-bottom",
            ".article-copyright",
            ".showSearch",
            "#treeSkill",
            ".toolbox",
        )
        val title = ExtractorSupport.title(
            document,
            "h1#articleContentId .tit",
            "h1.article_title .tit",
            "h1.title-article .tit",
            "h1.title-article",
            "h1#articleContentId",
            ".article-title-box h1",
        ).removeSuffix("-CSDN博客")
            .removeSuffix(" - CSDN博客")
            .trim()
        if (title.isBlank() || content.text().isBlank()) return null
        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(
                document,
                ".top_user_mod .nick_name",
                ".aside-header-fixed .nick_name",
                ".profile-intro .name",
                ".article-info-box .name",
                ".follow-nickName",
            ),
            publishedAt = ExtractorSupport.publishedAt(
                document,
                ".creat-time-box-up-time",
                ".creat-time-box",
                ".article-info-box .time",
                ".up-time",
                ".time",
            ),
        )
    }
}
