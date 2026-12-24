package per.goweii.wanandroid.core.util.file

import android.os.Environment
import android.text.TextUtils
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 文件操作工具（原 `FileUtils.java` 的 Kotlin 化，保留 Java 静态调用兼容）。
 */
object FileUtils {
    @JvmStatic
    fun isSDCardAlive(): Boolean =
        Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED

    @JvmStatic
    fun delete(file: File?, except: String?) {
        if (file == null) return
        if (file.isDirectory) {
            val children = file.list() ?: return
            for (c in children) {
                val childFile = File(file, c)
                if (!TextUtils.equals(childFile.name, except)) {
                    delete(childFile)
                }
            }
        } else {
            if (!TextUtils.equals(file.name, except)) {
                file.delete()
            }
        }
    }

    @JvmStatic
    fun delete(file: File?): Boolean {
        if (file == null) return false
        if (file.isDirectory) {
            val children = file.list() ?: return false
            for (c in children) {
                if (!delete(File(file, c))) {
                    return false
                }
            }
        }
        return file.delete()
    }

    @JvmStatic
    fun getSize(file: File?): Long {
        var size = 0L
        try {
            val fileList = file?.listFiles() ?: return size
            for (f in fileList) {
                size += if (f.isDirectory) getSize(f) else f.length()
            }
        } catch (ignore: Exception) {
        }
        return size
    }

    /** 格式化单位。 */
    @JvmStatic
    fun formatSize(size: Double): String {
        val kiloByte = size / 1024
        if (kiloByte < 1) {
            return "0KB"
        }
        val megaByte = kiloByte / 1024
        if (megaByte < 1) {
            return BigDecimal(kiloByte.toString()).setScale(2, RoundingMode.HALF_UP).toPlainString() + "KB"
        }
        val gigaByte = megaByte / 1024
        if (gigaByte < 1) {
            return BigDecimal(megaByte.toString()).setScale(2, RoundingMode.HALF_UP).toPlainString() + "MB"
        }
        val teraBytes = gigaByte / 1024
        if (teraBytes < 1) {
            return BigDecimal(gigaByte.toString()).setScale(2, RoundingMode.HALF_UP).toPlainString() + "GB"
        }
        return BigDecimal(teraBytes).setScale(2, RoundingMode.HALF_UP).toPlainString() + "TB"
    }
}
