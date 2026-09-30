package com.ryan.dev.common.utils

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import androidx.annotation.VisibleForTesting
import com.ryan.dev.common.utils.ProcessManager.getCurrentProcessName
import com.ryan.dev.common.utils.ProcessManager.processNameCache
import java.io.BufferedReader
import java.io.FileReader
import kotlin.system.exitProcess

/**
 * Android 进程管理工具。
 *
 * 功能：
 * - 获取当前进程名称（兼容 Android 5 ~ 15）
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
     * 缓存当前进程名。
     *
     * 避免每次都读取 /proc 或 ActivityManager，提高性能。
     * Android 9+ 的 [Application.getProcessName] 本身很快，缓存主要收益于 Android 5-8 的
     * `/proc/self/cmdline` 路径。
     */
    @Volatile
    private var processNameCache: String? = null

    /**
     * 当前进程 ID（PID）。
     *
     * 在同一个进程的完整生命周期内不会变化，进程被杀死再启动后会改变。
     * 缓存为常量避免重复调用 [Process.myPid]。
     */
    val PID: Int = Process.myPid()

    /**
     * 当前应用 UID（User ID）。
     *
     * 只要应用没有卸载重装，UID 始终不变。
     * 在 Android 中每个应用默认运行在独立的 Linux 用户下，拥有唯一的 UID。
     * 缓存为常量避免重复调用 [Process.myUid]。
     */
    val UID: Int = Process.myUid()
    
    /**
     * 获取当前进程名称。
     *
     * 优先级：
     * 1. Android 9+（API 28）：[Application.getProcessName]
     * 2. Android 5-8：读取 `/proc/self/cmdline`
     * 3. 兜底：[ActivityManager.getRunningAppProcesses]
     *
     * 结果会缓存到 [processNameCache]，后续调用直接返回缓存值。
     *
     * @param context 任意 Context，通常传 Application
     * @return 进程名称，获取失败时返回空字符串
     */
    fun getCurrentProcessName(context: Context): String {
        processNameCache?.let {
            return it
        }
        synchronized(this) {
            processNameCache?.let {
                return it
            }
            val processName = when {
                // Android 9+
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                    Application.getProcessName()
                }
                
                else -> {
                    getProcessNameFromProc() ?: getProcessNameFromActivityManager(context) ?: ""
                }
            }
            processNameCache = processName
            return processName
        }
    }
    
    /**
     * 从 `/proc/self/cmdline` 获取进程名。
     *
     * Android 官方推荐方案之一，比 ActivityManager 更快。
     * 仅用于 Android 5-8，Android 9+ 直接使用 [Application.getProcessName]。
     */
    private fun getProcessNameFromProc(): String? {
        return try {
            BufferedReader(FileReader("/proc/self/cmdline")).use {
                it.readLine()?.trim { c ->
                    c <= ' '
                }
            }
        } catch (e: Exception) {
            null
        }
    }
    
    /**
     * 通过 [ActivityManager] 获取进程名称，作为最终兜底方案。
     *
     * 遍历 `runningAppProcesses` 查找与当前 PID 匹配的进程。
     */
    private fun getProcessNameFromActivityManager(context: Context): String? {
        val manager =
            context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
        val pid = Process.myPid()
        manager.runningAppProcesses?.forEach {
            
            if (it.pid == pid) {
                return it.processName
            }
        }
        return null
    }
    
    /**
     * 是否主进程。
     *
     * 主进程名称通常等于 [Context.getPackageName]。
     */
    fun isMainProcess(context: Context): Boolean {
        return context.packageName == getCurrentProcessName(context)
    }
    
    /**
     * 是否指定进程。
     *
     * @param context 任意 Context
     * @param processName 目标进程名，如 `"com.demo.app:push"`
     * @return true 表示当前进程是指定进程
     */
    fun isProcess(
        context: Context, processName: String
    ): Boolean {
        return getCurrentProcessName(context) == processName
    }
    
    /**
     * 获取当前运行中的 App 进程列表。
     *
     * 注意：Android 8+（API 26）起，大部分第三方 App 已无法获取其他应用的进程信息，
     * 返回结果可能只包含自己的进程。
     *
     * @param context 任意 Context
     * @return 运行中的进程信息列表，获取失败时返回空列表
     */
    fun getRunningProcesses(context: Context): List<ActivityManager.RunningAppProcessInfo> {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return emptyList()
        
        return manager.runningAppProcesses ?: emptyList()
    }
    
    /**
     * 重启应用。
     *
     * 原理：启动 Launcher Activity（带 `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`），
     * 然后杀死当前进程。系统会自动重新拉起应用。
     *
     * 典型场景：切换账号后重置应用状态、配置变更需要重启生效。
     *
     * @param context 任意 Context，通常传 Application
     */
    fun restartApp(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        )
        context.startActivity(intent)
        killCurrentProcess()
    }
    
    /**
     * 杀死当前进程。
     *
     * 先调用 [Process.killProcess] 杀死进程，再调用 [System.exit] 退出 JVM。
     * 未持久化的数据会丢失，调用前应确保必要的数据已保存。
     */
    fun killCurrentProcess() {
        Process.killProcess(Process.myPid())
        exitProcess(0)
    }
    
    /**
     * 清除 [processNameCache] 缓存。
     *
     * 仅供单元测试使用，生产代码不应调用。
     */
    @VisibleForTesting
    fun clearCache() {
        processNameCache = null
    }
}