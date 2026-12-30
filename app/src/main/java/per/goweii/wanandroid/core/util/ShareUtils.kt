package per.goweii.wanandroid.core.util

import per.goweii.wanandroid.core.ext.getFileUri
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.ui.toast.ToastMaker
import java.io.File

/**
 * 在 IO 线程压缩并缓存 [bitmap]，完成后释放位图并在主线程安全拉起系统分享选择器。
 */
fun ComponentActivity.shareBitmapAsync(bitmap: Bitmap) {
    lifecycleScope.launch {
        val file = withContext(Dispatchers.IO) {
            try {
                BitmapUtils.saveBitmapToCache(bitmap)
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
        if (file == null) {
            ToastMaker.showShort(getString(R.string.save_failed))
            return@launch
        }
        if (isFinishing || isDestroyed) return@launch
        shareImageFile(file)
    }
}

/**
 * 通过应用 `FileProvider` 分享本地图片文件，显式附加临时读取权限与 `ClipData`。
 */
fun Context.shareImageFile(file: File, mimeType: String = "image/jpeg"): Boolean {
    val uri = runCatching { file.getFileUri() }.getOrNull() ?: run {
        ToastMaker.showShort(getString(R.string.save_failed))
        return false
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, null).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        startActivity(chooser)
        true
    } catch (_: ActivityNotFoundException) {
        ToastMaker.showShort(getString(R.string.web_external_unavailable))
        false
    }
}
