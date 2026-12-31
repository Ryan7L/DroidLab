package per.goweii.wanandroid.feature.reader.preview

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.crayon.web.reader.ReaderImageItem
import com.crayon.web.util.ContentUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import per.goweii.codex.decoder.CodeDecoder
import per.goweii.codex.processor.zxing.ZXingMultiDecodeQRCodeProcessor
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.copyText
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.network.RetrofitClient
import per.goweii.wanandroid.core.permission.PermissionHelper
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.core.util.file.CacheUtils
import per.goweii.wanandroid.ui.dialog.TipDialog
import per.goweii.wanandroid.ui.toast.ToastMaker
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 图片预览的保存到相册、识别二维码与系统分享委托。
 *
 * - 分享与预览临时图统一落在 `cacheDir/shared_images/`，复用全局共享 OkHttpClient，并触发 24h / 20MB 裁剪；
 * - 保存至相册统一经 [BitmapUtils.saveImageFileToGallery] 写入 `Pictures/DroidLab`，API < 29 按规范先申请存储权限。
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
        PermissionHelper.requestStorage(activity, object : PermissionHelper.PermissionCallback {
            override fun onGranted() {
                if (isBusy || activity.isFinishing || activity.isDestroyed) return
                isBusy = true
                showHint(activity.getString(R.string.image_preview_saving))
                
                activity.lifecycleScope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        downloadAndSaveToGallery(item.url)
                    }
                    isBusy = false
                    if (activity.isFinishing || activity.isDestroyed) return@launch
                    showHint(
                        activity.getString(
                            if (saved) R.string.image_preview_save_success else R.string.image_preview_save_failed,
                        ),
                    )
                }
            }
            
            override fun onDenied() {
                showHint(activity.getString(R.string.authorization_failed))
            }
        })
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
            if (activity.isFinishing || activity.isDestroyed) return@launch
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
            activity.startActivity(
                Intent.createChooser(
                    shareIntent,
                    activity.getString(R.string.image_preview_share)
                )
            )
        } catch (_: ActivityNotFoundException) {
            ToastMaker.showShort(activity.getString(R.string.web_external_unavailable))
        }
    }
    
    private suspend fun downloadAndSaveToGallery(urlString: String): Boolean {
        val cached = downloadToShareCache(urlString) ?: return false
        val fileExtension = mimeToExtension(cached.mimeType)
        val fileName = "${BitmapUtils.FILE_NAME_PREFIX}${System.currentTimeMillis()}.$fileExtension"
        val coroutineContext = currentCoroutineContext()
        return BitmapUtils.saveImageFileToGallery(
            context = activity,
            sourceFile = cached.file,
            mimeType = cached.mimeType,
            fileName = fileName,
            maxBytes = MAX_IMAGE_BYTES,
            onChunkCopied = { coroutineContext.ensureActive() },
        )
    }
    
    private suspend fun downloadToShareCache(urlString: String): CachedShareImage? {
        val shareCacheDir = CacheUtils.getSharedImagesDir(activity)
        val hashPrefix = "share_${ContentUtils.sha256Hex(urlString).take(16)}."
        shareCacheDir.listFiles()?.firstOrNull { candidate ->
            candidate.isFile && candidate.name.startsWith(hashPrefix) &&
                    !candidate.name.endsWith(".part") && candidate.length() > 0L
        }?.let { existing ->
            existing.setLastModified(System.currentTimeMillis())
            return CachedShareImage(file = existing, mimeType = inferMimeType(existing.name))
        }
        
        var tempFile: File? = null
        return try {
            val client = RetrofitClient.getInstance(activity).getSharedOkHttpClient()
            val request = Request.Builder().url(urlString).get().build()
            val response = client.newCall(request).awaitResponse()
            response.use { res ->
                if (!res.isSuccessful) return null
                val body = res.body
                val contentLength = body.contentLength()
                if (contentLength > MAX_IMAGE_BYTES) return null
                
                val contentType = res.header("Content-Type")
                    ?.substringBefore(';')
                    ?.trim()
                    ?.lowercase()
                    ?.takeIf { it.startsWith("image/") }
                    ?: inferMimeType(urlString)
                val fileExtension = mimeToExtension(contentType)
                val targetFile = File(shareCacheDir, "$hashPrefix$fileExtension")
                val partFile = File(shareCacheDir, "$hashPrefix$fileExtension.part")
                tempFile = partFile
                
                body.byteStream().use { input ->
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
                CacheUtils.pruneSharedImagesCache(activity, protectedFileName = targetFile.name)
                CachedShareImage(file = targetFile, mimeType = contentType)
            }
        } catch (e: CancellationException) {
            tempFile?.delete()
            throw e
        } catch (_: Throwable) {
            tempFile?.delete()
            null
        }
    }
    
    private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }
                
                override fun onResponse(call: Call, response: Response) {
                    if (cont.isActive) {
                        cont.resume(response)
                    } else {
                        response.close()
                    }
                }
            },
        )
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
    
    private class CachedShareImage(
        val file: File,
        val mimeType: String,
    )
    
    private companion object {
        const val MAX_IMAGE_BYTES = 30L * 1024L * 1024L
        const val STREAM_BUFFER_BYTES = 8 * 1024
    }
}
