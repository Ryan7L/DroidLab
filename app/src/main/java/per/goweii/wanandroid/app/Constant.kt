package per.goweii.wanandroid.app

import com.crayon.web.browser.WebAssetHost
import java.net.URI

/**
 * 应用全局静态常量。
 */
object Constant {
    const val LOCAL_DOC_ASSET_PATH_PREFIX = "/assets/doc/"
    const val PRIVACY_POLICY_URL =
        "${WebAssetHost.ORIGIN}${LOCAL_DOC_ASSET_PATH_PREFIX}privacy_policy.html"
    
    const val BROWSER_UA =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/99.0.4844.84 Safari/537.36"
    
    /** 判断 URL 是否为应用内置安全文档资产（防止 `..` 路径穿越或伪造宿主域名）。 */
    fun isLocalDocAssetUrl(url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        val uri = runCatching { URI(trimmed).normalize() }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
                uri.host.equals(WebAssetHost.HOST, ignoreCase = true) &&
                uri.path.orEmpty().startsWith(LOCAL_DOC_ASSET_PATH_PREFIX)
    }
}
