package per.goweii.wanandroid.feature.reader.preview

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Intent
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.crayon.web.reader.ReaderImageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.toast.ToastMaker
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 图片预览的保存到相册与系统分享：下载原图、MIME 推断、MediaStore / 旧版落盘与 FileProvider 分享缓存。
 *
 * 原 ImagePreviewActivity 的 saveCurrentImage / shareCurrentImage 及其下载、MIME 辅助迁入；
 * 只持有 Activity、当前图片回调与 showHint 回调。
 */
class ImagePreviewSaveShareDelegate(
    private val activity: ComponentActivity,
    private val currentItem: () -> ReaderImageItem?,
    private val showHint: (String) -> Unit,
) {
    private var isSavingOrSharing: Boolean = false

    fun saveCurrentImage() {
        if (isSavingOrSharing) return
        val item = currentItem() ?: return
        isSavingOrSharing = true
        showHint(activity.getString(R.string.image_preview_saving))

        activity.lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                downloadAndSaveToGallery(item.url)
            }
            isSavingOrSharing = false
            showHint(
                activity.getString(
                    if (saved) R.string.image_preview_save_success else R.string.image_preview_save_failed,
                ),
            )
        }
    }

    fun shareCurrentImage() {
        if (isSavingOrSharing) return
        val item = currentItem() ?: return
        isSavingOrSharing = true

        activity.lifecycleScope.launch {
            val cachedImage = withContext(Dispatchers.IO) {
                downloadToShareCache(item.url)
            }
            isSavingOrSharing = false
            if (cachedImage != null) {
                try {
                    val uri = FileProvider.getUriForFile(
                        activity,
                        "${activity.packageName}.fileprovider",
                        cachedImage.file,
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = cachedImage.mimeType
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activity.startActivity(Intent.createChooser(shareIntent, activity.getString(R.string.image_preview_share)))
                    return@launch
                } catch (_: Exception) {
                    // 文件分享失败时回退为纯链接分享
                }
            }
            shareImageUrlFallback(item.url)
        }
    }

    private fun shareImageUrlFallback(url: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        try {
            activity.startActivity(Intent.createChooser(shareIntent, activity.getString(R.string.image_preview_share)))
        } catch (_: ActivityNotFoundException) {
            ToastMaker.showShort(activity.getString(R.string.web_external_unavailable))
        }
    }

    private fun downloadImageBytes(urlString: String): DownloadedImage? = runCatching {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val contentType = connection.contentType?.substringBefore(';')?.trim()?.lowercase()
                ?.takeIf { it.startsWith("image/") }
                ?: inferMimeType(urlString)
            val bytes = connection.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null
            DownloadedImage(bytes = bytes, mimeType = contentType)
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    /** 下载原图并写入系统相册：Android 10+ 走 MediaStore `IS_PENDING` 原子写入，低版本落盘并通知媒体扫描。 */
    private fun downloadAndSaveToGallery(urlString: String): Boolean {
        val downloaded = downloadImageBytes(urlString) ?: return false
        val fileExtension = mimeToExtension(downloaded.mimeType)
        val fileName = "WanAndroid_${System.currentTimeMillis()}.$fileExtension"

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, downloaded.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/WanAndroid")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = activity.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                activity.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(downloaded.bytes)
                } ?: return false
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                activity.contentResolver.update(uri, values, null, null)
                true
            } else {
                val targetDir = File(
                    activity.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: activity.filesDir,
                    "WanAndroid",
                ).apply { mkdirs() }
                val targetFile = File(targetDir, fileName)
                FileOutputStream(targetFile).use { it.write(downloaded.bytes) }
                MediaScannerConnection.scanFile(
                    activity,
                    arrayOf(targetFile.absolutePath),
                    arrayOf(downloaded.mimeType),
                    null,
                )
                true
            }
        }.getOrDefault(false)
    }

    /** 将图片下载至应用缓存目录，供 FileProvider 授权给系统分享目标。 */
    private fun downloadToShareCache(urlString: String): CachedShareImage? {
        val downloaded = downloadImageBytes(urlString) ?: return null
        val fileExtension = mimeToExtension(downloaded.mimeType)
        return runCatching {
            val shareCacheDir = File(activity.cacheDir, "shared_images").apply { mkdirs() }
            val file = File(shareCacheDir, "share_${urlString.hashCode().toUInt()}.$fileExtension")
            FileOutputStream(file).use { it.write(downloaded.bytes) }
            CachedShareImage(file = file, mimeType = downloaded.mimeType)
        }.getOrNull()
    }

    private fun inferMimeType(url: String): String {
        val path = url.substringBefore('?').lowercase()
        return when {
            path.endsWith(".png") -> "image/png"
            path.endsWith(".webp") -> "image/webp"
            path.endsWith(".gif") -> "image/gif"
            else -> "image/jpeg"
        }
    }

    private fun mimeToExtension(mimeType: String): String = when (mimeType) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        else -> "jpg"
    }

    private class DownloadedImage(
        val bytes: ByteArray,
        val mimeType: String,
    )

    private class CachedShareImage(
        val file: File,
        val mimeType: String,
    )

}
