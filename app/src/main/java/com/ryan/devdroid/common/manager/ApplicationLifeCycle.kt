package com.ryan.devdroid.common.manager

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration


/**
 * Application 生命周期代理接口。
 *
 * ### 设计意图
 * 将 [Application] 的各个生命周期回调抽象为接口，使各业务模块（如网络、推送、埋点）
 * 可以独立实现该接口并在 Application 中统一注册，避免将所有初始化逻辑堆砌在
 * Application 类中，实现**关注点分离**。
 *
 * ### 典型用法
 * ```kotlin
 * // 1. 各模块实现接口
 * class NetworkModule : ApplicationLifeCycle {
 *     override fun onCreate(application: Application) {
 *         OkHttpClient.Builder().build() // 初始化网络库
 *     }
 * }
 *
 * // 2. Application 中统一分发
 * class MyApplication : Application() {
 *
 *     private val modules: List<ApplicationLifeCycle> = listOf(
 *         NetworkModule(),
 *         PushModule(),
 *         AnalyticsModule(),
 *     )
 *
 *     override fun attachBaseContext(base: Context) {
 *         super.attachBaseContext(base)
 *         modules.forEach { it.attachBaseContext(base) }
 *     }
 *
 *     override fun onCreate() {
 *         super.onCreate()
 *         modules.forEach { it.onCreate(this) }
 *     }
 * }
 * ```
 *
 * ### 注意
 * - 接口方法与 [Application] 的同名方法一一对应，含义完全相同。
 * - 实现类应保持**幂等性**：同一方法被多次调用时不应产生副作用。
 * - [attachBaseContext] 早于 [onCreate] 执行，不可在此处访问 Application 级别的资源。
 *
 * @see Application
 */
interface ApplicationLifeCycle {
    
    /**
     * 对应 [Application.attachBaseContext]，在 Application 被附加到基础 Context 时调用。
     *
     * ### 调用时机
     * 这是 Application 生命周期中**最早**的回调，早于 [onCreate]。
     * 系统在创建 Application 实例后，第一件事就是调用此方法为其绑定 Context。
     *
     * ### 典型用途
     * - 安装多语言 / 字体缩放等 Context 包装（如 [android.content.ContextWrapper]）
     * - 初始化需要 Context 但不依赖 Application 完整状态的库（如 MultiDex）
     *
     * ### 注意
     * - 此时 Application 尚未完成初始化，**不可调用** `getApplicationContext()`
     *   或访问任何 Application 级别的单例。
     * - 若需要替换 Context（如适配字体大小），应在此处完成，而非在 [onCreate]。
     *
     * @param context 系统传入的基础 Context，通常是 [android.app.ContextImpl] 的实例
     */
    fun attachBaseContext(context: Context)
    
    /**
     * 对应 [Application.onCreate]，在应用进程启动、Application 完成初始化后调用。
     *
     * ### 调用时机
     * 进程启动后仅调用**一次**。此时 Application 已完全初始化，可以安全地访问
     * `application.applicationContext` 及各类系统服务。
     *
     * ### 典型用途
     * - SDK / 三方库的初始化（网络、图片加载、数据库、推送、崩溃收集等）
     * - 全局单例的创建与注册
     * - 注册 [Application.ActivityLifecycleCallbacks] 等全局监听器
     *
     * ### 注意
     * - 此方法运行在**主线程**，耗时操作应移至子线程或懒加载，避免 ANR。
     * - 进程被系统杀死重启时会再次调用，初始化逻辑应具备幂等性。
     *
     * @param application 已完成初始化的全局 Application 实例
     */
    fun onCreate(application: Application)
    
    /**
     * 对应 [Application.onConfigurationChanged]，在系统配置发生运行时变更时调用。
     *
     * ### 调用时机
     * 用户操作或系统行为导致配置变更时触发，常见场景：
     * - 旋转屏幕（横竖屏切换）
     * - 切换系统语言 / 地区
     * - 调整字体大小或显示大小
     * - 深色模式 / 浅色模式切换
     * - 折叠屏展开 / 折叠
     *
     * ### 典型用途
     * - 刷新依赖语言或主题的全局资源缓存
     * - 通知需要重新加载配置的模块（如图片加载器的缓存策略）
     *
     * ### 注意
     * - 此回调在 Application 层触发，**晚于** Activity 的 `onConfigurationChanged`。
     * - Activity 已在 `AndroidManifest.xml` 中声明处理的配置项不会触发 Activity 重建，
     *   但仍会触发此 Application 级别的回调。
     * - 不应在此处执行耗时操作，因为主线程正在处理配置变更。
     *
     * @param application 全局 Application 实例
     * @param newConfig   变更后的最新配置信息，可通过其字段判断具体变更类型，
     *                    例如 [Configuration.locale]、[Configuration.orientation] 等
     */
    fun onConfigurationChanged(application: Application, newConfig: Configuration)
    
    /**
     * 对应 [Application.onTerminate]，理论上在模拟器中应用"正常退出"时调用。
     *
     * ### ⚠️ 重要警告：在真实设备上此方法**永远不会被调用**
     * Android 的进程管理机制中，应用进程通常由系统直接杀死（`SIGKILL`），
     * 而不是通过正常退出流程终止。因此：
     * - **模拟器**：可能触发（仅用于模拟场景）
     * - **真实设备**：不会触发，无论是用户划掉应用还是系统回收内存
     *
     * ### 实际建议
     * **不要**依赖此方法做资源释放、数据持久化等关键清理工作，这些逻辑应在
     * Activity / Service 的 `onDestroy` 或 `onStop` 中完成，
     * 或使用 [androidx.lifecycle.ProcessLifecycleOwner] 监听应用进入后台的时机。
     *
     * @param application 全局 Application 实例
     */
    fun onTerminate(application: Application)
    
    /**
     * 对应 [Application.onLowMemory]，在系统内存严重不足时调用。
     *
     * ### 调用时机
     * 系统内存处于低水位线（Low Memory Killer 即将开始杀进程）时，
     * 向**所有后台进程**发出此回调，警告它们主动释放内存，否则可能被强制回收。
     *
     * ### 典型用途
     * - 清空图片内存缓存（如 Glide 的 `Glide.get(context).clearMemory()`）
     * - 释放可以重建的大型数据结构
     * - 取消尚未执行的非关键性后台任务
     *
     * ### 与 [onTrimMemory] 的关系
     * - [onLowMemory]：API 14 之前的遗留接口，粒度粗，只有"内存低"一种信号。
     * - [onTrimMemory]：API 14+ 引入，提供多个级别的内存压力信号，优先使用它。
     * - 为了兼容旧版本，两者通常同时实现；API 14+ 系统会优先调用 [onTrimMemory]。
     *
     * ### 注意
     * - 此方法运行在**主线程**，释放内存的操作若耗时较长应异步执行。
     * - 前台应用通常不会收到此回调；若收到，说明系统内存极度紧张。
     *
     * @param application 全局 Application 实例
     */
    fun onLowMemory(application: Application)
    
    /**
     * 对应 [Application.onTrimMemory]，在系统需要回收内存时按级别通知应用。
     *
     * ### 调用时机
     * API 14+ 引入，提供比 [onLowMemory] 更细粒度的内存压力感知，
     * 应用在前台和后台时均可能收到，但 [level] 含义不同。
     *
     * ### level 取值及含义
     *
     * **应用在前台时：**
     * | level 常量 | 值 | 含义 |
     * |---|---|---|
     * | [ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE] | 5 | 系统内存略紧，建议释放非必要资源 |
     * | [ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW]      | 10 | 系统内存较紧，建议积极释放资源 |
     * | [ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL] | 15 | 系统内存极紧，若不释放可能被杀 |
     *
     * **应用切到后台时：**
     * | level 常量 | 值 | 含义 |
     * |---|---|---|
     * | [ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN]        | 20 | UI 刚进入后台，可释放 UI 相关资源 |
     * | [ComponentCallbacks2.TRIM_MEMORY_BACKGROUND]       | 40 | 应用已进入 LRU 缓存列表靠后位置 |
     * | [ComponentCallbacks2.TRIM_MEMORY_MODERATE]         | 60 | 应用处于 LRU 列表中间，面临回收风险 |
     * | [ComponentCallbacks2.TRIM_MEMORY_COMPLETE]         | 80 | 应用处于 LRU 列表最前，即将被系统杀死 |
     *
     * ### 典型用途
     * ```kotlin
     * override fun onTrimMemory(application: Application, level: Int) {
     *     when {
     *         level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE   -> { /* 释放所有可重建缓存 */ }
     *         level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> { /* 释放部分缓存 */ }
     *         level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN  -> { /* 释放 UI 资源 */ }
     *     }
     * }
     * ```
     *
     * ### 注意
     * - 优先根据 [level] 分级处理，释放的资源量应与内存压力成正比。
     * - [ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN] 是判断"应用刚进入后台"的
     *   可靠时机，可在此处暂停不必要的后台任务。
     * - 此方法运行在**主线程**，避免在此执行耗时的同步释放操作。
     *
     * @param application 全局 Application 实例
     * @param level       内存压力级别，取值为 [ComponentCallbacks2] 中的 `TRIM_MEMORY_*` 常量
     *
     * @see ComponentCallbacks2
     */
    fun onTrimMemory(application: Application, level: Int)
}