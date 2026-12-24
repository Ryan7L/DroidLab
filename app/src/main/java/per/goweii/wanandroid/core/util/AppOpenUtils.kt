package per.goweii.wanandroid.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * 第三方应用唤起扩展（原 `AppOpenUtils.java` 的 Kotlin 扩展化）。
 * 全部以 [Context] 为接收者，返回是否成功唤起。
 */
fun Context.openQQChat(qq: String): Boolean =
    openSchemeUrl("mqqwpa://im/chat?chat_type=wpa&uin=$qq", newTask = true)

fun Context.openQQGroup(group: String): Boolean =
    openSchemeUrl("mqqwpa://im/chat?chat_type=group&uin=$group")

fun Context.joinQQGroup(key: String): Boolean =
    openSchemeUrl("mqqopensdkapi://bizAgent/qm/qr?url=http%3A%2F%2Fqm.qq.com%2Fcgi-bin%2Fqm%2Fqr%3Ffrom%3Dapp%26p%3Dandroid%26k%3D$key")

fun Context.openWechat(): Boolean = openApp(AppInfoUtils.PackageName.WECHAT)

fun Context.openWechatQRCode(): Boolean = openApp(AppInfoUtils.PackageName.WECHAT) {
    putExtra("LauncherUI.From.Scaner.Shortcut", true)
}

fun Context.openQQ(): Boolean = openApp(AppInfoUtils.PackageName.QQ)

fun Context.openZFBScan(): Boolean = openSchemeUrl("alipayqr://platformapi/startapp?saId=10000007")

fun Context.openZFB(): Boolean = openSchemeUrl("alipayqr://platformapi/startapp")

private fun Context.openSchemeUrl(url: String, newTask: Boolean = false): Boolean = try {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    if (newTask) intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
    startActivity(intent)
    true
} catch (e: Exception) {
    false
}

private fun Context.openApp(packageName: String, extra: Intent.() -> Unit = {}): Boolean = try {
    val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
    intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
    intent.action = Intent.ACTION_VIEW
    intent.extra()
    startActivity(intent)
    true
} catch (e: Exception) {
    false
}
