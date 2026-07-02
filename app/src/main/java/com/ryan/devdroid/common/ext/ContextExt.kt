package com.ryan.devdroid.common.ext

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import java.io.File


/**
 * 判断外部存储是否已挂载且可读写。
 *
 * 注意：
 * - 这里的“外部存储”不一定是真实的物理 SD 卡，
 *   在现代 Android 设备上通常对应 `/storage/emulated/0`。
 * - 推荐仅用于需要访问共享存储时的状态检查。
 */
private fun isExternalStorageWritable(): Boolean {
    return Environment.MEDIA_MOUNTED == Environment.getExternalStorageState()
}

/**
 * 获取应用首选的缓存目录。
 *
 * 优先返回外部缓存目录（[Context.externalCacheDir]），
 * 当外部存储不可用时自动回退到内部缓存目录（[Context.cacheDir]）。
 *
 * 返回的目录属于应用私有目录：
 * - 卸载应用后会自动删除。
 * - 无需额外存储权限。
 * - 系统可能在存储空间不足时清理缓存内容。
 *
 * 示例：
 * ```
 * val imageFile = File(context.cacheDirectory, "avatar.png")
 * ```
 */
val Context.cacheDirectory: File
    get() = if (isExternalStorageWritable()) {
        externalCacheDir ?: cacheDir
    } else {
        cacheDir
    }

/**
 * 获取应用内部文件目录。
 *
 * 对应：
 * ```
 * /data/data/<package>/files
 * ```
 *
 * 特点：
 * - 仅当前应用可访问。
 * - 卸载应用后自动删除。
 * - 不会被系统自动清理。
 * - 适合存储用户数据、配置文件和持久化内容。
 */
val Context.filesDirectory: File
    get() = filesDir

/**
 * 获取缓存目录总大小，并格式化为可读字符串。
 *
 * 例如：
 * ```
 * 512B
 * 1.25KB
 * 15.80MB
 * 2.31GB
 * ```
 *
 * @return 格式化后的缓存大小字符串。
 */
fun Context.getCacheDirSize(): String {
    return cacheDirectory.getSize().formatFileSize()
}

/**
 * 清空应用缓存目录。
 *
 * 会递归删除 [cacheDirectory] 下的所有文件和子目录。
 *
 * 注意：
 * - 不会影响 [filesDirectory] 中的持久化数据。
 * - 删除后，缓存目录会在后续访问时由系统自动重新创建。
 * - 建议在后台线程执行，避免阻塞主线程。
 */
fun Context.clearCacheDir() {
    cacheDirectory.deleteRecursively()
}


fun Context.openBrowser(url: String) {
    runCatching {
        Intent(Intent.ACTION_VIEW, url.toUri()).run {
            startActivity(this)
        }
        
    }
}


// ----------------------------------------------------------------
// QQ
// ----------------------------------------------------------------

/** 打开指定 QQ 单聊页面 */
fun Context.openQQChat(qq: String): Boolean = runCatching {
    val uri = Uri.parse("mqqwpa://im/chat?chat_type=wpa&uin=$qq")
    startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    })
    true
}.getOrDefault(false)

/** 打开指定 QQ 群聊页面 */
fun Context.openQQGroup(group: String): Boolean = runCatching {
    val uri = Uri.parse("mqqwpa://im/chat?chat_type=group&uin=$group")
    startActivity(Intent(Intent.ACTION_VIEW, uri))
    true
}.getOrDefault(false)

/**
 * 通过官网生成的 Key 加入 QQ 群
 * @param key 由 QQ 官网生成的 Key
 */
fun Context.joinQQGroup(key: String): Boolean = runCatching {
    val uri =
        Uri.parse("mqqopensdkapi://bizAgent/qm/qr?url=http%3A%2F%2Fqm.qq.com%2Fcgi-bin%2Fqm%2Fqr%3Ffrom%3Dapp%26p%3Dandroid%26k%3D$key")
    startActivity(Intent().apply { data = uri })
    true
}.getOrDefault(false)

/** 打开 QQ 首页 */
fun Context.openQQ(): Boolean = openApp("com.tencent.mobileqq")

// ----------------------------------------------------------------
// 微信
// ----------------------------------------------------------------

/** 打开微信首页 */
fun Context.openWechat(): Boolean = openApp("com.tencent.mm")

/** 打开微信扫一扫 */
fun Context.openWechatQRCode(): Boolean = openApp("com.tencent.mm") {
    putExtra("LauncherUI.From.Scaner.Shortcut", true)
}

// ----------------------------------------------------------------
// 支付宝
// ----------------------------------------------------------------

/** 打开支付宝首页 */
fun Context.openAlipay(): Boolean = runCatching {
    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("alipayqr://platformapi/startapp")))
    true
}.getOrDefault(false)

/** 打开支付宝扫一扫 */
fun Context.openAlipayScan(): Boolean = runCatching {
    startActivity(
        Intent(
            Intent.ACTION_VIEW, Uri.parse("alipayqr://platformapi/startapp?saId=10000007")
        )
    )
    true
}.getOrDefault(false)

// ----------------------------------------------------------------
// 内部公共方法
// ----------------------------------------------------------------

/**
 * 通过包名启动 App，启动前可通过 [block] 对 Intent 追加额外参数
 * @param packageName 目标 App 包名
 * @param block 对 Intent 的额外配置，可选
 */
private fun Context.openApp(packageName: String, block: Intent.() -> Unit = {}): Boolean =
    runCatching {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            action = Intent.ACTION_VIEW
            block()
        }
        startActivity(intent)
        true
    }.getOrDefault(false)

/**
 * 获取系统服务的 Context 扩展函数。
 *
 * 利用 reified 泛型在编译期推断服务类型，省去手动传入 serviceClass 或强转的样板代码。
 *
 *
 * @return 对应的系统服务实例，服务不存在时返回 null
 */
inline fun <reified T> Context.systemService(): T? =
    ContextCompat.getSystemService(this, T::class.java)

/**
 * 获取Application级系统服务的 Context 扩展函数。
 *
 * 利用 reified 泛型在编译期推断服务类型，省去手动传入 serviceClass 或强转的样板代码。
 *
 *
 * @return 对应的系统服务实例，服务不存在时返回 null
 */
inline fun <reified T> Context.appSystemService(): T? {
    return applicationContext.systemService<T>()
}

/**
 * 复制文本到剪贴板
 *
 * @param text 复制到剪贴板的文本
 */
fun Context.copy(text: String) =
    systemService<ClipboardManager>()?.setPrimaryClip(ClipData.newPlainText(null, text))


