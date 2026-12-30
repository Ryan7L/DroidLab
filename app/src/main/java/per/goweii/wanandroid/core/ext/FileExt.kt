package per.goweii.wanandroid.core.ext

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import per.goweii.wanandroid.app.runtime.AppManager
import java.io.File

/** 获取文件的 `content://` 分享 Uri（统一通过应用声明的 `.fileprovider`）。 */
fun File.getFileUri(context: Context = AppManager.app): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", this)

/** 通过系统安装器安装本地 APK 文件。 */
fun Context.installApk(file: File?) {
    if (file == null || !file.exists() || !file.isFile) return
    val intent = Intent(Intent.ACTION_VIEW).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        setDataAndType(file.getFileUri(this@installApk), "application/vnd.android.package-archive")
    }
    startActivity(intent)
}

/** 通过系统安装器安装指定路径的本地 APK 文件。 */
fun Context.installApk(filePath: String?) {
    if (filePath.isNullOrBlank()) return
    installApk(File(filePath))
}
