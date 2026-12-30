package per.goweii.wanandroid.data.remote.dto.trending

/**
 * 每日编程热点平台枚举（与 `https://news.orz.ai/api/v1/dailynews/` 平台编码一致）。
 *
 * @property code 请求 `dailynews/?platform=` 接口使用的平台编码
 * @property label 界面展示的平台中文/通用名称
 * @property category 平台所属技术分类
 */
enum class TrendingPlatform(
    val code: String,
    val label: String,
    val category: Category,
) {
    JUEJIN("juejin", "掘金", Category.TECH),
    GITHUB("github", "GitHub Trending", Category.TECH),
    V2EX("v2ex", "V2EX", Category.TECH),
    HELLOGITHUB("hellogithub", "HelloGitHub", Category.TECH),
    AIHOT("aihot", "AI 热点", Category.AI),
    HACKERNEWS("hackernews", "Hacker News", Category.TECH),
    HUGGINGFACE("huggingface", "Hugging Face", Category.AI),
    STACKOVERFLOW("stackoverflow", "Stack Overflow", Category.TECH),
    DEVTO("devto", "DEV Community", Category.TECH),
    OSCHINA("oschina", "开源中国", Category.TECH),
    LINUXDO("linuxdo", "LINUX DO", Category.TECH),
    FTPJIE("52pojie", "吾爱破解", Category.SECURITY),
    FREEBUF("freebuf", "FreeBuf", Category.SECURITY),
    SSPAI("shaoshupai", "少数派", Category.TECH),
    ;

    enum class Category {
        TECH,
        AI,
        SECURITY,
    }

    companion object {
        val TECH_PLATFORMS: List<TrendingPlatform> = entries

        fun randomTech(): TrendingPlatform = TECH_PLATFORMS.random()

        fun fromCode(code: String): TrendingPlatform? = entries.find { it.code == code }
    }
}
