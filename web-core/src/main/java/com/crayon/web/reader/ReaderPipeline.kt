package com.crayon.web.reader

import com.crayon.web.reader.extract.ArticleExtractor
import com.crayon.web.reader.extract.ReadabilityExtractor
import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.model.ArticleDocument
import com.crayon.web.reader.model.ArticleHeading
import com.crayon.web.reader.model.ExtractionMeta
import com.crayon.web.reader.model.FetchedPage
import com.crayon.web.reader.model.ReaderFailureReason
import com.crayon.web.reader.model.ReaderResult
import com.crayon.web.reader.normalize.ArticleNormalizer
import com.crayon.web.reader.quality.ReaderQualityGate
import com.crayon.web.reader.sanitize.ArticleSanitizer
import com.crayon.web.util.ContentUtils
import org.jsoup.Jsoup

/**
 * 通用正文提取管线：按优先级依次尝试匹配的站点提取器，最后由通用 Readability 兜底，
 * 依次完成质量校验、结构标准化、白名单清洗与 [ArticleDocument] 构建。
 *
 * 无网络、Android UI 或数据库依赖，调用方应在后台线程执行。
 */
class ReaderPipeline(
    private val fallbackExtractor: ArticleExtractor = ReadabilityExtractor(),
    private val normalizer: ArticleNormalizer = ArticleNormalizer(),
    private val sanitizer: ArticleSanitizer = ArticleSanitizer(),
    private val qualityGate: ReaderQualityGate = ReaderQualityGate(),
) {

    /**
     * 对 [page] 执行提取管线并返回首个通过全部关卡的 [ReaderResult.Success]；
     * 全部候选均失败时按“质量未过 > 清洗失败 > 提取失败”的优先级归类原因。
     */
    fun extract(
        page: FetchedPage,
        siteExtractors: List<SiteExtractor>,
        ruleSetVersion: String = "",
    ): ReaderResult {
        if (page.html.length > MAX_HTML_CHARS) {
            return ReaderResult.Failure(
                ReaderFailureReason.INPUT_TOO_LARGE,
                "HTML exceeds $MAX_HTML_CHARS characters",
                mapOf("htmlLength" to page.html.length.toString()),
            )
        }
        if (!ContentUtils.isHttpOrHttps(page.finalUrl)) {
            return ReaderResult.Failure(ReaderFailureReason.EXTRACTION_FAILED, "Unsupported page URL")
        }

        val diagnostics = linkedMapOf<String, String>()
        // 命中的站点提取器按 priority 降序排列，通用 Readability 始终排在末尾兜底。
        val candidateExtractors = buildList {
            addAll(siteExtractors.filter { it.matches(page.finalUrl) }.sortedByDescending { it.priority })
            add(fallbackExtractor)
        }

        var anyQualityFailure = false
        var anySanitizeFailure = false
        for (extractor in candidateExtractors) {
            val extractedArticle = runCatching { extractor.extract(page) }.getOrNull()
            if (extractedArticle == null) {
                diagnostics["${extractor.id}:extract"] = "empty"
                continue
            }

            val qualityConfig = (extractor as? SiteExtractor)?.qualityConfig
            val qualityResult = qualityGate.check(extractedArticle, qualityConfig)
            if (!qualityResult.passed) {
                anyQualityFailure = true
                diagnostics["${extractor.id}:quality"] = qualityResult.reason ?: "rejected"
                continue
            }
            diagnostics.putAll(qualityResult.diagnostics.mapKeys { "${extractor.id}:${it.key}" })

            val normalizedHtml = runCatching {
                normalizer.normalize(
                    html = extractedArticle.contentHtml,
                    baseUrl = page.finalUrl,
                    title = extractedArticle.title,
                    extraImageSourceAttributes = extractedArticle.imageSourceAttributes,
                )
            }.getOrNull()
            if (normalizedHtml.isNullOrBlank()) {
                anySanitizeFailure = true
                diagnostics["${extractor.id}:normalize"] = "empty"
                continue
            }

            val sanitizedHtml = sanitizer.sanitize(normalizedHtml, page.finalUrl)
            if (sanitizedHtml.isBlank()) {
                anySanitizeFailure = true
                diagnostics["${extractor.id}:sanitize"] = "empty"
                continue
            }

            val sanitizedBody = Jsoup.parseBodyFragment(sanitizedHtml)
            val plainText = ContentUtils.collapseWhitespace(sanitizedBody.text())
            val finalMinTextLength = qualityConfig?.minTextLength ?: MIN_FINAL_TEXT_LENGTH
            if (plainText.length < finalMinTextLength) {
                anySanitizeFailure = true
                diagnostics["${extractor.id}:finalText"] = plainText.length.toString()
                continue
            }

            val title = ContentUtils.collapseWhitespace(extractedArticle.title)
            val siteId = (extractor as? SiteExtractor)?.siteId
            val headings = sanitizedBody.select("h1, h2, h3, h4, h5, h6").mapNotNull { heading ->
                val text = ContentUtils.collapseWhitespace(heading.text())
                if (text.isBlank()) {
                    null
                } else {
                    ArticleHeading(
                        level = heading.tagName().removePrefix("h").toIntOrNull() ?: 1,
                        text = text,
                    )
                }
            }
            val imageUrls = sanitizedBody.select("img[src]")
                .mapNotNull { it.attr("src").trim().takeIf { src -> ContentUtils.isHttpOrHttps(src) } }
                .distinct()
                .take(MAX_DERIVED_IMAGES)
            val document = ArticleDocument(
                id = ContentUtils.sha256Hex(page.finalUrl),
                sourceUrl = page.requestedUrl.ifBlank { page.finalUrl },
                finalUrl = page.finalUrl,
                siteId = siteId,
                title = title,
                byline = extractedArticle.byline?.trim()?.takeIf { it.isNotBlank() },
                publishedAt = extractedArticle.publishedAt
                    ?.let { ContentUtils.extractDateText(it) ?: it.trim() }
                    ?.takeIf { it.isNotBlank() },
                contentHtml = sanitizedHtml,
                plainText = plainText,
                headings = headings,
                meta = ExtractionMeta(
                    parserId = extractor.id,
                    parserVersion = extractor.version,
                    normalizerVersion = ArticleNormalizer.VERSION,
                    sanitizerVersion = ArticleSanitizer.VERSION,
                    extractedAt = System.currentTimeMillis(),
                    contentHash = ContentUtils.sha256Hex(sanitizedHtml),
                    ruleSetVersion = ruleSetVersion,
                    diagnostics = diagnostics.toMap(),
                ),
                imageUrls = imageUrls,
            )
            return ReaderResult.Success(document)
        }

        val reason = when {
            anyQualityFailure -> ReaderFailureReason.LOW_QUALITY
            anySanitizeFailure -> ReaderFailureReason.SANITIZE_FAILED
            else -> ReaderFailureReason.EXTRACTION_FAILED
        }
        return ReaderResult.Failure(
            reason = reason,
            message = "Unable to extract readable article content",
            diagnostics = diagnostics.toMap(),
        )
    }

    companion object {
        /** 单个 HTML 文档允许进入解析管线的最大字符数，防止异常巨型页面导致 OOM。 */
        const val MAX_HTML_CHARS = 5_000_000

        /** 清洗后最终纯文本的默认最小字数门槛（站点规则可通过 `qualityConfig` 覆写）。 */
        const val MIN_FINAL_TEXT_LENGTH = 100

        /** 随正文提取顺便派生的最大图片 URL 数量。 */
        private const val MAX_DERIVED_IMAGES = 12
    }
}
