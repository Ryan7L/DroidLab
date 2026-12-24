package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 微信公众号文章内置提取器（匹配 `mp.weixin.qq.com`，优先级 110）。
 * 定位 `#js_content` 正文，清理二维码、赞赏、广告与底部扩展区；发布时间支持从页面内联脚本变量兜底解析。
 */
class WechatSiteExtractor : SiteExtractor {
    override val id: String = "wechat"
    override val version: Int = 1
    override val siteId: String = "wechat"
    override val priority: Int = 110

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "mp.weixin.qq.com")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            "#js_content",
            ".rich_media_content",
        ) ?: return null
        ExtractorSupport.clean(
            content,
            ".qr_code_pc",
            ".rich_media_tool",
            ".rich_media_area_extra",
            ".original_area_primary",
            ".page_bottom_area",
            ".related_container",
            ".js_ad_link",
            ".reward_area",
            ".js_img_loading",
            ".rich_media_meta_list",
        )
        val title = ExtractorSupport.title(
            document,
            "#activity-name",
            ".rich_media_title",
            "h1",
        )
        if (title.isBlank() || content.text().isBlank()) return null
        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(
                document,
                "#js_author_name",
                "#js_author_name_text",
                "#js_name",
                ".rich_media_meta_nickname",
                ".profile_nickname",
            ),
            publishedAt = extractPublishedAt(document, page.html),
        )
    }

    /**
     * 优先读取 `#publish_time` 节点文本；微信静态 HTML 中该节点常为空（由前端脚本动态写入），
     * 此时回退从原始 HTML 的 `var ct` / `var create_time` 10 位秒级时间戳提取并格式化。
     */
    private fun extractPublishedAt(document: org.jsoup.nodes.Document, rawHtml: String): String? {
        ExtractorSupport.publishedAt(
            document,
            "#publish_time",
            "em#publish_time",
        )?.let { return it }

        val epochSecondsText = EPOCH_SECONDS_PATTERN.find(rawHtml)?.groupValues?.getOrNull(1)
            ?: CREATE_TIME_PATTERN.find(rawHtml)?.groupValues?.getOrNull(1)
            ?: return null
        val epochSeconds = epochSecondsText.toLongOrNull() ?: return null
        // SimpleDateFormat 非线程安全，按次创建避免并发提取冲突。
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(epochSeconds * 1000L))
        }.getOrNull()
    }

    private companion object {
        val EPOCH_SECONDS_PATTERN = Regex("""var\s+ct\s*=\s*["'](\d{10})["']""")
        val CREATE_TIME_PATTERN = Regex("""var\s+create_time\s*=\s*["'](\d{10})["']""")
    }
}
