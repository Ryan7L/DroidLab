package per.goweii.wanandroid.core.web.reader.rules

import per.goweii.wanandroid.data.remote.dto.developer.ReaderRuleDto
import com.crayon.web.reader.extract.SelectorSiteExtractor
import com.crayon.web.reader.extract.SiteExtractor
import com.crayon.web.reader.extract.SiteExtractorMatch
import com.crayon.web.util.ContentUtils
import org.jsoup.Jsoup

/**
 * 把服务端下发的 reader_rules.json 转成真正的站点提取器。
 *
 * 远程规则只包含数据（域名、正则、CSS selector），不包含可执行 CSS/JS。
 */
object WanReaderRuleMapper {

    /**
     * 将远程规则列表映射为合法的 [SiteExtractor] 集合，自动忽略格式无效或被禁用的规则。
     */
    fun map(rules: List<ReaderRuleDto>): List<SiteExtractor> {
        val activeRulesByPlatform = LinkedHashMap<String, ReaderRuleDto>()
        // 同一平台以最后一条为准；最后一条禁用会关闭对应远程覆盖，内置规则仍可兜底。
        for (rawRule in rules) {
            val platform = rawRule.platform.trim().lowercase()
            if (platform.isBlank()) continue
            if (!rawRule.enabled) {
                activeRulesByPlatform.remove(platform)
            } else {
                activeRulesByPlatform[platform] = rawRule
            }
        }
        return activeRulesByPlatform.mapNotNull { [platform, rule] -> toExtractor(platform, rule) }
    }

    /** 校验单条远程规则的 CSS 选择器与域名匹配项，通过后构造 [SelectorSiteExtractor]。 */
    private fun toExtractor(platform: String, rule: ReaderRuleDto): SiteExtractor? {
        val extractConfig = rule.extract ?: return null
        if (extractConfig.content.isEmpty() || extractConfig.title.isEmpty()) return null
        if (!selectorsAreValid(extractConfig.title) ||
            !selectorsAreValid(extractConfig.byline) ||
            !selectorsAreValid(extractConfig.publishedAt) ||
            !selectorsAreValid(extractConfig.content) ||
            !selectorsAreValid(extractConfig.remove)
        ) {
            return null
        }

        val matchRules = buildList {
            buildMatchRule(rule.domain, rule.urlRegex)?.let(::add)
            buildMatchRule(rule.altDomain, rule.altUrlRegex)?.let(::add)
        }
        if (matchRules.isEmpty()) return null

        val validImageAttrs = extractConfig.imageAttrs.filter { IMAGE_ATTRIBUTE_NAME.matches(it) }
        return SelectorSiteExtractor(
            id = "remote:$platform",
            siteId = SITE_ID_ALIASES[platform] ?: platform,
            version = computeRuleVersion(platform, rule),
            priority = SelectorSiteExtractor.DEFAULT_PRIORITY,
            matchRules = matchRules,
            titleSelectors = extractConfig.title,
            bylineSelectors = extractConfig.byline,
            publishedAtSelectors = extractConfig.publishedAt,
            contentSelectors = extractConfig.content,
            removeSelectors = extractConfig.remove,
            imageSourceAttributes = validImageAttrs,
        )
    }

    /** 归一化域名（去 `www.` 前缀）并校验可选 URL 正则长度与语法，非法配置返回 `null`。 */
    private fun buildMatchRule(domain: String, urlRegex: String): SiteExtractorMatch? {
        val host = domain.trim().lowercase().removePrefix("www.")
        if (host.isBlank() || !HOST_PATTERN.matches(host) || !host.contains('.')) return null
        val regex = urlRegex.trim().takeIf { it.isNotEmpty() }
        // 限制正则长度并在映射期预编译，避免异常下发导致运行时崩溃或灾难性回溯。
        if (regex != null && (regex.length > MAX_REGEX_LENGTH || runCatching { Regex(regex) }.isFailure)) {
            return null
        }
        return SiteExtractorMatch(hosts = listOf(host), urlRegex = regex)
    }

    /** 在空 DOM 片段上预演 Jsoup 选择器解析，提前过滤语法非法或过长的选择器。 */
    private fun selectorsAreValid(selectors: List<String>): Boolean =
        selectors.all { selector ->
            selector.isNotBlank() &&
                selector.length <= MAX_SELECTOR_LENGTH &&
                runCatching { Jsoup.parseBodyFragment("").select(selector) }.isSuccess
        }

    /**
     * 基于规则完整语义字段计算正整数指纹；
     * 域名、正则或 selector 任何变化都会改变 parserVersion，从而让旧的 ArticleDocument 缓存自动失效。
     */
    private fun computeRuleVersion(platform: String, rule: ReaderRuleDto): Int {
        val extractConfig = rule.extract
        val canonicalSignature = listOf(
            platform,
            rule.domain.trim().lowercase(),
            rule.urlRegex.trim(),
            rule.altDomain.trim().lowercase(),
            rule.altUrlRegex.trim(),
            extractConfig?.title.orEmpty().joinToString(","),
            extractConfig?.byline.orEmpty().joinToString(","),
            extractConfig?.publishedAt.orEmpty().joinToString(","),
            extractConfig?.content.orEmpty().joinToString(","),
            extractConfig?.remove.orEmpty().joinToString(","),
            extractConfig?.imageAttrs.orEmpty().joinToString(","),
        ).joinToString("|")
        // 屏蔽符号位确保非负，且避免返回 0 以区别于“未版本号化”的默认占位值。
        val hashInt = ContentUtils.sha256Hex(canonicalSignature).take(8).toLong(16).toInt() and 0x7fffffff
        return if (hashInt == 0) 1 else hashInt
    }

    private const val MAX_SELECTOR_LENGTH = 512
    private const val MAX_REGEX_LENGTH = 512
    private val HOST_PATTERN = Regex("[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?")
    private val IMAGE_ATTRIBUTE_NAME = Regex("[A-Za-z0-9_-]+")

    /** 服务端平台标识与内置 [SiteExtractor.siteId] 的别名映射，保证元数据兜底能正确关联。 */
    private val SITE_ID_ALIASES = mapOf("weixin" to "wechat")
}
