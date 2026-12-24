package per.goweii.wanandroid.core.util

import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

/**
 * 获取文件的分享 Uri（原 `UriUtils.getFileUri` 的 Kotlin 扩展化）：
 * Android N+ 通过 FileProvider 生成 content:// Uri，低版本回退 file://。
 */
fun File.getFileUri(): Uri {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        val context = Utils.getAppContext()
        return FileProvider.getUriForFile(context, context.packageName + ".file.path.share", this)
    }
    return Uri.fromFile(this)
}
