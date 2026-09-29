package com.ryan.dev.data.remote.dto.trendingdto

/**
 * 每日热点新闻平台枚举
 *
 * 基于 [每日热点新闻 API](https://news.orz.ai/api/v1/dailynews) 支持的平台列表。
 * [code] 为 API 请求参数值，[category] 用于按类型筛选。
 *
 * @param code   API 平台代码
 * @param label  平台中文名称
 * @param category 平台分类
 */
enum class TrendingPlatform(
    val code: String,
    val label: String,
    val category: Category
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

    /** 平台分类 */
    enum class Category {
        /** 编程 & 技术 */
        TECH,
        /** 资讯 & 社交 */
        NEWS,
        /** 财经 */
        FINANCE
    }

    companion object {
        /**
         * 编程 & 技术类平台列表
         */
        val TECH_PLATFORMS: List<TrendingPlatform> = entries.filter { it.category == Category.TECH }

        /**
         * 随机获取一个编程 & 技术类平台
         */
        fun randomTech(): TrendingPlatform = TECH_PLATFORMS.random()

        /**
         * 通过 API 平台代码查找枚举值
         */
        fun fromCode(code: String): TrendingPlatform? = entries.find { it.code == code }
    }
}