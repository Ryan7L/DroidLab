package com.crayon.web.reader.model

/**
 * 文章目录标题条目。
 *
 * @property level 标题层级（`1..6`，对应 HTML `h1..h6`）。
 */
data class ArticleHeading(
    val level: Int,
    val text: String,
)

/**
 * 主题无关、已清洗的正文文档；渲染时再按当前主题与字号生成 HTML/CSS。
 *
 * @property id 基于 [finalUrl] 生成的 SHA-256 十六进制标识，可用作缓存键。
 * @property sourceUrl 原始请求 URL（重定向前）。
 * @property finalUrl 最终落盘 URL（重定向后，也是相对路径解析基准）。
 * @property siteId 命中的站点提取器标识；由通用 Readability 兜底提取时为 `null`。
 * @property contentHtml 已通过 [com.crayon.web.reader.sanitize.ArticleSanitizer] 白名单清洗，可安全进入 ReaderWebView。
 */
data class ArticleDocument(
    val id: String,
    val sourceUrl: String,
    val finalUrl: String,
    val siteId: String?,
    val title: String,
    val byline: String?,
    val publishedAt: String?,
    val contentHtml: String,
    val plainText: String,
    val headings: List<ArticleHeading>,
    val meta: ExtractionMeta,
    val imageUrls: List<String> = emptyList(),
) {
    /** 正文首张可用图片（供分享卡片、朗读通知封面等直接复用，避免主线程二次解析 HTML）。 */
    val coverUrl: String?
        get() = imageUrls.firstOrNull()
}

/**
 * 正文提取元数据，用于缓存失效判断与提取质量诊断。
 *
 * @property extractedAt 提取完成时间戳（毫秒，Unix Epoch）。
 * @property contentHash 清洗后 [ArticleDocument.contentHtml] 的 SHA-256 摘要。
 * @property ruleSetVersion 当前生效的远程站点规则快照版本；变化后可使旧正文缓存失效。
 */
data class ExtractionMeta(
    val parserId: String?,
    val parserVersion: Int?,
    val normalizerVersion: Int,
    val sanitizerVersion: Int,
    val extractedAt: Long,
    val contentHash: String,
    val ruleSetVersion: String = "",
    val diagnostics: Map<String, String> = emptyMap(),
)

/**
 * 提取器产出的原始候选正文（尚未标准化与白名单清洗）。
 *
 * @property imageSourceAttributes 站点规则追加的懒加载图片属性名，会在标准化阶段优先于默认属性列表解析。
 */
data class ExtractedArticle(
    val title: String,
    val contentHtml: String,
    val byline: String? = null,
    val publishedAt: String? = null,
    val imageSourceAttributes: List<String> = emptyList(),
)

/** 阅读管线提取失败分类。 */
enum class ReaderFailureReason {
    /** 原始 HTML 字符数超过上限。 */
    INPUT_TOO_LARGE,

    /** 无任何提取器命中有效正文或 URL 非法。 */
    EXTRACTION_FAILED,

    /** 候选正文未通过文本长度、链接密度、登录墙或结构块数量门槛。 */
    LOW_QUALITY,

    /** 标准化或白名单清洗后正文为空或长度低于下限。 */
    SANITIZE_FAILED,
}

/** 阅读管线提取结果。 */
sealed interface ReaderResult {
    data class Success(val document: ArticleDocument) : ReaderResult

    data class Failure(
        val reason: ReaderFailureReason,
        val message: String,
        val diagnostics: Map<String, String> = emptyMap(),
    ) : ReaderResult
}
