package per.goweii.wanandroid.core.web.reader.site

import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ExtractedArticle
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.util.ContentUtils

/**
 * 吾爱破解论坛（Discuz!）帖子专属阅读提取器（匹配 `52pojie.cn`，优先级 90）。
 *
 * 提取主楼正文 `td.t_f` / `.pcb`，并彻底清理 Discuz! 防采集干扰码（`.jammer`、隐藏 `span`）、
 * 编辑记录提示 `.pstatus`、附件浮层 `.aimg_tip` 与签名档等噪声元素。
 */
class WuaipojieSiteExtractor : SiteExtractor {
    override val id: String = "52pojie"
    override val version: Int = 1
    override val siteId: String = "52pojie"
    override val priority: Int = 90

    override fun matches(url: String): Boolean =
        ContentUtils.hostMatches(ContentUtils.hostOf(url), "52pojie.cn")

    override fun extract(page: FetchedPage): ExtractedArticle? {
        val document = ExtractorSupport.parse(page.html, page.finalUrl)
        val content = ExtractorSupport.content(
            document,
            "td.t_f",
            ".t_fsz td.t_f",
            ".pcb .t_fsz",
            ".pcb",
            ".message",
        ) ?: return null

        ExtractorSupport.clean(
            content,
            ".jammer",
            "font.jammer",
            "span[style*='display:none']",
            "span[style*='display: none']",
            ".pstatus",
            ".aimg_tip",
            ".tip",
            ".attach_popup",
            ".pattl .tip",
            ".sign",
            ".copycode",
            ".blockcode em",
            "script",
            "style",
        )

        val title = ExtractorSupport.title(
            document,
            "#thread_subject",
            "h1.ts span#thread_subject",
            "h1.ts",
            "h1",
        ).removeSuffix(" - 吾爱破解 - 52pojie.cn").trim()
        if (title.isBlank() || content.text().isBlank()) return null

        return ExtractedArticle(
            title = title,
            contentHtml = content.html(),
            byline = ExtractorSupport.byline(
                document,
                ".authi a.xw1",
                ".pls .authi a",
                ".author",
            ),
            publishedAt = ExtractorSupport.publishedAt(
                document,
                ".authi em[id^='authorposton'] span[title]",
                ".authi em[id^='authorposton']",
                "time",
            ),
        )
    }
}
