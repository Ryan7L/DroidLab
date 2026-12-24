package per.goweii.wanandroid.core.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * 系统 Intent 跳转扩展（原 `IntentUtils.java` 的 Kotlin 扩展化，仅保留实际使用的浏览器打开能力）。
 */
fun Context.openBrowser(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        e.printStackTrace()
    }
}
