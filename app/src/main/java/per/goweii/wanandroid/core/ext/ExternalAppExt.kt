package per.goweii.wanandroid.core.ext

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.toast.ToastMaker

const val PACKAGE_QQ = "com.tencent.mobileqq"
const val PACKAGE_WECHAT = "com.tencent.mm"

/** 使用系统外部浏览器打开链接。 */
fun Context.openBrowser(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
    }
}

fun Context.openOrCopyQQ(qq: String) {
    if (!openQQChat(qq)) {
        copyText(qq)
        ToastMaker.showShort(getString(R.string.external_contact_copied))
    }
}

fun Context.openQQChat(qq: String): Boolean =
    openSchemeUrl(PACKAGE_QQ, "mqqwpa://im/chat?chat_type=wpa&uin=$qq", newTask = true)

fun Context.openQQGroup(group: String): Boolean =
    openSchemeUrl(PACKAGE_QQ, "mqqwpa://im/chat?chat_type=group&uin=$group")

fun Context.joinQQGroup(key: String): Boolean =
    openSchemeUrl(
        PACKAGE_QQ,
        "mqqopensdkapi://bizAgent/qm/qr?url=http%3A%2F%2Fqm.qq.com%2Fcgi-bin%2Fqm%2Fqr%3Ffrom%3Dapp%26p%3Dandroid%26k%3D$key"
    )

fun Context.openWechatQRCode(): Boolean = openApp(PACKAGE_WECHAT) {
    putExtra("LauncherUI.From.Scaner.Shortcut", true)
}

fun Context.openZFBScan(): Boolean =
    openSchemeUrl("com.eg.android.AlipayGphone", "alipayqr://platformapi/startapp?saId=10000007")

private fun Context.openSchemeUrl(
    packageName: String,
    url: String,
    newTask: Boolean = false
): Boolean = try {
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).setPackage(packageName)
    if (newTask) intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
    startActivity(intent)
    true
} catch (_: Exception) {
    false
}

private fun Context.openApp(packageName: String, extra: Intent.() -> Unit = {}): Boolean = try {
    val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
    intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
    intent.action = Intent.ACTION_VIEW
    intent.extra()
    startActivity(intent)
    true
} catch (_: Exception) {
    false
}
