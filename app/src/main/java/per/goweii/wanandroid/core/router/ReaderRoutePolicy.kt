package per.goweii.wanandroid.core.router

import com.crayon.web.util.ContentUtils
import java.net.URI
import java.util.Locale

/** 页面打开模式意图，由具体业务入口显式声明。 */
enum class OpenModeIntent {
    /** 内容阅读入口（文章/问答/稍后阅读/阅读历史/发现热榜）：除网页专属黑名单外默认进入阅读模式。 */
    PREFER_READER,
    
    /** 通用或未知入口（收藏网址/扫码/剪贴板/外部深链/站内消息）：默认进入网页模式。 */
    PREFER_WEB,
    
    /** 功能型页面（隐私政策/关于页/开源致谢/活动 Banner/链接校验）：强制进入网页模式。 */
    FORCE_WEB,
}

/** 最终落地页面类型。 */
enum class OpenDestination {
    READER,
    WEB,
}

/**
 * 统一的「阅读模式 vs 网页模式」路由决策器（纯 Kotlin 实现，便于 JVM 单元测试）。
 *
 * 决策规则：
 * 1. `FORCE_WEB` / `PREFER_WEB`：直接落地网页模式；
 * 2. `PREFER_READER`：
 *    - 若命中「强制网页黑名单」（非 HTTP(S)、文件下载、音视频平台、协作文档/在线工具、登录授权页、纯域名首页或站内功能页），
 *      跳过阅读提取直达网页模式，避免无谓的抓取等待与二次降级；
 *    - 其余文章、问答、技术博文、GitHub README/Issue、Hugging Face 模型卡等默认进入阅读模式。
 */
object ReaderRoutePolicy {
    
    private val WEB_ONLY_EXTENSIONS = setOf(
        ".pdf", ".apk", ".zip", ".rar", ".7z", ".tar", ".gz",
        ".dmg", ".exe", ".msi", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx",
        ".mp4", ".mp3", ".m3u8", ".mov", ".avi", ".mkv", ".webm",
    )
    
    private val VIDEO_AND_AUDIO_HOSTS = setOf(
        "bilibili.com",
        "b23.tv",
        "youtube.com",
        "youtu.be",
        "douyin.com",
        "v.qq.com",
        "youku.com",
        "iqiyi.com",
        "vimeo.com",
        "twitch.tv",
        "tiktok.com",
        "music.163.com",
        "y.qq.com",
        "ximalaya.com",
        "xiaoyuzhoufm.com",
    )
    
    private val INTERACTIVE_TOOL_AND_DOC_HOSTS = setOf(
        "feishu.cn",
        "larkoffice.com",
        "yuque.com",
        "docs.qq.com",
        "notion.so",
        "notion.site",
        "shimo.im",
        "kdocs.cn",
        "docs.google.com",
        "sheets.google.com",
        "slides.google.com",
        "drive.google.com",
        "codepen.io",
        "codesandbox.io",
        "stackblitz.com",
        "jsfiddle.net",
        "figma.com",
        "excalidraw.com",
        "processon.com",
        "canva.com",
        "caniuse.com",
        "regex101.com",
        "json.cn",
    )
    
    private val AUTH_PATH_SEGMENTS = setOf(
        "login",
        "signin",
        "sign-in",
        "signup",
        "sign-up",
        "register",
        "oauth",
        "oauth2",
        "authorize",
        "sso",
    )
    
    private val WAN_FUNCTIONAL_PATHS = setOf(
        "tools",
        "navi",
        "index",
        "user",
        "lg",
    )
    
    private val ARTICLE_QUERY_KEYS = setOf(
        "id",
        "aid",
        "p",
        "s",
        "t",
        "post",
        "article",
        "__biz",
    )
    
    fun decide(
        url: String?,
        intent: OpenModeIntent,
    ): OpenDestination {
        if (intent != OpenModeIntent.PREFER_READER) {
            return OpenDestination.WEB
        }
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isEmpty() || isWebOnlyUrl(trimmed)) {
            return OpenDestination.WEB
        }
        return OpenDestination.READER
    }
    
    /** 判断 URL 是否属于不适合阅读正文提取的网页专属形态。 */
    fun isWebOnlyUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!ContentUtils.isHttpOrHttps(trimmed)) return true
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return true
        val host = uri.host?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: return true
        val rawPath = uri.rawPath.orEmpty()
        val normalizedPath = rawPath.lowercase(Locale.US)
        
        // 1. 二进制文件与流媒体直链
        if (WEB_ONLY_EXTENSIONS.any { normalizedPath.endsWith(it) }) return true
        
        // 2. 音视频与直播站点
        if (VIDEO_AND_AUDIO_HOSTS.any { ContentUtils.hostMatches(host, it) }) return true
        
        // 3. 在线协作文档、白板与交互式开发工具
        if (INTERACTIVE_TOOL_AND_DOC_HOSTS.any { ContentUtils.hostMatches(host, it) }) return true
        
        val segments = normalizedPath.split('/').filter { it.isNotBlank() }
        
        // 4. 登录/授权路径（首两段命中认证关键字）
        if (segments.take(2).any { it in AUTH_PATH_SEGMENTS }) return true
        
        // 5. 玩安卓站内非文章功能页
        if (ContentUtils.hostMatches(host, "wanandroid.com") &&
            segments.firstOrNull() in WAN_FUNCTIONAL_PATHS
        ) {
            return true
        }
        
        // 6. 纯域名根首页（无路径且无文章标识查询参数）
        if (segments.isEmpty() && !hasArticleQueryParam(uri.rawQuery)) {
            return true
        }
        
        return false
    }
    
    private fun hasArticleQueryParam(rawQuery: String?): Boolean {
        if (rawQuery.isNullOrBlank()) return false
        return rawQuery.split('&').any { pair ->
            val key = pair.substringBefore('=').lowercase(Locale.US)
            key in ARTICLE_QUERY_KEYS && pair.substringAfter('=', "").isNotBlank()
        }
    }
}
