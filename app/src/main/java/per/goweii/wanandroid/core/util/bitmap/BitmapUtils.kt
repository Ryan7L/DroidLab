package per.goweii.wanandroid.core.util.bitmap

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.WorkerThread
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.util.file.CacheUtils
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * 统一图片保存与分享缓存工具：
 * - 相册保存统一落入公共目录 `Pictures/DroidLab`（API 29+ 使用 MediaStore `RELATIVE_PATH + IS_PENDING`，
 *   API 24–28 写入公共 `Pictures/DroidLab` 并同步注册 MediaStore）；
 * - 分享临时图统一写入内部 `cacheDir/shared_images/`（与 `file_path.xml` 白名单对齐），并在写入后自动裁剪过期/超限文件。
 */
object BitmapUtils {

    const val GALLERY_SUBDIR = "DroidLab"
    const val FILE_NAME_PREFIX = "DroidLab_"
    private const val STREAM_BUFFER_BYTES = 8 * 1024

    @WorkerThread
    @JvmStatic
    fun saveGallery(bmp: Bitmap, picName: String): Boolean {
        val fileName = if (picName.endsWith(".jpg", ignoreCase = true) ||
            picName.endsWith(".jpeg", ignoreCase = true)
        ) {
            picName
        } else {
            "$picName.jpg"
        }
        return saveToGalleryInternal(
            context = AppManager.app,
            fileName = fileName,
            mimeType = "image/jpeg",
        ) { outputStream ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 100, outputStream)
        }
    }

    /**
     * 将本地图片文件流式写入系统相册 `Pictures/DroidLab`（保留原始编码格式如 PNG/WebP/GIF/JPEG，避免二次有损压缩）。
     */
    @WorkerThread
    fun saveImageFileToGallery(
        context: Context,
        sourceFile: File,
        mimeType: String,
        fileName: String = "${FILE_NAME_PREFIX}${System.currentTimeMillis()}.${mimeToExtension(mimeType)}",
        maxBytes: Long = Long.MAX_VALUE,
        onChunkCopied: () -> Unit = {},
    ): Boolean {
        if (!sourceFile.isFile || sourceFile.length() <= 0L) return false
        return saveToGalleryInternal(
            context = context.applicationContext,
            fileName = fileName,
            mimeType = mimeType,
        ) { outputStream ->
            sourceFile.inputStream().use { input ->
                copyStreamBounded(input, outputStream, maxBytes, onChunkCopied) > 0L
            }
        }
    }

    @Suppress("DEPRECATION")
    private inline fun saveToGalleryInternal(
        context: Context,
        fileName: String,
        mimeType: String,
        writeContent: (OutputStream) -> Boolean,
    ): Boolean {
        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$GALLERY_SUBDIR")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    GALLERY_SUBDIR,
                )
                if (!dir.exists()) dir.mkdirs()
                put(MediaStore.MediaColumns.DATA, File(dir, fileName).path)
            }
        }
        val insertUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: return false
        return try {
            val written = resolver.openOutputStream(insertUri)?.use { stream ->
                writeContent(stream)
            } ?: false
            if (!written) {
                deleteQuietly(resolver, insertUri)
                return false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publishValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                val updated = resolver.update(insertUri, publishValues, null, null)
                if (updated <= 0) {
                    deleteQuietly(resolver, insertUri)
                    return false
                }
            }
            true
        } catch (t: Throwable) {
            deleteQuietly(resolver, insertUri)
            if (t is kotlinx.coroutines.CancellationException) throw t
            false
        }
    }

    private fun copyStreamBounded(
        input: InputStream,
        output: OutputStream,
        maxBytes: Long,
        onChunkCopied: () -> Unit,
    ): Long {
        val buffer = ByteArray(STREAM_BUFFER_BYTES)
        var total = 0L
        while (true) {
            onChunkCopied()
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

    private fun mimeToExtension(mimeType: String): String = when (mimeType) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        else -> "jpg"
    }

    private fun deleteQuietly(resolver: ContentResolver, uri: Uri) {
        try {
            resolver.delete(uri, null, null)
        } catch (_: Exception) {
        }
    }

    @WorkerThread
    @JvmStatic
    fun saveBitmapToCache(bm: Bitmap): File? = saveBitmapToCache(bm, null)

    @WorkerThread
    @JvmStatic
    fun saveBitmapToCache(bm: Bitmap, name: String?): File? {
        val dir = CacheUtils.getSharedImagesDir()
        val fileName = if (name.isNullOrEmpty()) "${FILE_NAME_PREFIX}${System.currentTimeMillis()}.jpg" else name
        val target = File(dir, fileName)
        return try {
            val compressed = FileOutputStream(target).use { stream ->
                bm.compress(Bitmap.CompressFormat.JPEG, 100, stream).also {
                    stream.flush()
                }
            }
            if (compressed && target.length() > 0L) {
                CacheUtils.pruneSharedImagesCache()
                target
            } else {
                target.delete()
                null
            }
        } catch (_: Exception) {
            target.delete()
            null
        }
    }

    /** 通过 uri 加载图片。 */
    @JvmStatic
    fun getBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor)
            }
        } catch (_: Exception) {
            null
        }
    }
}
