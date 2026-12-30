package per.goweii.wanandroid.app.runtime

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import androidx.annotation.VisibleForTesting
import java.io.BufferedReader
import java.io.FileReader
import kotlin.system.exitProcess

/**
 * Android 进程管理工具。
 *
 * 功能：
 * - 获取当前进程名称（兼容 Android 7 ~ 17）
 * - 判断是否主进程 / 指定进程
 * - 获取 PID / UID
 * - 获取所有运行中的 App 进程
 * - 重启 App / 结束当前进程
 *
 * 推荐在 `Application.onCreate()` 中先调用一次 [getCurrentProcessName] 进行缓存，
 * 提高后续访问速度。
 */
object ProcessManager {

    /**
     * 缓存当前进程名（仅缓存非空结果，避免偶发获取失败导致缓存永久失效）。
     */
    @Volatile
    private var processNameCache: String? = null

    /**
     * 当前进程 ID（PID）。
     */
    val PID: Int = Process.myPid()

    /**
     * 当前应用 UID（User ID）。
     */
    val UID: Int = Process.myUid()

    /**
     * 获取当前进程名称。
     *
     * 优先级：
     * 1. Android 9+（API 28）：[Application.getProcessName]
     * 2. Android 7-8：读取 `/proc/self/cmdline`
     * 3. 兜底：[ActivityManager.getRunningAppProcesses]
     *
     * @param context 任意 Context，通常传 Application
     * @return 进程名称，获取失败时返回空字符串
     */
    fun getCurrentProcessName(context: Context): String {
        processNameCache?.let { return it }
        synchronized(this) {
            processNameCache?.let { return it }
            val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Application.getProcessName()
            } else {
                getProcessNameFromProc()
                    ?: getProcessNameFromActivityManager(context.applicationContext)
                    ?: ""
            }
            if (processName.isNotEmpty()) {
                processNameCache = processName
            }
            return processName
        }
    }

    /**
     * 从 `/proc/self/cmdline` 获取进程名，显式按 `\u0000` 截断。
     */
    private fun getProcessNameFromProc(): String? = try {
        BufferedReader(FileReader("/proc/self/cmdline")).use { reader ->
            reader.readLine()
                ?.substringBefore('\u0000')
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }
    } catch (_: Exception) {
        null
    }

    /**
     * 通过 [ActivityManager] 获取进程名称，作为最终兜底方案。
     */
    private fun getProcessNameFromActivityManager(context: Context): String? {
        val activityManager =
            androidx.core.content.ContextCompat.getSystemService(context, ActivityManager::class.java)
                ?: return null
        return activityManager.runningAppProcesses
            ?.firstOrNull { it.pid == PID }
            ?.processName
    }

    /**
     * 是否主进程（主进程名称通常等于 [Context.getPackageName]）。
     */
    fun isMainProcess(context: Context): Boolean =
        context.packageName == getCurrentProcessName(context)

    /**
     * 是否指定进程（如 `"com.crayon.wanandroid:push"`）。
     */
    fun isProcess(context: Context, processName: String): Boolean =
        getCurrentProcessName(context) == processName

    /**
     * 获取当前运行中的 App 进程列表。
     * 注意：Android 8+（API 26）起通常只返回本应用自身进程。
     */
    fun getRunningProcesses(context: Context): List<ActivityManager.RunningAppProcessInfo> {
        val activityManager =
            androidx.core.content.ContextCompat.getSystemService(context, ActivityManager::class.java)
                ?: return emptyList()
        return activityManager.runningAppProcesses ?: emptyList()
    }

    /**
     * 重启应用：使用官方 [Intent.makeRestartActivityTask] 重新拉起根任务并结束当前进程。
     * 注意：Android 10+ 在后台调用启动 Activity 可能受系统限制，应在应用前台调用。
     */
    fun restartApp(context: Context) {
        val appContext = context.applicationContext
        val launchIntent =
            appContext.packageManager.getLaunchIntentForPackage(appContext.packageName) ?: return
        val restartIntent = launchIntent.component?.let { component ->
            Intent.makeRestartActivityTask(component)
        } ?: launchIntent.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        appContext.startActivity(restartIntent)
        killCurrentProcess()
    }

    /**
     * 杀死当前进程。未持久化的数据会丢失，调用前应确保必要数据已落盘。
     */
    fun killCurrentProcess() {
        Process.killProcess(PID)
        exitProcess(0)
    }

    /**
     * 清除 [processNameCache] 缓存，仅供单元测试使用。
     */
    @VisibleForTesting
    fun clearCache() {
        processNameCache = null
    }
}
