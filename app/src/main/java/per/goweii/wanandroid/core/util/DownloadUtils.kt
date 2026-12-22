package per.goweii.wanandroid.core.util

import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 版本更新下载 apk（基于协程实现）
 */
class DownloadUtils private constructor(url: String, listener: DownloadListener) {

    init {
        downloadScope.launch {
            withContext(Dispatchers.Main) {
                listener.onPreExecute()
            }
            val file = downloadInternal(url, listener)
            withContext(Dispatchers.Main) {
                listener.onPostExecute(file)
            }
        }
    }

    private suspend fun downloadInternal(urlStr: String, listener: DownloadListener): File? =
        withContext(Dispatchers.IO) {
            var file: File? = null
            try {
                val url = URL(urlStr)
                val fileName = "${Utils.getAppContext().packageName}.apk"
                val parentPath = if (Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED) {
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath
                } else {
                    Environment.getDownloadCacheDirectory().absolutePath
                }
                val dir = File(parentPath)
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                file = File(parentPath, fileName)
                if (!file.exists()) {
                    file.createNewFile()
                }

                val conn = url.openConnection() as HttpURLConnection
                try {
                    conn.setRequestProperty("Accept-Encoding", "identity")
                    val length = conn.contentLength
                    listener.onDownloadLength(length)
                    conn.connect()
                    if (conn.responseCode < 400) {
                        conn.inputStream.use { input ->
                            FileOutputStream(file).use { output ->
                                val buf = ByteArray(4096)
                                var downloaded = 0L
                                var lastProgress = -1
                                while (true) {
                                    val numRead = input.read(buf)
                                    if (numRead <= 0) break
                                    output.write(buf, 0, numRead)
                                    downloaded += numRead
                                    if (length > 0) {
                                        val progress = ((downloaded * 100) / length).toInt()
                                        if (progress != lastProgress) {
                                            lastProgress = progress
                                            withContext(Dispatchers.Main) {
                                                listener.onProgressUpdate(progress)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            file
        }

    interface DownloadListener {
        fun onPreExecute()
        fun onDownloadLength(length: Int)
        fun onProgressUpdate(progress: Int)
        fun onPostExecute(apk: File?)
    }

    companion object {
        private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @JvmStatic
        fun download(url: String, listener: DownloadListener): DownloadUtils {
            return DownloadUtils(url, listener)
        }

        @JvmStatic
        fun installApk(context: Context, filePath: String?) {
            if (filePath == null) return
            installApk(context, File(filePath))
        }

        @JvmStatic
        fun installApk(context: Context, file: File?) {
            if (file == null || !file.exists() || !file.isFile) return
            val intent = Intent(Intent.ACTION_VIEW).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
                val apkUri = FileProvider.getUriForFile(
                    context,
                    "${Utils.getAppContext().packageName}.fileprovider",
                    file,
                )
                setDataAndType(apkUri, "application/vnd.android.package-archive")
            }
            context.startActivity(intent)
        }
    }
}
