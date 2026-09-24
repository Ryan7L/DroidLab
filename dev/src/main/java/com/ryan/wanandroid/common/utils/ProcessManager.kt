package com.ryan.wanandroid.common.utils

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import java.io.BufferedReader
import java.io.FileReader

/**
 * ============================================
 * Android 进程管理工具
 * ============================================
 *
 * 功能：
 * 1. 获取当前进程名称（兼容 Android 5~15）
 * 2. 判断是否主进程
 * 3. 判断是否指定进程
 * 4. 获取 PID
 * 5. 获取 UID
 * 6. 获取所有运行中的 App 进程
 * 7. 重启 App
 * 8. 结束当前进程
 *
 * 推荐：
 * Application.onCreate() 中可先调用一次 getCurrentProcessName()
 * 进行缓存，提高后续访问速度。
 *
 * Author : xxx
 */
object ProcessManager {
    
    /**
     * 缓存当前进程名
     *
     * 避免每次都读取 /proc 或 ActivityManager，
     * 提高性能。
     */
    @Volatile
    private var processNameCache: String? = null
    
    /**
     * 获取当前进程名称
     *
     * 优先级：
     *
     * Android P(API28)+
     *      Application.getProcessName()
     *
     * Android 5~8
     *      /proc/self/cmdline
     *
     * 最后
     *      ActivityManager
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
     * 从 /proc/self/cmdline 获取进程名
     *
     * Android 官方推荐方案之一，
     * 比 ActivityManager 更快。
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
     * ActivityManager 获取进程名称
     *
     * 作为最终兜底方案。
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
     * 获取当前进程 PID(进程ID，在一个完整的生命周期类，PID是一致的，这意味着杀死该进程再启动后，PID就会变化)
     */
    val PID: Int
        get() = Process.myPid()
    
    /**
     * 获取当前 UID(UserId,应用只要没有重装，那么他的UID就是一致的。在Android中，每个应用默认运行在独立的Linux用户下，每一个应用都会有一个用户ID，可以理解为每个应用都是一个独立的用户，有他自己的唯一ID，只要应用没有卸载重装，那么UID都是一致的)
     */
    val UID: Int
        get() = Process.myUid()
    
    /**
     * 是否主进程
     *
     * 主进程名称通常等于 packageName
     */
    fun isMainProcess(context: Context): Boolean {
        return context.packageName == getCurrentProcessName(context)
    }
    
    /**
     * 是否指定进程
     *
     * @param processName
     * 例如：
     * "com.demo.app:push"
     */
    fun isProcess(
        context: Context, processName: String
    ): Boolean {
        return getCurrentProcessName(context) == processName
    }
    
    /**
     * 获取当前运行中的 App 进程
     *
     * 注意：
     *
     * Android 8+
     * 大部分第三方 App 已无法获取其它应用进程，
     * 返回结果可能只有自己的进程。
     */
    fun getRunningProcesses(context: Context): List<ActivityManager.RunningAppProcessInfo> {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return emptyList()
        
        return manager.runningAppProcesses ?: emptyList()
    }
    
    /**
     * 重启应用
     *
     * 原理：
     *
     * 启动 Launcher Activity，
     * 然后结束当前进程。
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
     * 杀死当前进程
     */
    fun killCurrentProcess() {
        Process.killProcess(Process.myPid())
        exitProcess()
    }
    
    /**
     * 退出 JVM
     */
    private fun exitProcess() {
        kotlin.system.exitProcess(0)
    }
    
    /**
     * 清除缓存
     *
     * 一般无需调用，
     * 仅用于测试。
     */
    fun clearCache() {
        processNameCache = null
    }
}