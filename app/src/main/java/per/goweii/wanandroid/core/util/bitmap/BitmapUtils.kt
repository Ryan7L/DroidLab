package per.goweii.wanandroid.core.util.bitmap

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextUtils
import per.goweii.wanandroid.core.util.Utils
import per.goweii.wanandroid.core.util.file.CacheUtils
import per.goweii.wanandroid.core.util.getFileUri
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

/**
 * 位图保存/读取工具（原 `BitmapUtils.java` 的 Kotlin 化，保留 Java 静态调用兼容）。
 */
object BitmapUtils {
    @Deprecated("Use saveGallery")
    @Suppress("DEPRECATION")
    @JvmStatic
    fun saveGallery2(bmp: Bitmap, picName: String): File? {
        var outStream: FileOutputStream? = null
        return try {
            val gallery = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val file = File(gallery, picName)
            outStream = FileOutputStream(file.path)
            bmp.compress(Bitmap.CompressFormat.JPEG, 100, outStream)
            val intent = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE)
            intent.data = file.getFileUri()
            Utils.getAppContext().sendBroadcast(intent)
            file
        } catch (e: Exception) {
            null
        } finally {
            try {
                outStream?.close()
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }
    }

    @Suppress("DEPRECATION")
    @JvmStatic
    fun saveGallery(bmp: Bitmap, picName: String): Boolean {
        val contentValues = ContentValues()
        contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, picName)
        contentValues.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
        } else {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val file = File(dir, picName)
            contentValues.put(MediaStore.MediaColumns.DATA, file.path)
        }
        val insertUri = Utils.getAppContext().contentResolver
            .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues) ?: return false
        var outputStream: OutputStream? = null
        return try {
            val stream = Utils.getAppContext().contentResolver.openOutputStream(insertUri)
            outputStream = stream
            bmp.compress(Bitmap.CompressFormat.JPEG, 100, stream!!)
            true
        } catch (e: FileNotFoundException) {
            false
        } finally {
            try {
                outputStream?.close()
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }
    }

    @JvmStatic
    fun saveBitmapToCache(bm: Bitmap): File? = saveBitmapToCache(bm, null)

    @JvmStatic
    fun saveBitmapToCache(bm: Bitmap, name: String?): File? {
        var outStream: FileOutputStream? = null
        return try {
            val dir = CacheUtils.getCacheDir()
            val fileName = if (name.isNullOrEmpty()) "${System.currentTimeMillis()}.jpg" else name
            val f = File(dir, fileName)
            val stream = FileOutputStream(f)
            outStream = stream
            bm.compress(Bitmap.CompressFormat.JPEG, 100, stream)
            stream.flush()
            stream.close()
            f
        } catch (e: IOException) {
            e.printStackTrace()
            null
        } finally {
            try {
                outStream?.close()
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }
    }

    @Suppress("DEPRECATION")
    @JvmStatic
    fun getImageContentUri(context: Context, path: String): Uri? {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            "${MediaStore.Images.Media.DATA}=? ",
            arrayOf(path),
            null,
        ).use { cursor ->
            if (cursor != null && cursor.moveToFirst()) {
                val id = cursor.getInt(cursor.getColumnIndex(MediaStore.MediaColumns._ID))
                val baseUri = Uri.parse("content://media/external/images/media")
                return Uri.withAppendedPath(baseUri, "" + id)
            } else {
                return if (File(path).exists()) {
                    val values = ContentValues()
                    values.put(MediaStore.Images.Media.DATA, path)
                    context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                } else {
                    null
                }
            }
        }
    }

    /** 通过 uri 加载图片。 */
    @JvmStatic
    fun getBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return try {
            val parcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
            val fileDescriptor = parcelFileDescriptor.fileDescriptor
            val image = BitmapFactory.decodeFileDescriptor(fileDescriptor)
            parcelFileDescriptor.close()
            image
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    @JvmStatic
    fun getBitmapFromPath(context: Context, path: String): Bitmap? {
        val uri = getImageContentUri(context, path) ?: return null
        return getBitmapFromUri(context, uri)
    }
}
