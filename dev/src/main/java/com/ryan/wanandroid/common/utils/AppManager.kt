package com.ryan.wanandroid.common.utils

import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.getSystemService
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.ryan.wanandroid.common.utils.AppManager.app
import com.ryan.wanandroid.common.utils.AppManager.init
import com.ryan.wanandroid.common.utils.AppManager.isForeground
import com.ryan.wanandroid.common.utils.AppManager.onStart
import com.ryan.wanandroid.common.utils.AppManager.onStop
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 应用级生命周期管理单例。
 *
 * ### 职责
 * - 持有全局 [Application] 引用，供各模块安全获取 Context
 * - 基于 [ProcessLifecycleOwner] 监听整个应用的前台 / 后台切换
 * - 提供常用的应用级工具方法（版本信息、网络状态、息屏检测等）
 * - 支持注册多个前后台切换监听器，解耦业务通知
 *
 * ### 使用方式
 * ```kotlin
 * // 1. 在 Application#onCreate() 中初始化（只需一次）
 * AppManager.init(this)
 *
 * // 2. 在任意位置获取 Application
 * val ctx = AppManager.app
 *
 * // 3. 判断前后台状态
 * if (AppManager.isForeground) { ... }
 *
 * // 4. 注册前后台监听
 * AppManager.addForegroundListener(object : AppManager.ForegroundListener {
 *     override fun onForeground() { /* 应用回到前台 */ }
 *     override fun onBackground() { /* 应用进入后台 */ }
 * })
 * ```
 *
 * ### 与 [com.crayon.devdroid.commom.manager.ActivityStackManager] 的区别
 * - [com.crayon.devdroid.commom.manager.ActivityStackManager]：管理单个 Activity 的生命周期，粒度在 Activity 层
 * - [AppManager]：管理整个应用进程的前后台状态，粒度在进程层
 *   （只要有任意一个 Activity 可见，[isForeground] 就为 true）
 *
 * ### 原理：为什么用 ProcessLifecycleOwner？
 * [ProcessLifecycleOwner] 聚合了所有 Activity 的生命周期事件：
 * - 第一个 Activity 执行 `onStart` → 触发进程级 `ON_START`（应用进入前台）
 * - 最后一个 Activity 执行 `onStop`  → 触发进程级 `ON_STOP`（应用进入后台）
 * - 屏幕旋转等重建过程中两个 Activity 会短暂重叠，不会误触发后台事件
 *
 * ### 注意
 * - [init] 必须在主线程调用，且只能调用一次
 * - [app] 使用 `lateinit`，未初始化前访问会抛 [UninitializedPropertyAccessException]
 * - 监听器列表使用 [CopyOnWriteArrayList]，支持在回调中安全增删监听器
 */
object AppManager : DefaultLifecycleObserver {
    
    // ─────────────────────────────────────────────────────────────────────────
    // 核心状态
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 全局 Application 实例。
     *
     * `lateinit`：延迟初始化，避免持有可能为 null 的引用。
     * 调用方在使用前应确保已调用 [init]，否则会抛出异常。
     */
    lateinit var app: Application
        private set
    
    /**
     * 当前应用是否处于前台（即至少有一个 Activity 对用户可见）。
     *
     * `@Volatile` 保证多线程可见性：主线程写入后，其他线程立即能读到最新值。
     * `private set`：外部只读，内部可写。
     */
    @Volatile
    var isForeground = false
        private set
    
    // ─────────────────────────────────────────────────────────────────────────
    // 前后台切换监听器
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 前后台切换回调接口。
     *
     * 实现类应保持轻量，回调均在**主线程**执行。
     */
    interface ForegroundListener {
        /** 应用从后台切回前台时调用（第一个 Activity 变为可见）。 */
        fun onForeground() {}
        
        /** 应用从前台退到后台时调用（最后一个 Activity 变为不可见）。 */
        fun onBackground() {}
    }
    
    /**
     * 监听器列表。
     *
     * 使用 [CopyOnWriteArrayList] 而非普通 ArrayList：
     * - 允许在 [onForeground] / [onBackground] 回调内部安全地增删监听器
     * - 读多写少的场景下性能可接受
     */
    private val foregroundListeners = CopyOnWriteArrayList<ForegroundListener>()
    
    /**
     * 注册前后台切换监听器。
     *
     * 重复注册同一实例无副作用（[CopyOnWriteArrayList] 不做去重，
     * 如需去重可改为 [LinkedHashSet] + 同步块）。
     *
     * @param listener 实现 [ForegroundListener] 的回调对象
     */
    fun addForegroundListener(listener: ForegroundListener) {
        foregroundListeners.add(listener)
    }
    
    /**
     * 移除前后台切换监听器，防止内存泄漏。
     *
     * 建议在 Activity / Fragment 的 `onDestroy` 中调用。
     *
     * @param listener 要移除的监听器实例
     */
    fun removeForegroundListener(listener: ForegroundListener) {
        foregroundListeners.remove(listener)
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 初始化
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 初始化 AppManager，在 [Application.onCreate] 中调用一次。
     *
     * 内部通过 [ProcessLifecycleOwner] 注册生命周期观察者，
     * 后续前后台切换将自动触发 [onStart] / [onStop]。
     *
     * @param application 全局 Application 实例
     */
    fun init(application: Application) {
        this.app = application
        ActivityStackManager.init(application)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 生命周期回调
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 应用进入前台时回调（第一个 Activity 执行 onStart 后触发）。
     *
     * [ProcessLifecycleOwner] 在所有 Activity 都不可见时才触发 [onStop]，
     * 因此屏幕旋转重建不会误触发本回调。
     */
    override fun onStart(owner: LifecycleOwner) {
        super.onStart(owner)
        isForeground = true
        foregroundListeners.forEach { it.onForeground() }
    }
    
    /**
     * 应用进入后台时回调（最后一个 Activity 执行 onStop 后触发）。
     *
     * 注意：用户按 Home 键、锁屏、跳转其他应用均会触发，
     * 但进程被系统强杀时**不会**触发（与 [ApplicationLifeCycle.onTerminate] 同理）。
     */
    override fun onStop(owner: LifecycleOwner) {
        super.onStop(owner)
        isForeground = false
        foregroundListeners.forEach { it.onBackground() }
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 对外公开 API —— 版本信息
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 获取应用版本名称（如 `"1.2.3"`）。
     *
     * 对应 `build.gradle` 中的 `versionName`，展示给用户看的版本号。
     * 获取失败时返回空字符串。
     */
    val versionName: String
        get() = runCatching {
            app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: ""
        }.getOrDefault("")
    
    /**
     * 获取应用版本号（如 `123`）。
     *
     * 对应 `build.gradle` 中的 `versionCode`，用于版本比较的整型编号。
     * 兼容 Android 9（API 28）以下的旧接口。
     * 获取失败时返回 -1。
     */
    val versionCode: Long
        get() = runCatching {
            val info = app.packageManager.getPackageInfo(app.packageName, 0)
            // Android 9+ 使用 longVersionCode，旧版使用 versionCode
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION") info.versionCode.toLong()
            }
        }.getOrDefault(-1L)
    
    /**
     * 获取应用包名（如 `"com.example.app"`）。
     */
    val packageName: String
        get() = app.packageName
    
    /**
     * 获取应用名称（对应 `AndroidManifest.xml` 中 `android:label` 的值）。
     * 获取失败时返回空字符串。
     */
    val appName: String
        get() = runCatching {
            val info = app.packageManager.getApplicationInfo(app.packageName, 0)
            app.packageManager.getApplicationLabel(info).toString()
        }.getOrDefault("")
    
  
    
    fun isInstall(packageName: String): Boolean {
        return app.packageManager.getInstalledApplications(0).any { it.packageName == packageName }
    }
    // ─────────────────────────────────────────────────────────────────────────
    // 对外公开 API —— 屏幕 & 电源状态
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 当前屏幕是否点亮（非息屏状态）。
     *
     * 结合 [isForeground] 可区分"用户主动切后台"和"锁屏导致进入后台"两种场景。
     *
     * ```kotlin
     * if (!AppManager.isForeground && !AppManager.isScreenOn) {
     *     // 用户锁屏，暂停耗电任务
     * }
     * ```
     */
    val isScreenOn: Boolean
        get() {
            val pm = app.getSystemService<PowerManager>() ?: return false
            return pm.isInteractive
        }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 对外公开 API —— 权限
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 检查应用是否已被授予指定权限。
     *
     * @param permission 权限字符串，如 `android.Manifest.permission.CAMERA`
     * @return `true` 表示已授权，`false` 表示未授权或被拒绝
     *
     * ```kotlin
     * if (AppManager.hasPermission(Manifest.permission.CAMERA)) {
     *     // 打开相机
     * }
     * ```
     */
    fun hasPermission(permission: String): Boolean =
        app.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    
    /**
     * 检查应用是否已被授予所有指定权限。
     *
     * @param permissions 权限字符串列表
     * @return `true` 表示全部已授权，否则返回 `false`
     */
    fun hasPermissions(vararg permissions: String): Boolean = permissions.all { hasPermission(it) }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 对外公开 API —— 进程 & 重启（委托 ProcessManager）
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 重启应用（启动 Launcher Activity 并杀死当前进程）。
     *
     * 内部委托 [ProcessManager.restartApp] 实现，此处作为便捷入口。
     *
     * ### 典型场景
     * - 切换账号后需要彻底重置应用状态
     * - 动态下发的配置项需要重启后才能生效
     */
    fun restart() = ProcessManager.restartApp(app)
    
    /**
     * 退出应用（直接杀死进程，不执行任何清理）。
     *
     * ⚠️ 谨慎使用：进程被杀死时未持久化的数据会丢失，
     * 建议在调用前完成必要的数据保存。
     */
    fun exit() = ProcessManager.killCurrentProcess()
}