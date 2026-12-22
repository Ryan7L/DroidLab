package com.crayon.web.browser

import android.webkit.WebSettings

/** WebView 运行模式，用于区分原网页浏览与本地阅读模板的排版/暗黑策略。 */
enum class WebPageProfile {
    /** 原网页模式：开启文本自动缩放，按系统/应用深色模式交由 WebView 适配。 */
    BROWSER,

    /** 阅读模式：关闭算法暗黑化与文本自动缩放，由自研 CSS 完整控制配色与排版。 */
    READER,
}

/**
 * WebView 安全与兼容配置快照。
 *
 * 预设工厂 [browser] 与 [reader] 默认禁用文件/ContentProvider 访问，避免本地路径泄露。
 */
data class WebViewConfig(
    val profile: WebPageProfile,
    val javaScriptEnabled: Boolean,
    val domStorageEnabled: Boolean,
    val fileAccessEnabled: Boolean,
    val contentAccessEnabled: Boolean,
    val mixedContentMode: Int,
    val thirdPartyCookiesEnabled: Boolean,
    val supportZoom: Boolean,
    val cacheMode: Int = WebSettings.LOAD_DEFAULT,
    val userAgent: String? = null,
    val blockNetworkLoads: Boolean = false,
    val mediaPlaybackRequiresUserGesture: Boolean = true,
) {
    companion object {
        /** 原网页默认配置：允许站点 JS、DOM Storage 与兼容模式混合内容。 */
        fun browser(): WebViewConfig = WebViewConfig(
            profile = WebPageProfile.BROWSER,
            javaScriptEnabled = true,
            domStorageEnabled = true,
            fileAccessEnabled = false,
            contentAccessEnabled = false,
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE,
            thirdPartyCookiesEnabled = true,
            supportZoom = false,
        )

        /** 阅读模式配置：禁用 DOM Storage、第三方 Cookie 与混合内容，仅运行本地安全来源脚本。 */
        fun reader(): WebViewConfig = WebViewConfig(
            profile = WebPageProfile.READER,
            javaScriptEnabled = true,
            domStorageEnabled = false,
            fileAccessEnabled = false,
            contentAccessEnabled = false,
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW,
            thirdPartyCookiesEnabled = false,
            supportZoom = false,
        )
    }
}
