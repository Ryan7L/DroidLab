package per.goweii.wanandroid.core.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils

/**
 * 系统分享扩展（原 `ShareUtils.java` 的 Kotlin 扩展化）。
 */
fun Context.shareBitmap(bitmap: Bitmap) {
    val file = BitmapUtils.saveBitmapToCache(bitmap)
    bitmap.recycle()
    if (file == null) return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/*"
        putExtra(Intent.EXTRA_STREAM, UriUtils.getFileUri(file))
    }
    try {
        startActivity(Intent.createChooser(intent, null))
    } catch (e: ActivityNotFoundException) {
        e.printStackTrace()
    }
}

fun Context.shareLink(url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    try {
        startActivity(Intent.createChooser(intent, null))
    } catch (e: ActivityNotFoundException) {
        e.printStackTrace()
    }
}
