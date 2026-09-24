package com.ryan.wanandroid.common.ext

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Bitmap.CompressFormat
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException

/**
 * 将 Bitmap 保存到系统相册。
 *
 * 根据系统版本自动选择保存策略：
 * - Android 10（Q）及以上：使用 MediaStore + IS_PENDING 机制，无需存储权限。
 * - Android 9（P）及以下：使用传统文件 IO 写入公共目录，需要 WRITE_EXTERNAL_STORAGE 权限。
 *
 * AndroidManifest.xml 需声明：
 * ```xml
 * <uses-permission
 *     android:name="android.permission.WRITE_EXTERNAL_STORAGE"
 *     android:maxSdkVersion="28" />
 * ```
 *
 * @param context       Context，用于获取 ContentResolver 及触发媒体扫描。
 * @param displayName   保存的文件名，无需包含扩展名，默认使用时间戳命名，例如 "IMG_1234567890"。
 * @param format        图片压缩格式，默认 PNG。
 *                      - [CompressFormat.PNG]：无损，文件较大。
 *                      - [CompressFormat.JPEG]：有损，文件较小，不支持透明通道。
 *                      - [CompressFormat.WEBP]：兼容旧版（API 30 以下），有损。
 *                      - [CompressFormat.WEBP_LOSSLESS]：无损 WebP，需 API 30+。
 *                      - [CompressFormat.WEBP_LOSSY]：有损 WebP，需 API 30+。
 * @param quality       压缩质量，取值范围 0~100，仅对 JPEG/WEBP 有效，PNG 忽略此参数，默认 100。
 * @param relativePath  保存的相对目录。
 *                      Android 10+ 对应 MediaStore 的 RELATIVE_PATH 字段。
 *                      Android 9 及以下对应 [Environment.getExternalStoragePublicDirectory] 的子目录。
 *                      示例：[Environment.DIRECTORY_PICTURES]、[Environment.DIRECTORY_DCIM]、"Pictures/MyApp"。
 *                      默认为 [Environment.DIRECTORY_PICTURES]。
 * @return 保存成功返回图片的 [Uri]，失败返回 null。
 */
fun Bitmap.saveToGallery(
    context: Context,
    displayName: String = "IMG_${System.currentTimeMillis()}",
    format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
    quality: Int = 100,
    relativePath: String = Environment.DIRECTORY_PICTURES,
): Uri? {
    
    // 根据压缩格式确定文件扩展名。
    // WEBP_LOSSLESS / WEBP_LOSSY 是 API 30 引入的新枚举，需要版本守卫，
    // 否则在低版本设备上访问这两个枚举值会触发 NoSuchFieldError。
    // 旧版 WEBP 枚举在 API 30 被标记为 deprecated，加 @Suppress 消除警告同时保留兼容性。
    val extension = when {
        format == Bitmap.CompressFormat.PNG -> "png"
        format == Bitmap.CompressFormat.JPEG -> "jpg"
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                (format == Bitmap.CompressFormat.WEBP_LOSSLESS ||
                        format == Bitmap.CompressFormat.WEBP_LOSSY) -> "webp"
        format == Bitmap.CompressFormat.WEBP -> "webp"
        else -> "jpg"
    }
    
    // 根据扩展名确定 MIME 类型，用于 MediaStore 及 MediaScanner 识别文件类型。
    val mimeType = when (extension) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "image/jpeg"
    }
    
    // Android 10（Q，API 29）起引入了分区存储（Scoped Storage）。
    // 分区存储下应使用 MediaStore API 操作公共媒体文件，传统文件路径访问受限。
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        saveToGalleryQ(context, displayName, extension, mimeType, format, quality, relativePath)
    } else {
        saveToGalleryLegacy(context, displayName, extension, mimeType, format, quality, relativePath)
    }
}

/**
 * Android 10（Q）及以上的保存实现，使用 MediaStore + IS_PENDING 机制。
 *
 * IS_PENDING 机制说明：
 * 插入记录时将 IS_PENDING 置为 1，表示文件正在写入，其他应用在此期间无法访问该文件。
 * 写入完成后将 IS_PENDING 置为 0，文件才对外可见。
 * 这样可以避免写入未完成时文件被其他应用读取到损坏的数据。
 *
 * 优点：
 * - 无需申请 WRITE_EXTERNAL_STORAGE 权限。
 * - 写入过程原子性更好，中断时可清理残留文件。
 *
 * @param context       Context，用于获取 ContentResolver。
 * @param displayName   文件名（不含扩展名）。
 * @param extension     文件扩展名，例如 "png"、"jpg"、"webp"。
 * @param mimeType      文件 MIME 类型，例如 "image/png"。
 * @param format        Bitmap 压缩格式。
 * @param quality       压缩质量（0~100）。
 * @param relativePath  MediaStore 中的相对存储目录。
 * @return 保存成功返回图片的 [Uri]，失败返回 null。
 */
private fun Bitmap.saveToGalleryQ(
    context: Context,
    displayName: String,
    extension: String,
    mimeType: String,
    format: Bitmap.CompressFormat,
    quality: Int,
    relativePath: String,
): Uri? {
    val resolver = context.contentResolver
    
    // 构造 MediaStore 插入所需的元数据。
    val values = ContentValues().apply {
        // 文件显示名称，包含扩展名，例如 "IMG_1234567890.png"。
        put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.$extension")
        // MIME 类型，MediaStore 依赖此字段对文件分类。
        put(MediaStore.Images.Media.MIME_TYPE, mimeType)
        // 相对存储路径，仅 Android 10+ 支持，例如 "Pictures" 或 "Pictures/MyApp"。
        put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
        // 标记文件为"待写入"状态，写入完成前对其他应用不可见。
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    
    // 用于异常时回滚，记录已插入的 Uri，以便写入失败时删除该记录。
    var uri: Uri? = null
    
    return try {
        // 向 MediaStore 插入一条图片记录，获取对应的 Uri。
        // 若插入失败（例如存储空间不足）则返回 null，直接终止。
        uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return null
        
        // 打开 Uri 对应的输出流，将 Bitmap 压缩写入。
        // use 块确保流在使用完毕后自动关闭，避免资源泄漏。
        resolver.openOutputStream(uri)?.use { output ->
            // compress 返回 false 表示压缩写入失败，主动抛出异常触发回滚。
            if (!compress(format, quality, output)) {
                throw IOException("Bitmap compress failed.")
            }
        } ?: throw IOException("Cannot open output stream.")
        
        // 写入完成，清除 IS_PENDING 标记，文件对外可见。
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        
        // 返回最终可访问的 Uri。
        uri
    } catch (e: Exception) {
        // 写入过程中发生异常，删除已插入的 MediaStore 记录及对应文件，避免残留脏数据。
        uri?.let { runCatching { resolver.delete(it, null, null) } }
        e.printStackTrace()
        null
    }
}

/**
 * Android 9（P）及以下的保存实现，使用传统文件 IO + MediaScanner 通知媒体库。
 *
 * 注意事项：
 * - 需要在运行时申请 WRITE_EXTERNAL_STORAGE 权限（targetSdkVersion >= 23）。
 * - [MediaScannerConnection.scanFile] 是异步回调，文件写入完成后媒体库不会立即更新，
 *   但文件本身已落盘，[Uri.fromFile] 可以立即使用。
 *
 * @param context       Context，用于触发媒体库扫描。
 * @param displayName   文件名（不含扩展名）。
 * @param extension     文件扩展名，例如 "png"、"jpg"、"webp"。
 * @param mimeType      文件 MIME 类型，例如 "image/png"。
 * @param format        Bitmap 压缩格式。
 * @param quality       压缩质量（0~100）。
 * @param relativePath  [Environment.getExternalStoragePublicDirectory] 的子目录名称。
 * @return 保存成功返回图片的 [Uri]（file:// 协议），失败返回 null。
 */
private fun Bitmap.saveToGalleryLegacy(
    context: Context,
    displayName: String,
    extension: String,
    mimeType: String,
    format: Bitmap.CompressFormat,
    quality: Int,
    relativePath: String,
): Uri? {
    // 获取公共外部存储目录，例如 /sdcard/Pictures 或 /sdcard/Pictures/MyApp。
    // 注意：relativePath 若包含子目录（如 "Pictures/MyApp"），
    // getExternalStoragePublicDirectory 只识别一级目录，子目录需手动创建。
    val dir = Environment.getExternalStoragePublicDirectory(relativePath)
    
    // 目录不存在时尝试创建，创建失败则无法保存，直接返回 null。
    if (!dir.exists() && !dir.mkdirs()) return null
    
    val file = File(dir, "$displayName.$extension")
    
    return try {
        // 打开文件输出流，将 Bitmap 压缩写入磁盘。
        // use 块确保流在使用完毕后自动关闭。
        file.outputStream().use { output ->
            // compress 返回 false 表示压缩写入失败，主动抛出异常触发回滚。
            if (!compress(format, quality, output)) {
                throw IOException("Bitmap compress failed.")
            }
        }
        
        // 文件写入完成后，立即构造 file:// Uri 作为同步返回值。
        // 此时文件已落盘，可以通过该 Uri 直接访问文件。
        val fileUri: Uri = Uri.fromFile(file)
        
        // 通知系统媒体库扫描新文件，使图片出现在相册等媒体应用中。
        // scanFile 是异步操作，回调在子线程执行，不阻塞当前线程。
        // 回调中的 uri 是 content:// 格式的 MediaStore Uri，
        // 若需要 content:// Uri（例如用于分享），可在回调中处理。
        MediaScannerConnection.scanFile(
            context,
            arrayOf(file.absolutePath),
            arrayOf(mimeType),
        ) { _, _ ->
            // 媒体库扫描完成，图片已出现在系统相册。
            // 此处可按需处理 content:// Uri，例如通知 UI 刷新。
        }
        
        // 同步返回 file:// Uri，不等待媒体库扫描完成。
        fileUri
    } catch (e: Exception) {
        // 写入失败时删除残留文件，避免磁盘上留有损坏或空文件。
        file.delete()
        e.printStackTrace()
        null
    }
}


fun Bitmap.saveToCache(
    context: Context,
    name: String = "${System.currentTimeMillis()}.jpg"
): File? = runCatching {
    File(context.cacheDir, name).also { file ->
        file.outputStream().use { compress(Bitmap.CompressFormat.JPEG, 100, it) }
    }
}.getOrNull()

fun Bitmap.share(context: Context) {
    val file = saveToCache(context) ?: return
    val uri = file.toCompatUri(context)
    Intent(Intent.ACTION_SEND).apply {
        type = "image/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching {
            context.startActivity(Intent.createChooser(this, "分享图片"))
        }
    }
}
