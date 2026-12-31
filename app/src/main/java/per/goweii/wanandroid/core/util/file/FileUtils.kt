package per.goweii.wanandroid.core.util.file

import android.os.Environment
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 文件操作工具（保留 Java 静态调用兼容，修复递归删除遇错提前中止问题并补充目录裁剪能力）。
 */
object FileUtils {

    private const val DEFAULT_STALE_TEMP_AGE_MS = 10L * 60L * 1000L

    @JvmStatic
    fun isSDCardAlive(): Boolean =
        Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED

    @JvmStatic
    fun delete(file: File?, except: String?) {
        if (file == null || !file.exists()) return
        if (file.isDirectory) {
            val children = file.listFiles() ?: return
            for (childFile in children) {
                if (childFile.name != except) {
                    delete(childFile)
                }
            }
        } else {
            if (file.name != except) {
                file.delete()
            }
        }
    }

    /**
     * 递归删除文件或目录。
     * 遇到单个文件删除失败时不会提前中止，会继续尽力清理其余条目。
     */
    @JvmStatic
    fun delete(file: File?): Boolean {
        if (file == null || !file.exists()) return false
        var allDeleted = true
        if (file.isDirectory) {
            val children = file.listFiles()
            if (children != null) {
                for (child in children) {
                    if (!delete(child)) {
                        allDeleted = false
                    }
                }
            }
        }
        return file.delete() && allDeleted
    }

    /**
     * 清空目录内的子条目但保留目录本身，允许按名称跳过受托管子目录；单条失败不会中断其余清理。
     */
    @JvmStatic
    fun deleteContents(dir: File?, exceptNames: Set<String> = emptySet()): Boolean {
        if (dir == null || !dir.isDirectory) return false
        val children = dir.listFiles() ?: return false
        var allDeleted = true
        for (child in children) {
            if (child.name in exceptNames) continue
            if (!delete(child)) {
                allDeleted = false
            }
        }
        return allDeleted
    }

    /**
     * 按 TTL 与容量上限（LRU，按 `lastModified` 升序）裁剪目录内文件，同时清理滞留的 `.part`/`.tmp` 临时文件。
     *
     * @param protectedFileNames 不允许被本次裁剪删除的文件名集合（例如刚刚写入完成、正待使用的目标文件）。
     */
    @JvmStatic
    @JvmOverloads
    fun pruneDirectory(
        dir: File,
        maxAgeMs: Long,
        maxBytes: Long,
        nowMs: Long = System.currentTimeMillis(),
        staleTempAgeMs: Long = DEFAULT_STALE_TEMP_AGE_MS,
        protectedFileNames: Set<String> = emptySet(),
    ) {
        if (!dir.isDirectory) return
        val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
        if (files.isEmpty()) return

        val remaining = mutableListOf<File>()
        for (file in files) {
            if (file.name in protectedFileNames) {
                remaining += file
                continue
            }
            val ageMs = nowMs - file.lastModified()
            val isTemp = file.name.endsWith(".part") || file.name.endsWith(".tmp")
            when {
                isTemp && (ageMs < 0 || ageMs > staleTempAgeMs) -> file.delete()
                !isTemp && maxAgeMs > 0L && (ageMs < 0 || ageMs > maxAgeMs) -> file.delete()
                !isTemp -> remaining += file
            }
        }

        if (maxBytes <= 0L) return
        var totalBytes = remaining.sumOf { it.length() }
        if (totalBytes <= maxBytes) return

        remaining.sortBy { it.lastModified() }
        for (file in remaining) {
            if (totalBytes <= maxBytes) break
            if (file.name in protectedFileNames) continue
            val size = file.length()
            if (file.delete()) {
                totalBytes -= size
            }
        }
    }

    @JvmStatic
    fun getSize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        var size = 0L
        try {
            val fileList = file.listFiles() ?: return size
            for (f in fileList) {
                size += if (f.isDirectory) getSize(f) else f.length()
            }
        } catch (_: Exception) {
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
