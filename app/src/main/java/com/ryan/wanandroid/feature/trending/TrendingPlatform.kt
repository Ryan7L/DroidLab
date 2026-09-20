package com.ryan.wanandroid.feature.trending

import com.ryan.wanandroid.R

enum class TrendingPlatform(
    val displayNameRes: Int,
    val code: String,
    val categoryRes: Int,
) {
    
    
    FTPOJIE(R.string.platform_52pojie, "ftpojie", R.string.platform_52pojie_category),
    JUEJIN(R.string.platform_juejin, "juejin", R.string.platform_juejin_category),
    STACKOVERFLOW(R.string.stack_overflow, "stackoverflow", R.string.platform_stackoverflow_category),
    GITHUB(R.string.github_trending, "github", R.string.platform_github_category),
    VTEX(R.string.v2ex, "vtex", R.string.platform_v2ex_category),
    
    
    
    BAIDU(R.string.platform_baidu, "baidu", R.string.platform_baidu_category),
    SSPAI(R.string.platform_sspai, "sspai", R.string.platform_sspai_category),
    WEIBO(R.string.platform_weibo, "weibo", R.string.platform_weibo_category),
    ZHIHU(R.string.platform_zhihu, "zhihu", R.string.platform_zhihu_category),
    TSKR(R.string.platform_36kr, "tskr", R.string.platform_36kr_category),
    BILIBILI(R.string.platform_bilibili, "bilibili", R.string.platform_bilibili_category),
    DOUBAN(R.string.platform_douban, "douban", R.string.platform_douban_category),
    HUPU(R.string.platform_hupu, "hupu", R.string.platform_hupu_category),
    TIEBA(R.string.platform_tieba, "tieba", R.string.platform_tieba_category),
    DOUYIN(R.string.platform_douyin, "douyin", R.string.platform_douyin_category),
    JINRITOUTIAO(R.string.platform_toutiao, "jinritoutiao", R.string.platform_toutiao_category),
    HACKERNEWS(R.string.hacker_news, "hackernews", R.string.platform_hackernews_category),
    SINA_FINANCE(R.string.platform_sina_finance, "sina_finance", R.string.platform_sina_finance_category),
    EASTMONEY(R.string.platform_eastmoney, "eastmoney", R.string.platform_eastmoney_category),
    XUEQIU(R.string.platform_xueqiu, "xueqiu", R.string.platform_xueqiu_category),
    CLS(R.string.platform_cls, "cls", R.string.platform_cls_category),
    TENXUNWANG(R.string.platform_tencent, "tenxunwang", R.string.platform_tencent_category);
    companion object {
        private val TECH_PLATFORMS = listOf( JUEJIN)
        
        fun randomTechPlatform(): TrendingPlatform = TECH_PLATFORMS.random()
    }
    
}
