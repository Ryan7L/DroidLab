package per.goweii.wanandroid.core.util.bitmap

import java.io.OutputStream
import java.io.IOException
import java.io.FileNotFoundException
import android.text.TextUtils
import android.content.ContentValues
import android.content.Intent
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

/**
 * 位图保存/读取工具（统一在后台线程写入相册与共享缓存，避免主线程磁盘 IO 与残留脏记录）。
 */
object BitmapUtils {

    private const val SHARED_IMAGES_DIR = "shared_images"

    @WorkerThread
    @Suppress("DEPRECATION")
    @JvmStatic
    fun saveGallery(bmp: Bitmap, picName: String): Boolean {
        val resolver = AppManager.app.contentResolver
        val fileName = if (picName.endsWith(".jpg", ignoreCase = true) ||
            picName.endsWith(".jpeg", ignoreCase = true)
        ) {
            picName
        } else {
            "$picName.jpg"
        }
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                if (!dir.exists()) dir.mkdirs()
                put(MediaStore.MediaColumns.DATA, File(dir, fileName).path)
            }
        }
        val insertUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: return false
        return try {
            val compressed = resolver.openOutputStream(insertUri)?.use { stream ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 100, stream)
            } ?: false
            if (!compressed) {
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
        } catch (_: Exception) {
            deleteQuietly(resolver, insertUri)
            false
        }
    }

    private fun deleteQuietly(resolver: android.content.ContentResolver, uri: Uri) {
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
        val dir = File(CacheUtils.getCacheDir(), SHARED_IMAGES_DIR).apply { mkdirs() }
        val fileName = if (name.isNullOrEmpty()) "${System.currentTimeMillis()}.jpg" else name
        val target = File(dir, fileName)
        return try {
            val compressed = FileOutputStream(target).use { stream ->
                bm.compress(Bitmap.CompressFormat.JPEG, 100, stream).also {
                    stream.flush()
                }
            }
            if (compressed && target.length() > 0L) {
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
