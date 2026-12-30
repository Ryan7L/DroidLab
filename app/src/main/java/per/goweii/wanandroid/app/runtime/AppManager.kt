package per.goweii.wanandroid.app.runtime

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.getSystemService
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 应用级生命周期管理单例。
 *
 * ### 职责
 * - 持有全局 [Application] 引用，供各模块安全获取应用级 Context
 * - 基于 [ProcessLifecycleOwner] 监听进程级前后台切换（同时暴露 [isForegroundFlow] 与传统回调接口）
 * - 缓存并提供应用版本、包名、应用名、亮屏状态与权限检查等常用能力
 *
 * ### 与 [ActivityStackManager] 的区别
 * - [ActivityStackManager]：管理单个 Activity 的入栈、出栈与生命周期，粒度在 Activity 层
 * - [AppManager]：管理整个应用进程的前后台状态，粒度在进程层
 */
object AppManager : DefaultLifecycleObserver {

    private val initialized = AtomicBoolean(false)

    val isInitialized: Boolean
        get() = initialized.get()

    /**
     * 全局 Application 实例。未调用 [attach] / [init] 前访问会抛出 [UninitializedPropertyAccessException]。
     */
    @JvmStatic
    lateinit var app: Application
        private set

    private val _isForegroundFlow = MutableStateFlow(false)

    /**
     * 进程前后台状态响应式数据流（推荐在 Activity / Fragment 中通过 `collectWhenStarted` 订阅，自动防泄漏）。
     */
    val isForegroundFlow: StateFlow<Boolean> = _isForegroundFlow.asStateFlow()

    /**
     * 当前应用是否处于前台（至少有一个 Activity 对用户可见）。
     */
    val isForeground: Boolean
        get() = _isForegroundFlow.value

    /**
     * 前后台切换回调接口（回调均在主线程执行，实现应保持轻量）。
     */
    interface ForegroundListener {
        /** 应用从后台切回前台时调用（第一个 Activity 变为可见）。 */
        fun onForeground() {}

        /** 应用从前台退到后台时调用（最后一个 Activity 变为不可见）。 */
        fun onBackground() {}
    }

    private val foregroundListeners = CopyOnWriteArrayList<ForegroundListener>()

    /**
     * 注册前后台切换监听器（自动按实例去重，防止重复回调）。
     * 如在 UI 层订阅，更推荐直接收集 [isForegroundFlow]。
     */
    fun addForegroundListener(listener: ForegroundListener) {
        foregroundListeners.addIfAbsent(listener)
    }

    /**
     * 移除前后台切换监听器，防止内存泄漏。
     */
    fun removeForegroundListener(listener: ForegroundListener) {
        foregroundListeners.remove(listener)
    }

    /**
     * 仅绑定全局 [Application] 引用（不依赖 `ProcessLifecycleOwner`），可在任意进程最早阶段安全调用。
     */
    @Synchronized
    fun attach(application: Application) {
        if (::app.isInitialized && app === application) return
        app = application
    }

    /**
     * 初始化 AppManager，建议在 [Application.onCreate] 中调用一次（幂等，重复调用安全）。
     * 注意：[ActivityStackManager] 需单独初始化。
     */
    @Synchronized
    fun init(application: Application) {
        attach(application)
        // 仅首次初始化挂载进程生命周期监听，避免重复回调
        if (initialized.compareAndSet(false, true)) {
            ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        super.onStart(owner)
        _isForegroundFlow.value = true
        foregroundListeners.forEach { it.onForeground() }
    }

    /**
     * 最后一个 Activity 进入 onStop 时回调（按 Home、锁屏、切换应用触发；进程被强杀时不会触发）。
     */
    override fun onStop(owner: LifecycleOwner) {
        super.onStop(owner)
        _isForegroundFlow.value = false
        foregroundListeners.forEach { it.onBackground() }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 应用基础信息（进程内恒定不变，使用 lazy 缓存避免重复 Binder IPC）
    // ─────────────────────────────────────────────────────────────────────────

    val versionName: String by lazy {
        runCatching {
            getPackageInfoCompat(app.packageName)?.versionName.orEmpty()
        }.getOrDefault("")
    }

    val versionCode: Long by lazy {
        runCatching {
            val packageInfo = getPackageInfoCompat(app.packageName) ?: return@runCatching -1L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
        }.getOrDefault(-1L)
    }

    val packageName: String
        get() = app.packageName

    val appName: String by lazy {
        runCatching {
            val applicationInfo = getApplicationInfoCompat(app.packageName) ?: return@runCatching ""
            app.packageManager.getApplicationLabel(applicationInfo).toString()
        }.getOrDefault("")
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 屏幕、权限与安装检测
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 当前屏幕是否点亮（可结合 [isForeground] 区分用户切后台与锁屏）。
     */
    val isScreenOn: Boolean
        get() = app.getSystemService<PowerManager>()?.isInteractive == true

    fun hasPermission(permission: String): Boolean =
        app.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    fun hasPermissions(vararg permissions: String): Boolean =
        permissions.all { hasPermission(it) }

    /**
     * 判断指定包名的应用是否已安装。
     * 注意：Android 11（API 30）起受包可见性限制，查询第三方应用前需在 AndroidManifest.xml 中声明 `<queries>`。
     */
    fun isAppInstalled(packageName: String): Boolean =
        getPackageInfoCompat(packageName) != null

    private fun getPackageInfoCompat(packageName: String): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            app.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            app.packageManager.getPackageInfo(packageName, 0)
        }
    }.getOrNull()

    private fun getApplicationInfoCompat(packageName: String): ApplicationInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            app.packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            app.packageManager.getApplicationInfo(packageName, 0)
        }
    }.getOrNull()
}
