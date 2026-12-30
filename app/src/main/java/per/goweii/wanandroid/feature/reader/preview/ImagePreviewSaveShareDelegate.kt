package per.goweii.wanandroid.feature.reader.preview

import android.content.ActivityNotFoundException
import android.content.ClipData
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
import com.crayon.web.util.ContentUtils
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.codex.decoder.CodeDecoder
import per.goweii.codex.processor.zxing.ZXingMultiDecodeQRCodeProcessor
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.ext.copyText
import per.goweii.wanandroid.ui.dialog.TipDialog
import per.goweii.wanandroid.ui.toast.ToastMaker

/**
 * 图片预览的保存到相册、识别二维码与系统分享委托。
 */
class ImagePreviewSaveShareDelegate(
    private val activity: ComponentActivity,
    private val currentItem: () -> ReaderImageItem?,
    private val showHint: (String) -> Unit,
) {
    private var isBusy: Boolean = false

    fun saveCurrentImage() {
        if (isBusy) return
        val item = currentItem() ?: return
        isBusy = true
        showHint(activity.getString(R.string.image_preview_saving))

        activity.lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                downloadAndSaveToGallery(item.url)
            }
            isBusy = false
            showHint(
                activity.getString(
                    if (saved) R.string.image_preview_save_success else R.string.image_preview_save_failed,
                ),
            )
        }
    }

    fun scanCurrentImageQrCode() {
        if (isBusy) return
        val item = currentItem() ?: return
        isBusy = true
        showHint(activity.getString(R.string.image_qr_decoding))

        ImageLoader.loadBitmap(
            context = activity,
            data = item.url,
            allowHardware = false,
            onSuccess = { bitmap ->
                if (activity.isFinishing || activity.isDestroyed) {
                    isBusy = false
                    return@loadBitmap
                }
                val decoder = CodeDecoder(ZXingMultiDecodeQRCodeProcessor())
                decoder.decode(
                    bitmap,
                    onSuccess = { results ->
                        isBusy = false
                        val decodedText = results.firstOrNull()?.text?.trim().orEmpty()
                        if (decodedText.isEmpty()) {
                            showHint(activity.getString(R.string.image_qr_not_found))
                        } else {
                            showQrCodeResultDialog(decodedText)
                        }
                    },
                    onFailure = {
                        isBusy = false
                        showHint(activity.getString(R.string.image_qr_not_found))
                    },
                )
            },
            onError = {
                isBusy = false
                showHint(activity.getString(R.string.image_qr_not_found))
            },
        )
    }

    private fun showQrCodeResultDialog(content: String) {
        if (activity.isFinishing || activity.isDestroyed) return
        val isWanaRoute = content.startsWith("${Router.SCHEME}://", ignoreCase = true)
        val isWebLink = ContentUtils.isHttpOrHttps(content)
        val dialog = TipDialog.with(activity)
            .title(activity.getString(R.string.image_qr_result_title))
            .message(content)
        if (isWanaRoute || isWebLink) {
            dialog.yesText(activity.getString(R.string.image_qr_open_link))
                .noText(activity.getString(R.string.image_qr_copy))
                .onYes {
                    if (isWanaRoute) {
                        Router.routeTo(content)
                    } else {
                        UrlOpener.with(content).open(activity)
                    }
                }
                .onNo {
                    copyText(content)
                    showHint(activity.getString(R.string.copied))
                }
        } else {
            dialog.yesText(activity.getString(R.string.image_qr_copy))
                .singleYesBtn()
                .onYes {
                    copyText(content)
                    showHint(activity.getString(R.string.copied))
                }
        }
        dialog.show()
    }

    fun shareCurrentImage() {
        if (isBusy) return
        val item = currentItem() ?: return
        isBusy = true

        activity.lifecycleScope.launch {
            val cachedImage = withContext(Dispatchers.IO) {
                downloadToShareCache(item.url)
            }
            isBusy = false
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
                        clipData = ClipData.newRawUri(null, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(
                        shareIntent,
                        activity.getString(R.string.image_preview_share),
                    ).apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activity.startActivity(chooser)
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

    private suspend fun downloadAndSaveToGallery(urlString: String): Boolean {
        val cached = downloadToShareCache(urlString) ?: return false
        val fileExtension = mimeToExtension(cached.mimeType)
        val fileName = "WanAndroid_${System.currentTimeMillis()}.$fileExtension"

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = activity.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, cached.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/WanAndroid")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                try {
                    val outputStream = resolver.openOutputStream(uri)
                        ?: throw IOException("Unable to open MediaStore output stream")
                    outputStream.use { out ->
                        cached.file.inputStream().use { input ->
                            copyWithCancelCheck(input, out, MAX_IMAGE_BYTES)
                        }
                    }
                    val publishValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    if (resolver.update(uri, publishValues, null, null) <= 0) {
                        throw IOException("Failed to publish MediaStore entry")
                    }
                    true
                } catch (e: Throwable) {
                    deleteQuietly(resolver, uri)
                    if (e is CancellationException) throw e
                    false
                }
            } else {
                val targetDir = File(
                    activity.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: activity.filesDir,
                    "WanAndroid",
                ).apply { mkdirs() }
                val targetFile = File(targetDir, fileName)
                try {
                    FileOutputStream(targetFile).use { out ->
                        cached.file.inputStream().use { input ->
                            copyWithCancelCheck(input, out, MAX_IMAGE_BYTES)
                        }
                    }
                    MediaScannerConnection.scanFile(
                        activity,
                        arrayOf(targetFile.absolutePath),
                        arrayOf(cached.mimeType),
                        null,
                    )
                    true
                } catch (e: Throwable) {
                    targetFile.delete()
                    if (e is CancellationException) throw e
                    false
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            false
        }
    }

    private suspend fun downloadToShareCache(urlString: String): CachedShareImage? {
        val shareCacheDir = File(activity.cacheDir, SHARED_IMAGES_DIR).apply { mkdirs() }
        val hashPrefix = "share_${urlString.hashCode().toUInt()}."
        shareCacheDir.listFiles()?.firstOrNull { candidate ->
            candidate.isFile && candidate.name.startsWith(hashPrefix) &&
                !candidate.name.endsWith(".part") && candidate.length() > 0L
        }?.let { existing ->
            return CachedShareImage(file = existing, mimeType = inferMimeType(existing.name))
        }

        var connection: HttpURLConnection? = null
        var tempFile: File? = null
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
            }
            connection = conn
            if (conn.responseCode !in 200..299) return null
            val contentLength = conn.contentLengthLong
            if (contentLength > MAX_IMAGE_BYTES) return null

            val contentType = conn.contentType?.substringBefore(';')?.trim()?.lowercase()
                ?.takeIf { it.startsWith("image/") }
                ?: inferMimeType(urlString)
            val fileExtension = mimeToExtension(contentType)
            val targetFile = File(shareCacheDir, "$hashPrefix$fileExtension")
            val partFile = File(shareCacheDir, "$hashPrefix$fileExtension.part")
            tempFile = partFile

            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val written = copyWithCancelCheck(input, output, MAX_IMAGE_BYTES)
                    if (written <= 0L) {
                        partFile.delete()
                        return null
                    }
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            CachedShareImage(file = targetFile, mimeType = contentType)
        } catch (e: CancellationException) {
            tempFile?.delete()
            throw e
        } catch (_: Throwable) {
            tempFile?.delete()
            null
        } finally {
            connection?.disconnect()
        }
    }

    private suspend fun copyWithCancelCheck(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        maxBytes: Long,
    ): Long {
        val buffer = ByteArray(STREAM_BUFFER_BYTES)
        var total = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IOException("Image exceeds maximum allowed size ($maxBytes bytes)")
            }
            output.write(buffer, 0, read)
        }
        output.flush()
        return total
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

    private fun deleteQuietly(resolver: android.content.ContentResolver, uri: android.net.Uri) {
        try {
            resolver.delete(uri, null, null)
        } catch (_: Exception) {
        }
    }

    private class CachedShareImage(
        val file: File,
        val mimeType: String,
    )

    private companion object {
        const val SHARED_IMAGES_DIR = "shared_images"
        const val MAX_IMAGE_BYTES = 30L * 1024L * 1024L
        const val STREAM_BUFFER_BYTES = 8 * 1024
    }
}
