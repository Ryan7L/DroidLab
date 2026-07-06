package com.ryan.devdroid.ui.trending

enum class TrendingPlatform(
    val displayName: String,
    val code: String,
    val category: String,
) {
    
    
    FTPOJIE("吾爱破解", "ftpojie", "技术、软件、安全"),
    JUEJIN("掘金", "juejin", "编程、技术文章"),
    STACKOVERFLOW("Stack Overflow", "stackoverflow", "编程问答、技术讨论"),
    GITHUB("GitHub Trending", "github", "开源项目、编程语言"),
    VTEX("V2EX", "vtex", "技术、编程、创意"),
    
    
    
    BAIDU("百度热搜", "baidu", "社会热点、娱乐、事件"),
    SSPAI("少数派", "sspai", "科技、数码、生活方式"),
    WEIBO("微博热搜", "weibo", "社交媒体热点、娱乐、事件"),
    ZHIHU("知乎热榜", "zhihu", "问答、深度内容、社会热点"),
    TSKR("36氪", "tskr", "科技创业、商业资讯"),
    BILIBILI("哔哩哔哩", "bilibili", "视频、动漫、游戏、生活"),
    DOUBAN("豆瓣", "douban", "书影音、文化、讨论"),
    HUPU("虎扑", "hupu", "体育、游戏、数码"),
    TIEBA("百度贴吧", "tieba", "兴趣社区、话题讨论"),
    DOUYIN("抖音", "douyin", "短视频热点、娱乐"),
    JINRITOUTIAO("今日头条", "jinritoutiao", "新闻、热点事件"),
    HACKERNEWS("Hacker News", "hackernews", "科技新闻、创业、编程"),
    SINA_FINANCE("新浪财经", "sina_finance", "财经新闻、股市资讯"),
    EASTMONEY("东方财富", "eastmoney", "财经资讯、投资理财"),
    XUEQIU("雪球", "xueqiu", "股票投资、财经社区"),
    CLS("财联社", "cls", "财经快讯、市场动态"),
    TENXUNWANG("腾讯网", "tenxunwang", "综合新闻、娱乐、科技");
    companion object {
        /**
         * 「技术类」平台子集:吾爱破解、掘金、Stack Overflow、GitHub Trending、V2EX。
         * 单独提出来作为一个 List,而不是每次用到时都手写一遍这五个常量,
         * 避免后续增删这个分组时要改多个地方。
         */
        private val TECH_PLATFORMS = listOf( JUEJIN)
        
        /**
         * 从技术类平台(吾爱破解/掘金/Stack Overflow/GitHub Trending/V2EX)中随机返回一个。
         *
         * 用途:比如首页"今日热点"模块默认展示的平台不想每次都固定同一个,
         * 用这个方法随机挑一个技术类平台作为初始展示对象。
         */
        fun randomTechPlatform(): TrendingPlatform = TECH_PLATFORMS.random()
    }
    
}