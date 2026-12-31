package per.goweii.wanandroid.app.runtime

import android.app.Activity
import android.app.Application
import android.os.Bundle
import per.goweii.wanandroid.app.runtime.ActivityStackManager.popActivity
import per.goweii.wanandroid.core.log.AppLogger
import java.lang.ref.WeakReference
import java.util.ArrayDeque
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Activity 生命周期监听接口。
 *
 * 为 [Application.ActivityLifecycleCallbacks] 的轻量封装，各回调均提供默认空实现，
 * 调用方仅需覆盖关心的节点。触发顺序：
 * [onPreCreate] → [onCreated] → [onStarted] → [onResumed] → [onPaused] → [onStopped] → [onDestroyed]。
 *
 * 注意：`onActivitySaveInstanceState` 不纳入本接口。
 */
interface ActivityLifecycleListener {
    
    /** 在 `Activity.onCreate` 的 `super.onCreate` 之前触发。 */
    fun onPreCreate(activity: Activity, savedInstanceState: Bundle?) {}
    
    /** 在 `Activity.onCreate` 之后触发，此时目标 Activity 已入栈。 */
    fun onCreated(activity: Activity, savedInstanceState: Bundle?) {}
    
    fun onStarted(activity: Activity) {}
    
    fun onResumed(activity: Activity) {}
    
    fun onPaused(activity: Activity) {}
    
    fun onStopped(activity: Activity) {}
    
    /**
     * 在 `Activity.onDestroy` 触发。
     *
     * 回调时目标 Activity 仍在栈中（尚未出栈），便于监听器读取完整栈快照；回调结束后再执行出栈。
     */
    fun onDestroyed(activity: Activity) {}
}

/**
 * Activity 堆栈与全局生命周期管理器。
 *
 * ### 关键设计说明
 * 1. **创建顺序栈 ≠ 系统 Task 栈**：本类按 `onCreate` 顺序记录应用内 Activity，在 `singleTask` /
 *    `singleInstance` / 多 Task 场景下可能与系统返回栈存在差异，仅用于状态查询与批量关闭，不承担页面导航职责。
 * 2. **多窗口 / 分屏支持**：Android 7.0+ 允许多个 Activity 同时处于 RESUMED 状态，
 *    通过 [resumedActivitiesList] 跟踪全部前台 Activity，[currentActivity] 返回最后一次 `onResume` 的实例。
 * 3. **inline + `@Synchronized` 委托**：`@Synchronized` 对 `inline` 函数无效，因此对外暴露 `inline + reified`
 *    方法做类型转发，实际同步逻辑统一委托给 `@PublishedApi internal` 的 `*Internal` 方法。
 */
object ActivityStackManager {
    
    const val TAG = "ActivityStackManager"
    
    // ─────────────────────────────────────────────────────────────────────────
    // 核心数据结构
    // ─────────────────────────────────────────────────────────────────────────
    
    /** 按创建顺序维护的 Activity 弱引用栈（队尾 = 栈顶 = 最后创建的 Activity）。 */
    @PublishedApi
    internal val activityStack: ArrayDeque<WeakReference<Activity>> = ArrayDeque()
    
    /**
     * 当前处于 RESUMED 状态的 Activity 弱引用列表（分屏/小窗场景下可能有多个）。
     * 读多写少，使用 [CopyOnWriteArrayList] 实现遍历无锁。
     */
    private val resumedActivities: CopyOnWriteArrayList<WeakReference<Activity>> =
        CopyOnWriteArrayList()
    
    private data class ListenerEntry(
        val listener: ActivityLifecycleListener,
        val targetClass: Class<out Activity>?,
    )
    
    /**
     * 外部监听器列表（强引用持有，防止匿名对象/Lambda 被 GC 误回收）。
     * 约定谁注册谁反注册；推荐使用 [addListenerWithLifecycle] 或 [addListenerForWithLifecycle] 自动解绑。
     */
    private val listenerEntries: CopyOnWriteArrayList<ListenerEntry> = CopyOnWriteArrayList()
    
    // ─────────────────────────────────────────────────────────────────────────
    // 初始化
    // ─────────────────────────────────────────────────────────────────────────
    
    private var registeredAppRef: WeakReference<Application>? = null
    
    /**
     * 初始化 Activity 栈管理器（对同一 [Application] 实例幂等，重复调用安全）。
     */
    @Synchronized
    fun init(application: Application) {
        val previousApp = registeredAppRef?.get()
        if (previousApp === application) return
        previousApp?.unregisterActivityLifecycleCallbacks(lifecycleCallbacks)
        activityStack.clear()
        resumedActivities.clear()
        registeredAppRef = WeakReference(application)
        application.registerActivityLifecycleCallbacks(lifecycleCallbacks)
        AppLogger.d("ActivityStackManager initialized.", tag = TAG)
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 生命周期回调（先维护内部状态再对外广播；onDestroyed 反向以保留完整栈状态）
    // ─────────────────────────────────────────────────────────────────────────
    
    private val lifecycleCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityPreCreated(activity: Activity, savedInstanceState: Bundle?) {
            dispatchPreCreate(activity, savedInstanceState)
        }
        
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            pushActivity(activity)
            dispatchCreated(activity, savedInstanceState)
        }
        
        override fun onActivityStarted(activity: Activity) {
            dispatchStarted(activity)
        }
        
        override fun onActivityResumed(activity: Activity) {
            addResumed(activity)
            dispatchResumed(activity)
        }
        
        override fun onActivityPaused(activity: Activity) {
            removeResumed(activity)
            dispatchPaused(activity)
        }
        
        override fun onActivityStopped(activity: Activity) {
            dispatchStopped(activity)
        }
        
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        
        override fun onActivityDestroyed(activity: Activity) {
            // 先分发再出栈，确保监听器回调内仍可判断该 Activity 在栈中的位置
            dispatchDestroyed(activity)
            popActivity(activity)
        }
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 入栈 / 出栈 / Resumed 状态维护
    // ─────────────────────────────────────────────────────────────────────────
    
    @Synchronized
    private fun pushActivity(activity: Activity) {
        cleanDeadReferences()
        activityStack.addLast(WeakReference(activity))
        AppLogger.d(TAG) { "push → ${activity.javaClass.simpleName}  stackSize=${activityStack.size}" }
    }
    
    @Synchronized
    private fun popActivity(activity: Activity) {
        val iterator = activityStack.iterator()
        while (iterator.hasNext()) {
            val candidate = iterator.next().get()
            // 使用引用相等（===）精确匹配实例，同时顺带清理已失效弱引用
            if (candidate == null || candidate === activity) {
                iterator.remove()
            }
        }
        AppLogger.d(TAG) { "pop ← ${activity.javaClass.simpleName}  stackSize=${activityStack.size}" }
    }
    
    /** 清理 [activityStack] 中已被 GC 回收的弱引用（需由调用方持有同步锁）。 */
    private fun cleanDeadReferences() {
        val iterator = activityStack.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().get() == null) iterator.remove()
        }
    }
    
    private fun addResumed(activity: Activity) {
        resumedActivities.add(WeakReference(activity))
    }
    
    private fun removeResumed(activity: Activity) {
        resumedActivities.removeAll { ref -> ref.get() === activity || ref.get() == null }
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 监听器注册 / 反注册
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 注册全局生命周期监听器（需在适当时机调用 [removeListener] 避免泄漏）。
     */
    fun addListener(listener: ActivityLifecycleListener) {
        listenerEntries.add(ListenerEntry(listener, targetClass = null))
    }
    
    /**
     * Lambda 便捷重载版 [addListener]，返回创建的监听器实例供后续 [removeListener] 使用。
     */
    fun addListener(
        onPreCreate: ((Activity, Bundle?) -> Unit)? = null,
        onCreated: ((Activity, Bundle?) -> Unit)? = null,
        onStarted: ((Activity) -> Unit)? = null,
        onResumed: ((Activity) -> Unit)? = null,
        onPaused: ((Activity) -> Unit)? = null,
        onStopped: ((Activity) -> Unit)? = null,
        onDestroyed: ((Activity) -> Unit)? = null,
    ): ActivityLifecycleListener {
        val listener = object : ActivityLifecycleListener {
            override fun onPreCreate(activity: Activity, savedInstanceState: Bundle?) {
                onPreCreate?.invoke(activity, savedInstanceState)
            }
            
            override fun onCreated(activity: Activity, savedInstanceState: Bundle?) {
                onCreated?.invoke(activity, savedInstanceState)
            }
            
            override fun onStarted(activity: Activity) {
                onStarted?.invoke(activity)
            }
            
            override fun onResumed(activity: Activity) {
                onResumed?.invoke(activity)
            }
            
            override fun onPaused(activity: Activity) {
                onPaused?.invoke(activity)
            }
            
            override fun onStopped(activity: Activity) {
                onStopped?.invoke(activity)
            }
            
            override fun onDestroyed(activity: Activity) {
                onDestroyed?.invoke(activity)
            }
        }
        addListener(listener)
        return listener
    }
    
    /**
     * 注册按类型过滤的监听器，仅当事件目标为 [T]（含子类）时触发回调。
     */
    inline fun <reified T : Activity> addListenerFor(listener: ActivityLifecycleListener) {
        addListenerForInternal(T::class.java, listener)
    }
    
    @PublishedApi
    internal fun <T : Activity> addListenerForInternal(
        targetClass: Class<T>,
        listener: ActivityLifecycleListener,
    ) {
        listenerEntries.add(ListenerEntry(listener, targetClass = targetClass))
    }
    
    /**
     * 注册监听器并绑定到 [owner] 的生命周期，[owner] 销毁时自动移除业务监听器及清理器。
     */
    fun addListenerWithLifecycle(
        owner: Activity,
        onPreCreate: ((Activity, Bundle?) -> Unit)? = null,
        onCreated: ((Activity, Bundle?) -> Unit)? = null,
        onStarted: ((Activity) -> Unit)? = null,
        onResumed: ((Activity) -> Unit)? = null,
        onPaused: ((Activity) -> Unit)? = null,
        onStopped: ((Activity) -> Unit)? = null,
        onDestroyed: ((Activity) -> Unit)? = null,
    ): ActivityLifecycleListener {
        val listener = addListener(
            onPreCreate,
            onCreated,
            onStarted,
            onResumed,
            onPaused,
            onStopped,
            onDestroyed
        )
        // 挂载一次性清理器，在 owner 销毁时自动解绑业务监听器与自身
        val cleaner = object : ActivityLifecycleListener {
            override fun onDestroyed(activity: Activity) {
                if (activity === owner) {
                    removeListener(listener)
                    removeListener(this)
                }
            }
        }
        addListener(cleaner)
        return listener
    }
    
    /**
     * 注册按类型过滤且绑定 [owner] 生命周期的监听器，[owner] 销毁时自动解绑。
     */
    inline fun <reified T : Activity> addListenerForWithLifecycle(
        owner: Activity,
        listener: ActivityLifecycleListener,
    ): ActivityLifecycleListener {
        addListenerForInternal(T::class.java, listener)
        val cleaner = object : ActivityLifecycleListener {
            override fun onDestroyed(activity: Activity) {
                if (activity === owner) {
                    removeListener(listener)
                    removeListener(this)
                }
            }
        }
        addListener(cleaner)
        return listener
    }
    
    /**
     * 按实例引用精确反注册监听器（兼容全局及按类型过滤注册的监听器）。
     */
    fun removeListener(listener: ActivityLifecycleListener) {
        listenerEntries.removeAll { it.listener === listener }
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 监听器分发
    // ─────────────────────────────────────────────────────────────────────────
    
    private inline fun dispatch(activity: Activity, block: (ActivityLifecycleListener) -> Unit) {
        for (entry in listenerEntries) {
            if (entry.targetClass == null || entry.targetClass.isInstance(activity)) {
                block(entry.listener)
            }
        }
    }
    
    private fun dispatchPreCreate(activity: Activity, savedInstanceState: Bundle?) {
        dispatch(activity) { it.onPreCreate(activity, savedInstanceState) }
    }
    
    private fun dispatchCreated(activity: Activity, savedInstanceState: Bundle?) {
        dispatch(activity) { it.onCreated(activity, savedInstanceState) }
    }
    
    private fun dispatchStarted(activity: Activity) {
        dispatch(activity) { it.onStarted(activity) }
    }
    
    private fun dispatchResumed(activity: Activity) {
        dispatch(activity) { it.onResumed(activity) }
    }
    
    private fun dispatchPaused(activity: Activity) {
        dispatch(activity) { it.onPaused(activity) }
    }
    
    private fun dispatchStopped(activity: Activity) {
        dispatch(activity) { it.onStopped(activity) }
    }
    
    private fun dispatchDestroyed(activity: Activity) {
        dispatch(activity) { it.onDestroyed(activity) }
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 状态查询
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 栈顶 Activity（最后调用 `onCreate` 的实例）。
     *
     * 在 `singleTask`、分屏或重建场景下可能与当前前台页面不一致；获取交互中的页面请优先使用 [currentActivity]。
     */
    @get:Synchronized
    val topActivity: Activity?
        get() = activityStack.peekLast()?.get()
    
    /**
     * 当前前台 Activity（最后一次进入 `onResume` 的实例；分屏模式下如需全部前台页面请使用 [resumedActivitiesList]）。
     */
    @get:Synchronized
    val currentActivity: Activity?
        get() {
            cleanResumedDeadReferences()
            return resumedActivities.lastOrNull()?.get()
        }
    
    /**
     * 所有当前处于 RESUMED 状态的 Activity 快照（按 `onResume` 顺序排列，兼容分屏/小窗多前台场景）。
     */
    @get:Synchronized
    val resumedActivitiesList: List<Activity>
        get() {
            cleanResumedDeadReferences()
            return resumedActivities.mapNotNull { it.get() }
        }
    
    /** 是否存在至少一个处于前台 RESUMED 状态的 Activity。 */
    @get:Synchronized
    val hasResumedActivity: Boolean
        get() {
            cleanResumedDeadReferences()
            return resumedActivities.isNotEmpty()
        }
    
    /** 当前存活的 Activity 数量（已过滤被 GC 回收的弱引用）。 */
    @get:Synchronized
    val activityCount: Int
        get() = activityStack.count { it.get() != null }
    
    /** 当前 Activity 栈是否为空。 */
    @get:Synchronized
    val isStackEmpty: Boolean
        get() = activityCount == 0
    
    private fun cleanResumedDeadReferences() {
        resumedActivities.removeAll { it.get() == null }
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 查找 & 判断
    // ─────────────────────────────────────────────────────────────────────────
    
    /** 从栈顶向栈底查找首个匹配类型 [T] 的 Activity，未找到返回 null。 */
    inline fun <reified T : Activity> findActivity(): T? =
        findActivityInternal(T::class.java)
    
    @Suppress("UNCHECKED_CAST")
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> findActivityInternal(targetClass: Class<T>): T? {
        val iterator = activityStack.descendingIterator()
        while (iterator.hasNext()) {
            val activity = iterator.next().get()
            if (activity != null && targetClass.isInstance(activity)) return activity as T
        }
        return null
    }
    
    /** 查找栈中所有匹配类型 [T] 的 Activity（按栈底到栈顶创建顺序返回）。 */
    inline fun <reified T : Activity> findAllActivities(): List<T> =
        findAllActivitiesInternal(T::class.java)
    
    @Suppress("UNCHECKED_CAST")
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> findAllActivitiesInternal(targetClass: Class<T>): List<T> {
        return activityStack.mapNotNull { ref ->
            val activity = ref.get()
            if (activity != null && targetClass.isInstance(activity)) activity as T else null
        }
    }
    
    /** 判断栈中是否存在指定类型 [T] 的 Activity。 */
    inline fun <reified T : Activity> containsActivity(): Boolean =
        findActivityInternal(T::class.java) != null
    
    // ─────────────────────────────────────────────────────────────────────────
    // 关闭与重建操作
    // ─────────────────────────────────────────────────────────────────────────
    
    /** 关闭栈中所有匹配类型 [T] 的 Activity。 */
    inline fun <reified T : Activity> finishActivity() = finishActivityInternal(T::class.java)
    
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> finishActivityInternal(targetClass: Class<T>) {
        // 先收集快照再统一 finish，避免遍历期间并发回调修改栈结构
        val activitiesToFinish = activityStack.mapNotNull { ref ->
            val activity = ref.get()
            if (activity != null && targetClass.isInstance(activity)) activity else null
        }
        activitiesToFinish.forEach { it.finish() }
        if (activitiesToFinish.isNotEmpty()) {
            AppLogger.d(TAG) { "finished → ${targetClass.simpleName} x${activitiesToFinish.size}" }
        }
    }
    
    /** 关闭除指定类型 [T] 之外的所有 Activity（如登录成功后清理中间页）。 */
    inline fun <reified T : Activity> finishAllExcept() = finishAllExceptInternal(T::class.java)
    
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> finishAllExceptInternal(targetClass: Class<T>) {
        val activitiesToFinish = activityStack.mapNotNull { ref ->
            val activity = ref.get()
            if (activity != null && !targetClass.isInstance(activity)) activity else null
        }
        activitiesToFinish.forEach { it.finish() }
        AppLogger.d(TAG) { "finishAllExcept → kept ${targetClass.simpleName}, finishing ${activitiesToFinish.size} others" }
    }
    
    /**
     * 关闭栈中所有未处于 finishing 状态的 Activity。
     *
     * 不主动调用 `activityStack.clear()`，交由系统后续触发 `onActivityDestroyed` → [popActivity] 统一出栈，
     * 保证栈状态与系统实际生命周期一致。
     */
    @Synchronized
    fun finishAll() {
        val activitiesToFinish = activityStack.mapNotNull { ref ->
            ref.get()?.takeIf { !it.isFinishing }
        }
        activitiesToFinish.forEach { it.finish() }
        AppLogger.d(TAG) { "finishAll → finishing ${activitiesToFinish.size} activities." }
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 调试工具
    // ─────────────────────────────────────────────────────────────────────────
    
    /** 返回当前所有存活 Activity 的简单类名快照（栈底到栈顶）。 */
    @Synchronized
    fun getStackSnapshot(): List<String> =
        activityStack.mapNotNull { it.get()?.javaClass?.simpleName }
    
    /** 将当前 Activity 栈（栈顶到栈底）及 RESUMED 状态输出至日志。 */
    @Synchronized
    fun printStack() {
        AppLogger.d("── Activity Stack (top → bottom) ──", tag = TAG)
        val snapshot = getStackSnapshot()
        if (snapshot.isEmpty()) {
            AppLogger.d("  (empty)", tag = TAG)
        } else {
            for (index in snapshot.indices.reversed()) {
                val prefix = when (index) {
                    snapshot.lastIndex -> "[TOP] "
                    0 -> "[BTM] "
                    else -> "      "
                }
                AppLogger.d("  $prefix${snapshot[index]}", tag = TAG)
            }
        }
        val resumed = resumedActivitiesList
        if (resumed.isNotEmpty()) {
            AppLogger.d("── Resumed Activities ──", tag = TAG)
            resumed.forEach { AppLogger.d("  [RESUMED] ${it.javaClass.simpleName}", tag = TAG) }
        }
    }
    
    /**
     * 重建栈中所有未关闭的 Activity（保持栈顺序不变）。
     *
     * 仅建议用于全局换肤、语言切换等需要所有页面重新走 `onCreate` 的配置变更场景。
     */
    @Synchronized
    fun recreateAll() {
        activityStack.forEach { ref ->
            ref.get()?.takeIf { !it.isFinishing }?.recreate()
        }
        AppLogger.d("recreateAll → all activities recreated.", tag = TAG)
    }
    
    /**
     * 重建栈中所有未关闭的 Activity，跳过 [excluded] 指定的类型（含子类）。
     * 用于全局换肤等需要保留过渡页（如 RecreateAnimActivity）不被重建的场景。
     */
    @Synchronized
    fun recreateAllExcept(vararg excluded: Class<out Activity>) {
        activityStack.forEach { ref ->
            val activity = ref.get() ?: return@forEach
            if (activity.isFinishing) return@forEach
            if (excluded.any { it.isInstance(activity) }) return@forEach
            activity.recreate()
        }
        AppLogger.d(
            "recreateAllExcept → activities recreated (excluded=${excluded.joinToString { it.simpleName }}).",
            tag = TAG,
        )
    }
    
    /** 仅重建当前栈顶 Activity。 */
    fun recreateTop() {
        topActivity?.takeIf { !it.isFinishing }?.recreate()
    }
}
