package per.goweii.wanandroid.data.remote.dto.trending

/**
 * 每日热点新闻平台枚举。
 *
 * @property code 请求 `dailynews?platform=` 接口使用的平台编码
 * @property label 界面展示的平台中文/通用名称
 * @property category 平台所属内容分类
 */
enum class TrendingPlatform(
    val code: String,
    val label: String,
    val category: Category,
) {
    // ── 编程 & 技术 ────────────────────────────────────────────────────
    JUEJIN("juejin", "掘金", Category.TECH),
    V2EX("v2ex", "V2EX", Category.TECH),
    GITHUB("github", "GitHub Trending", Category.TECH),
    HACKERNEWS("hackernews", "Hacker News", Category.TECH),
    FTPJIE("ftpojie", "吾爱破解", Category.TECH),
    SSPAI("sspai", "少数派", Category.TECH),
    STACKOVERFLOW("stackoverflow", "Stack Overflow", Category.TECH),

    // ── 资讯 & 社交 ────────────────────────────────────────────────────
    BAIDU("baidu", "百度热搜", Category.NEWS),
    WEIBO("weibo", "微博热搜", Category.NEWS),
    ZHIHU("zhihu", "知乎热榜", Category.NEWS),
    BILIBILI("bilibili", "哔哩哔哩", Category.NEWS),
    DOUYIN("douyin", "抖音", Category.NEWS),
    JINRITOUTIAO("jinritoutiao", "今日头条", Category.NEWS),
    TIEBA("tieba", "百度贴吧", Category.NEWS),
    TENXUNWANG("tenxunwang", "腾讯网", Category.NEWS),
    DOUBAN("douban", "豆瓣", Category.NEWS),
    HUPU("hupu", "虎扑", Category.NEWS),

    // ── 财经 ───────────────────────────────────────────────────────────
    SINA_FINANCE("sina_finance", "新浪财经", Category.FINANCE),
    EASTMONEY("eastmoney", "东方财富", Category.FINANCE),
    XUEQIU("xueqiu", "雪球", Category.FINANCE),
    CLS("cls", "财联社", Category.FINANCE);

    /** 热点平台内容分组。 */
    enum class Category {
        TECH,
        NEWS,
        FINANCE,
    }

    companion object {
        /** 所有编程与技术类热点平台集合。 */
        val TECH_PLATFORMS: List<TrendingPlatform> = entries.filter { it.category == Category.TECH }

        /** 从技术类平台中随机返回一个枚举项。 */
        fun randomTech(): TrendingPlatform = TECH_PLATFORMS.random()

        /** 按接口平台编码查找枚举项，未命中时返回 `null`。 */
        fun fromCode(code: String): TrendingPlatform? = entries.find { it.code == code }
    }
}
