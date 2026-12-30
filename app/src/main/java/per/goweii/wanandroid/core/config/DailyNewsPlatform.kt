package per.goweii.wanandroid.core.config

/**
 * 发现页编程与开发者技术热榜平台枚举（对接 `https://news.orz.ai/api/v1/dailynews/`）。
 */
enum class DailyNewsPlatform(
    val platformName: String,
    val platformCode: String,
    val contentCategory: String,
) {
    JUEJIN("掘金", "juejin", "编程、技术文章"),
    GITHUB("GitHub Trending", "github", "开源项目、编程语言"),
    V2EX("V2EX", "v2ex", "技术、编程、创意"),
    HELLOGITHUB("HelloGitHub", "hellogithub", "开源项目、GitHub 精选"),
    AIHOT("AI 热点", "aihot", "人工智能、大模型前沿"),
    HACKERNEWS("Hacker News", "hackernews", "科技新闻、创业、编程"),
    HUGGINGFACE("Hugging Face", "huggingface", "AI 模型、开源社区"),
    STACKOVERFLOW("Stack Overflow", "stackoverflow", "编程问答、技术讨论"),
    DEVTO("DEV Community", "devto", "英文技术博客、开发者社区"),
    OSCHINA("开源中国", "oschina", "开源资讯、开发社区"),
    LINUXDO("LINUX DO", "linuxdo", "技术极客、开发讨论"),
    FTPOJIE("吾爱破解", "52pojie", "逆向、软件、安全"),
    FREEBUF("FreeBuf", "freebuf", "网络安全、漏洞研究"),
    SSPAI("少数派", "shaoshupai", "效率工具、开发数码"),
    ;

    companion object {
        val _code2Platform: Map<String, DailyNewsPlatform> by lazy {
            entries.associateBy { it.platformCode }
        }

        @JvmStatic
        fun fromCode(value: String): DailyNewsPlatform =
            _code2Platform[value] ?: JUEJIN

        @JvmStatic
        fun fromCodeOrNull(value: String): DailyNewsPlatform? =
            _code2Platform[value]

        /** 按枚举固定顺序规范化多选平台列表（去重；为空时回退全部平台）。 */
        @JvmStatic
        fun normalizeSelection(platforms: Collection<DailyNewsPlatform>): List<DailyNewsPlatform> {
            val selectedSet = platforms.toSet()
            return entries.filter { it in selectedSet }.ifEmpty { entries }
        }

        /** 解析逗号分隔的已勾选平台编码；旧版无记录或全部失效时回退默认全部平台。 */
        @JvmStatic
        fun parseCodeList(raw: String?): List<DailyNewsPlatform> {
            if (raw.isNullOrBlank()) return entries
            val parsed = raw.split(',').mapNotNull { fromCodeOrNull(it.trim()) }
            return normalizeSelection(parsed)
        }

        @JvmStatic
        fun encodeCodeList(platforms: Collection<DailyNewsPlatform>): String =
            normalizeSelection(platforms).joinToString(",") { it.platformCode }
    }
}
