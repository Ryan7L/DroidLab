package com.ryan.dev.common.utils

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.util.Log
import com.ryan.dev.common.utils.ActivityStackManager.activityStack
import com.ryan.dev.common.utils.ActivityStackManager.addListener
import com.ryan.dev.common.utils.ActivityStackManager.addListenerFor
import com.ryan.dev.common.utils.ActivityStackManager.addListenerWithLifecycle
import com.ryan.dev.common.utils.ActivityStackManager.currentActivity
import com.ryan.dev.common.utils.ActivityStackManager.findActivity
import com.ryan.dev.common.utils.ActivityStackManager.findActivityInternal
import com.ryan.dev.common.utils.ActivityStackManager.finishActivity
import com.ryan.dev.common.utils.ActivityStackManager.finishActivityInternal
import com.ryan.dev.common.utils.ActivityStackManager.finishAll
import com.ryan.dev.common.utils.ActivityStackManager.finishAllExcept
import com.ryan.dev.common.utils.ActivityStackManager.hasResumedActivity
import com.ryan.dev.common.utils.ActivityStackManager.listenerEntries
import com.ryan.dev.common.utils.ActivityStackManager.popActivity
import com.ryan.dev.common.utils.ActivityStackManager.pushActivity
import com.ryan.dev.common.utils.ActivityStackManager.recreateAll
import com.ryan.dev.common.utils.ActivityStackManager.removeListener
import com.ryan.dev.common.utils.ActivityStackManager.resumedActivities
import com.ryan.dev.common.utils.ActivityStackManager.resumedActivitiesList
import com.ryan.dev.common.utils.ActivityStackManager.topActivity
import java.lang.ref.WeakReference
import java.util.ArrayDeque
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Activity 生命周期监听接口。
 *
 * ### 为什么不直接使用 [Application.ActivityLifecycleCallbacks]？
 * [Application.ActivityLifecycleCallbacks] 是 Java 接口，没有默认方法体，
 * 实现方必须把 6 个方法全部 override，即使只关心 onCreate 也要写 5 个空方法。
 *
 * 本接口的每个方法都有默认空实现 `{}`，调用方只需重写自己关心的方法：
 * ```kotlin
 * ActivityStackManager.addListener(object : ActivityLifecycleListener {
 *     override fun onCreated(activity: Activity, savedInstanceState: Bundle?) {
 *         // 只关心 onCreate，其余 5 个方法自动跳过
 *     }
 * })
 * ```
 *
 * ### 生命周期顺序
 * [onPreCreate] → [onCreated] → [onStarted] → [onResumed] →
 * [onPaused] → [onStopped] → [onDestroyed]
 *
 * 其中 [onPreCreate] 对应系统 `onActivityPreCreated`，在 `super.onCreate()` 之前触发。
 * `onActivitySaveInstanceState` 不纳入本接口，因为它与 Activity 生命周期节点无关。
 */
interface ActivityLifecycleListener {

    /** 在 Activity.onCreate 的 super 调用之前触发。 */
    fun onPreCreate(activity: Activity, savedInstanceState: Bundle?) {}

    /** 在 Activity.onCreate 的 super 调用之后触发（Activity 已入栈）。 */
    fun onCreated(activity: Activity, savedInstanceState: Bundle?) {}

    /** 在 Activity.onStart 触发。 */
    fun onStarted(activity: Activity) {}

    /** 在 Activity.onResume 触发（Activity 进入前台可见）。 */
    fun onResumed(activity: Activity) {}

    /** 在 Activity.onPause 触发（Activity 即将离开前台）。 */
    fun onPaused(activity: Activity) {}

    /** 在 Activity.onStop 触发（Activity 完全不可见）。 */
    fun onStopped(activity: Activity) {}

    /**
     * 在 Activity.onDestroy 触发（Activity 即将销毁）。
     *
     * 注意：此时 Activity 仍在栈中（尚未 pop），监听器可以获取完整的栈状态。
     * 回调结束后系统会自动将该 Activity 从栈中移除。
     */
    fun onDestroyed(activity: Activity) {}
}

/**
 * Activity 堆栈管理器。
 *
 * ### 职责
 * - 统一管理应用内所有 Activity 的生命周期
 * - 提供安全的 Activity 查找、关闭等操作
 * - 避免内存泄漏（使用 [WeakReference] 持有 Activity）
 * - 对外广播生命周期事件，允许任意模块以监听器方式介入生命周期节点
 * - 支持分屏 / 小窗 / 多窗口场景（多个 Activity 同时处于 RESUMED 状态）
 *
 * ### 重要说明
 *
 * **1. 本类维护的是"创建顺序栈"，不等同于 Android 系统 Task 栈。**
 * 在 `launchMode="singleTask"` / `singleInstance` / 多 Task / 外部 Intent 等场景下，
 * 本类的栈与系统 Task 栈可能出现语义差异。导航操作请使用 Android 的 Intent /
 * Navigation 组件，本类不提供导航功能。
 *
 * **2. 分屏 / 小窗模式下，Android 7.0+ 允许同时存在两个处于 RESUMED 状态的 Activity。**
 * 本类通过 [resumedActivitiesList] 跟踪所有前台 Activity，而非仅记录一个。
 *
 * ### 使用方式
 * ```kotlin
 * // 在 Application#onCreate() 中初始化一次
 * ActivityStackManager.init(this)
 *
 * // 获取最后创建的 Activity（不一定是当前前台）
 * val top = ActivityStackManager.topActivity
 *
 * // 获取当前前台 Activity（分屏场景返回最后 onResume 的那个）
 * val current = ActivityStackManager.currentActivity
 *
 * // 获取所有前台 Activity（分屏模式下可能有 2 个）
 * val allResumed = ActivityStackManager.resumedActivitiesList
 * ```
 *
 * ### inline 函数的两个编译器限制
 *
 * **限制一：** `inline` 函数无法访问 `private` 成员。
 * 原因：inline 函数在编译时被展开到调用处，调用处代码无法访问本文件的 `private` 符号。
 * 解决：将需要被 inline 函数访问的数据结构标记为 `@PublishedApi internal`：
 * - `internal`：模块内可见（不暴露给外部模块）
 * - `@PublishedApi`：允许 public inline 函数访问该 internal 成员
 * - 效果：对普通调用者不可见（IDE 不提示），仅 inline 展开时编译器可见
 *
 * **限制二：** `@Synchronized` 对 `inline` 函数无效。
 * 原因：`@Synchronized` 本质是在方法入口加锁，而 inline 展开后不再以方法形式存在。
 * 解决：将真正需要同步的逻辑抽取到非 inline 的 `internal` 函数中，inline 函数只做
 * 泛型类型转换与委托。本文件将此类函数统一命名为 `xxxInternal`。
 */
object ActivityStackManager {

    const val TAG = "ActivityStackManager"

    // ─────────────────────────────────────────────────────────────────────────
    // 核心数据结构
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Activity 弱引用双端队列（按创建顺序排列，充当栈使用）。
     *
     * **为什么是 `@PublishedApi internal` 而非 `private`？**
     * inline 函数在编译期被展开到调用处，调用处无法访问 `private` 成员。
     * `@PublishedApi` + `internal` 是 Kotlin 官方推荐的折中方案：
     * - 对同模块内的普通代码：`internal` 使其不可见
     * - 对 public inline 函数展开后的字节码：`@PublishedApi` 使编译器允许访问
     *
     * 队列尾部（[ArrayDeque.peekLast]）= 栈顶 = 最后创建的 Activity。
     * 注意：栈顶不一定等于当前前台 Activity，详见 [topActivity] 与 [currentActivity] 的区别。
     */
    @PublishedApi
    internal val activityStack: ArrayDeque<WeakReference<Activity>> = ArrayDeque()

    /**
     * 当前处于 RESUMED 状态的 Activity 弱引用列表。
     *
     * 普通场景下只有一个；分屏 / 小窗模式下 Android 7.0+ 允许同时存在两个 RESUMED Activity，
     * 本列表会同时跟踪它们。
     *
     * **为什么用 [CopyOnWriteArrayList] 而不是像 [activityStack] 那样手动 @Synchronized？**
     * - [activityStack] 是"写多读多"且需要在遍历中做 `iterator.remove()`（如 [popActivity]），
     *   用普通集合 + 手动加锁更可控。
     * - [resumedActivities] 是典型的"读多写极少"场景：每次生命周期变化都要遍历分发（读），
     *   而 onResume/onPaused 触发的写操作频率相对较低。
     *   [CopyOnWriteArrayList] 写时复制整个数组，读（遍历）完全无锁，不会抛
     *   `ConcurrentModificationException`，适合高频读低频写的并发场景。
     */
    private val resumedActivities: CopyOnWriteArrayList<WeakReference<Activity>> = CopyOnWriteArrayList()

    // ─────────────────────────────────────────────────────────────────────────
    // 监听器数据结构
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 监听器条目：监听器本体 + 可选的类型过滤条件。
     *
     * `targetClass == null`：全局监听器，对所有 Activity 生效。
     * `targetClass != null`：按类型过滤，只对指定类型的 Activity 生效（通过 [addListenerFor] 注册）。
     *
     * 使用 `data class` 让 [removeListener] 能通过 `listener` 字段的引用相等 (`===`) 精确匹配移除。
     */
    private data class ListenerEntry(
        val listener: ActivityLifecycleListener,
        val targetClass: Class<out Activity>?
    )

    /**
     * 外部监听器列表，所有注册的监听器存储在此。
     *
     * **内存安全说明：** 本列表**强引用**持有监听器，而非像 [activityStack] 那样使用弱引用。
     * 原因是调用方通常以匿名对象 / lambda 形式传入监听器，这类对象本身没有其他强引用持有者，
     * 如果这里也用弱引用，极可能注册后瞬间被 GC 回收，导致监听器"随机失效"。
     *
     * 因此约定：**谁注册，谁负责反注册**。
     * 推荐使用 [addListenerWithLifecycle] 绑定 Activity 生命周期自动解除，
     * 或在 Activity.onDestroy / ViewModel.onCleared 中手动调用 [removeListener]。
     */
    private val listenerEntries: CopyOnWriteArrayList<ListenerEntry> = CopyOnWriteArrayList()

    // ─────────────────────────────────────────────────────────────────────────
    // 初始化
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 初始化 Activity 栈管理器。
     *
     * 在 [Application.onCreate] 中调用一次即可，无需在各个 Activity 中手动注册。
     * 内部通过 [Application.registerActivityLifecycleCallbacks] 自动监听所有 Activity 的生命周期。
     *
     * @param application 全局 Application 上下文
     */
    fun init(application: Application) {
        application.registerActivityLifecycleCallbacks(lifecycleCallbacks)
        Log.d(TAG, "ActivityStackManager initialized.")
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 生命周期回调（自动管理入栈 / 出栈 / Resumed 状态 + 对外广播）
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 全局 Activity 生命周期监听器，由系统自动分发。
     *
     * 每个回调内部遵循统一顺序：
     * 1. 先维护内部状态（push/pop 栈，管理 resumed 列表）
     * 2. 再广播给外部监听器（dispatchXxx）
     *
     * 这个顺序很重要：如果外部监听器在回调里调用 [topActivity] / [findActivity] 等 API，
     * 拿到的必须是"本次事件发生后"的最新状态，而不是旧状态。
     *
     * ### onActivityDestroyed 中的顺序
     * 先广播 destroyed（此时 activity 仍在栈中，监听器如果需要判断"即将销毁的 Activity
     * 是否是栈顶"之类的信息，状态还是完整的），再执行 popActivity 把它从栈中移除。
     */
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

        // onActivitySaveInstanceState 与生命周期节点无关，不纳入监听器分发范围
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

        override fun onActivityDestroyed(activity: Activity) {
            dispatchDestroyed(activity)
            popActivity(activity)
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 入栈 / 出栈 / Resumed 状态管理（私有，仅由生命周期回调调用）
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 将 Activity 压入栈顶。
     *
     * 入栈前先清理已被 GC 回收的弱引用，保持队列整洁。
     * `@Synchronized` 保证多线程环境下入栈操作的原子性。
     */
    @Synchronized
    private fun pushActivity(activity: Activity) {
        cleanDeadReferences()
        activityStack.addLast(WeakReference(activity))
        Log.d(TAG, "push → ${activity.javaClass.simpleName}  stackSize=${activityStack.size}")
    }

    /**
     * 将指定 Activity 从栈中移除。
     *
     * 遍历过程中同时清理已被 GC 回收的空弱引用（`get() == null`）。
     * 使用 `===` 引用相等（对应 Java 的 `==`）判断是否是同一个对象，
     * 而非 `==` 结构相等（调用 `equals`）。
     *
     * @param activity 要移除的 Activity 实例
     */
    @Synchronized
    private fun popActivity(activity: Activity) {
        val iterator = activityStack.iterator()
        while (iterator.hasNext()) {
            val a = iterator.next().get()
            if (a == null || a === activity) {
                iterator.remove()
            }
        }
        Log.d(TAG, "pop ← ${activity.javaClass.simpleName}  stackSize=${activityStack.size}")
    }

    /**
     * 清理队列中已被 GC 回收的弱引用。
     *
     * 仅在 [pushActivity] 内部调用，调用方已持有锁，此处无需再加锁。
     */
    private fun cleanDeadReferences() {
        val iterator = activityStack.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().get() == null) iterator.remove()
        }
    }

    /**
     * 将 Activity 加入 Resumed 状态列表。
     *
     * 在 onActivityResumed 时调用。分屏模式下同一个时刻可能有两个 Activity 处于 Resumed 状态，
     * 因此使用列表而非单一变量。
     */
    private fun addResumed(activity: Activity) {
        resumedActivities.add(WeakReference(activity))
    }

    /**
     * 将 Activity 从 Resumed 状态列表移除。
     *
     * 在 onActivityPaused 时调用。同时清理已被 GC 回收的弱引用。
     * 使用 `===` 引用相等判断，避免 equals 误匹配。
     */
    private fun removeResumed(activity: Activity) {
        resumedActivities.removeAll { ref -> ref.get() === activity || ref.get() == null }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 监听器注册 / 反注册
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 注册一个全局监听器，对所有 Activity 的生命周期事件都生效。
     *
     * ```kotlin
     * val listener = object : ActivityLifecycleListener {
     *     override fun onResumed(activity: Activity) {
     *         Log.d("TAG", "${activity.javaClass.simpleName} resumed")
     *     }
     * }
     * ActivityStackManager.addListener(listener)
     * ```
     *
     * **内存安全**：[listenerEntries] 强引用持有监听器，调用方必须在合适时机
     * 调用 [removeListener] 反注册。推荐使用 [addListenerWithLifecycle] 绑定
     * Activity 生命周期自动解除，避免遗忘导致泄漏。
     *
     * @param listener 要注册的监听器实例
     */
    fun addListener(listener: ActivityLifecycleListener) {
        listenerEntries.add(ListenerEntry(listener, targetClass = null))
    }

    /**
     * lambda 重载版 [addListener]，允许直接传 lambda 而无需手动实现接口。
     *
     * 未传入的参数保持空操作（`?.invoke` 短路），语义上等价于手动 override 时只重写关心的方法。
     * 返回创建的 listener 对象，供后续调用 [removeListener] 反注册使用。
     *
     * ```kotlin
     * val listener = ActivityStackManager.addListener(
     *     onResumed = { activity, _ -> Log.d("TAG", "${activity.simpleName} resumed") }
     * )
     * // 需要时反注册
     * ActivityStackManager.removeListener(listener)
     * ```
     *
     * @return 创建的 [ActivityLifecycleListener] 实例，用于后续 [removeListener]
     */
    fun addListener(
        onPreCreate: ((Activity, Bundle?) -> Unit)? = null,
        onCreated: ((Activity, Bundle?) -> Unit)? = null,
        onStarted: ((Activity) -> Unit)? = null,
        onResumed: ((Activity) -> Unit)? = null,
        onPaused: ((Activity) -> Unit)? = null,
        onStopped: ((Activity) -> Unit)? = null,
        onDestroyed: ((Activity) -> Unit)? = null
    ): ActivityLifecycleListener {
        val listener = object : ActivityLifecycleListener {
            override fun onPreCreate(activity: Activity, savedInstanceState: Bundle?) {
                onPreCreate?.invoke(activity,savedInstanceState)
            }
            override fun onCreated(activity: Activity, savedInstanceState: Bundle?) {
                onCreated?.invoke(activity, savedInstanceState)
            }
            override fun onStarted(activity: Activity) { onStarted?.invoke(activity) }
            override fun onResumed(activity: Activity) { onResumed?.invoke(activity) }
            override fun onPaused(activity: Activity) { onPaused?.invoke(activity) }
            override fun onStopped(activity: Activity) { onStopped?.invoke(activity) }
            override fun onDestroyed(activity: Activity) { onDestroyed?.invoke(activity) }
        }
        addListener(listener)
        return listener
    }

    /**
     * 注册一个按类型过滤的监听器，只关心类型为 [T] 的 Activity。
     *
     * 分发时使用 `T::class.isInstance(activity)` 过滤，调用方无需在回调里自行判断 `if (activity is XXX)`。
     *
     * ```kotlin
     * ActivityStackManager.addListenerFor<LoginActivity>(object : ActivityLifecycleListener {
     *     override fun onCreated(activity: Activity, savedInstanceState: Bundle?) {
     *         // 只有 LoginActivity 触发 onCreate 时才会回调到这里
     *     }
     * })
     * ```
     *
     * 使用 `inline + reified` 是因为泛型类型在运行时会被擦除（Type Erasure），
     * 只有 inline 展开时借助 reified 才能拿到 `T::class.java`。
     *
     * @param T 目标 Activity 类型
     * @param listener 监听器实例
     */
    inline fun <reified T : Activity> addListenerFor(listener: ActivityLifecycleListener) {
        addListenerForInternal(T::class.java, listener)
    }

    /**
     * [addListenerFor] 的实际执行体（非 inline，供 inline 函数委托调用）。
     *
     * 接收 `Class<T>` 而非 reified 泛型，因为普通函数无法使用 reified。
     * 可见性为 `@PublishedApi internal`：对普通调用者不可见，inline 函数展开后可以合法调用。
     */
    @PublishedApi
    internal fun <T : Activity> addListenerForInternal(clazz: Class<T>, listener: ActivityLifecycleListener) {
        listenerEntries.add(ListenerEntry(listener, targetClass = clazz))
    }

    /**
     * 注册监听器并绑定到指定 Activity 的生命周期，owner 销毁时自动移除。
     *
     * 解决手动调用 [removeListener] 容易遗忘导致内存泄漏的问题。
     * 内部通过注册一个一次性的 cleaner 监听器，在 owner 的 onDestroy 回调中自动
     * 移除业务监听器和 cleaner 自身。
     *
     * ```kotlin
     * // 在 Activity.onCreate 中注册，无需关心反注册
     * ActivityStackManager.addListenerWithLifecycle(this,
     *     onResumed = { activity, _ ->
     *         if (activity is LoginActivity) finish()
     *     }
     * )
     * ```
     *
     * @param owner 监听器的生命周期持有者（通常是注册监听器的 Activity 本身）
     * @return 创建的 [ActivityLifecycleListener] 实例（通常不需要保存，已自动管理生命周期）
     */
    fun addListenerWithLifecycle(
        owner: Activity,
        onPreCreate: ((Activity, Bundle?) -> Unit)? = null,
        onCreated: ((Activity, Bundle?) -> Unit)? = null,
        onStarted: ((Activity) -> Unit)? = null,
        onResumed: ((Activity) -> Unit)? = null,
        onPaused: ((Activity) -> Unit)? = null,
        onStopped: ((Activity) -> Unit)? = null,
        onDestroyed: ((Activity) -> Unit)? = null
    ): ActivityLifecycleListener {
        val listener = addListener(onPreCreate, onCreated, onStarted, onResumed, onPaused, onStopped, onDestroyed)
        // 注册一个一次性 cleaner 监听器，在 owner 销毁时自动移除业务监听器和自身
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
     * 按类型过滤 + 生命周期绑定版本的 [addListenerFor]。
     *
     * 结合了 [addListenerFor] 的类型过滤和 [addListenerWithLifecycle] 的自动解除绑定。
     *
     * ```kotlin
     * // 只监听 LoginActivity 的生命周期，且随当前 Activity 自动解除
     * ActivityStackManager.addListenerForWithLifecycle<LoginActivity>(this,
     *     object : ActivityLifecycleListener {
     *         override fun onResumed(activity: Activity) {
     *             // 只有 LoginActivity onResume 时触发
     *         }
     *     }
     * )
     * ```
     *
     * @param T 目标 Activity 类型
     * @param owner 监听器的生命周期持有者
     * @param listener 监听器实例
     */
    inline fun <reified T : Activity> addListenerForWithLifecycle(
        owner: Activity,
        listener: ActivityLifecycleListener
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
     * 反注册一个监听器（无论它当初是通过 [addListener] 还是 [addListenerFor] 注册的）。
     *
     * 使用 `===` 引用相等匹配而非 `data class` 的 `equals`，是因为 `ListenerEntry.equals`
     * 会比较所有字段（包括 `targetClass`），而我们只需要按监听器对象本身精确匹配。
     *
     * @param listener 要移除的监听器实例
     */
    fun removeListener(listener: ActivityLifecycleListener) {
        listenerEntries.removeAll { it.listener === listener }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 监听器分发（私有，仅由 lifecycleCallbacks 调用）
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 通用分发函数：遍历所有监听器条目，对匹配的监听器执行回调。
     *
     * 过滤规则：`targetClass == null`（全局监听器）总是命中；
     * `targetClass != null` 时使用 `isInstance` 按类型过滤。
     *
     * 使用 `inline` 修饰避免 lambda 分配开销，因为生命周期回调（尤其是
     * onStarted/onResumed/onPaused/onStopped）触发频率很高。
     *
     * @param activity 触发事件的 Activity
     * @param block 要执行的回调动作
     */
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
    // 计算属性 —— Activity 状态查询
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 栈顶 Activity（最后调用 onCreate 的 Activity）。
     *
     * **注意：** 这不等同于当前前台可见的 Activity。在以下场景中两者可能不同：
     * - `launchMode="singleTask"` 导致已有 Activity 收到 onNewIntent 而非 onCreate
     * - 分屏模式下，两个 Activity 同时处于 RESUMED 状态
     * - Activity 重建（如旋转屏幕），系统可能不按预期顺序触发 onCreate
     *
     * 如需获取当前前台可见的 Activity，请使用 [currentActivity]。
     *
     * Kotlin **计算属性**：每次访问都执行 `get()` 函数体。
     * `@get:Synchronized` 表示对该属性的 getter 加同步锁。
     */
    @get:Synchronized
    val topActivity: Activity?
        get() = activityStack.peekLast()?.get()

    /**
     * 当前前台 Activity（最后一个 onResume 的 Activity）。
     *
     * 通过跟踪 onActivityResumed / onActivityPaused 状态变化实现，
     * 比 [topActivity] 更准确地反映"当前用户正在交互的页面"。
     *
     * 普通场景下等于 [topActivity]。
     * 分屏模式下可能有两个同时 resumed 的 Activity，此时返回最后触发 onResume 的那个。
     * 如果需要获取所有前台 Activity，请使用 [resumedActivitiesList]。
     */
    @get:Synchronized
    val currentActivity: Activity?
        get() {
            cleanResumedDeadReferences()
            return resumedActivities.lastOrNull()?.get()
        }

    /**
     * 所有当前处于 RESUMED 状态的 Activity 列表（快照）。
     *
     * 分屏 / 小窗模式下，Android 7.0+（API 24）允许同时存在两个 RESUMED Activity。
     * 例如用户在分屏模式下，上半屏显示列表页、下半屏显示详情页，两者都是 RESUMED。
     *
     * 返回的列表是当前时刻的快照，不会随后续生命周期变化。列表中的元素按 onResume
     * 触发顺序排列。
     */
    @get:Synchronized
    val resumedActivitiesList: List<Activity>
        get() {
            cleanResumedDeadReferences()
            return resumedActivities.mapNotNull { it.get() }
        }

    /**
     * 判断是否有 Activity 处于前台可见状态。
     *
     * 当所有 Activity 都处于后台（stopped / paused）时返回 false。
     * 常用于判断应用是否在前台，决定是否发送通知、执行后台任务等。
     */
    @get:Synchronized
    val hasResumedActivity: Boolean
        get() {
            cleanResumedDeadReferences()
            return resumedActivities.isNotEmpty()
        }

    /**
     * 当前存活的 Activity 数量（已过滤被 GC 回收的引用）。
     *
     * 每次访问遍历整个栈计算有效数量，适合低频调用场景（如调试日志）。
     * 如果需要高频调用，建议维护一个计数器在 push 时 +1、pop 时 -1。
     */
    @get:Synchronized
    val activityCount: Int
        get() = activityStack.count { it.get() != null }

    /** 当前栈是否为空（没有存活的 Activity）。 */
    @get:Synchronized
    val isStackEmpty: Boolean
        get() = activityCount == 0

    /**
     * 清理 [resumedActivities] 中已被 GC 回收的弱引用。
     *
     * 在 [currentActivity]、[resumedActivitiesList]、[hasResumedActivity] 的 getter 中
     * 调用，确保返回结果不包含已失效的引用。
     */
    private fun cleanResumedDeadReferences() {
        resumedActivities.removeAll { it.get() == null }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 查找 & 判断
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 查找栈中第一个匹配类型 [T] 的 Activity（从栈顶向栈底搜索）。
     *
     * 返回 null 表示栈中不存在该类型的 Activity。
     * `inline + reified` 让泛型类型信息在运行时可用，避免手动传 Class 参数。
     *
     * ```kotlin
     * val login = ActivityStackManager.findActivity<LoginActivity>()
     * ```
     *
     * @param T 要查找的 Activity 类型
     * @return 匹配的 Activity 实例，未找到返回 null
     */
    inline fun <reified T : Activity> findActivity(): T? =
        findActivityInternal(T::class.java)

    /**
     * [findActivity] 的实际执行体（非 inline，可加 @Synchronized）。
     *
     * 接收 `Class<T>` 而非 reified 泛型，因为普通函数无法使用 reified。
     * 可见性为 `@PublishedApi internal`：对普通调用者不可见，inline 函数展开后可合法调用。
     *
     * 使用 `descendingIterator` 从栈顶开始搜索，优先返回最近创建的 Activity。
     * 使用 `isInstance`（等价于 Java 的 `instanceof`）进行类型匹配。
     */
    @Suppress("UNCHECKED_CAST")
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> findActivityInternal(clazz: Class<T>): T? {
        val iterator = activityStack.descendingIterator()
        while (iterator.hasNext()) {
            val a = iterator.next().get()
            if (a != null && clazz.isInstance(a)) return a as T
        }
        return null
    }

    /**
     * 查找栈中所有匹配类型 [T] 的 Activity。
     *
     * 在 singleTask / singleInstance 等场景下，同一类型 Activity 可能存在多个实例。
     * 返回列表按栈底到栈顶顺序排列（创建顺序）。
     *
     * @param T 要查找的 Activity 类型
     * @return 所有匹配的 Activity 实例列表，未找到返回空列表
     */
    inline fun <reified T : Activity> findAllActivities(): List<T> =
        findAllActivitiesInternal(T::class.java)

    @Suppress("UNCHECKED_CAST")
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> findAllActivitiesInternal(clazz: Class<T>): List<T> {
        return activityStack.mapNotNull { ref ->
            val a = ref.get()
            if (a != null && clazz.isInstance(a)) a as T else null
        }
    }

    /**
     * 判断栈中是否存在指定类型的 Activity。
     *
     * 内部委托给 [findActivityInternal]，通过 `!= null` 判断存在性。
     *
     * ```kotlin
     * if (ActivityStackManager.containsActivity<LoginActivity>()) {
     *     // LoginActivity 存在于栈中
     * }
     * ```
     *
     * @param T 要判断的 Activity 类型
     * @return true 表示栈中存在该类型的 Activity
     */
    inline fun <reified T : Activity> containsActivity(): Boolean =
        findActivityInternal(T::class.java) != null

    // ─────────────────────────────────────────────────────────────────────────
    // 关闭操作
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 关闭栈中所有指定类型的 Activity。
     *
     * 先收集所有匹配的 Activity 实例，再统一调用 finish()。
     * 分两步是为了避免在遍历过程中因 finish() 触发的异步 onDestroy 改变栈结构。
     *
     * 适用场景："退出登录后关闭所有个人中心页"等。
     *
     * ```kotlin
     * ActivityStackManager.finishActivity<ProfileActivity>()
     * ```
     *
     * @param T 要关闭的 Activity 类型
     */
    inline fun <reified T : Activity> finishActivity() = finishActivityInternal(T::class.java)

    /**
     * [finishActivity] 的实际执行体（加锁，非 inline）。
     *
     * 使用 [mapNotNull] 先收集目标列表（快照），再统一 finish。
     * finish() 是异步操作，实际的 onDestroy 在后续才会触发。
     */
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> finishActivityInternal(clazz: Class<T>) {
        val toFinish = activityStack.mapNotNull { ref ->
            val a = ref.get()
            if (a != null && clazz.isInstance(a)) a else null
        }
        toFinish.forEach { it.finish() }
        if (toFinish.isNotEmpty()) Log.d(TAG, "finished → ${clazz.simpleName} x${toFinish.size}")
    }

    /**
     * 关闭除指定类型之外的所有 Activity。
     *
     * 典型场景：登录成功后，关闭所有中间页，只保留主页。
     * ```kotlin
     * ActivityStackManager.finishAllExcept<MainActivity>()
     * ```
     *
     * @param T 要保留的 Activity 类型（其余全部关闭）
     */
    inline fun <reified T : Activity> finishAllExcept() = finishAllExceptInternal(T::class.java)

    /**
     * [finishAllExcept] 的实际执行体（加锁，非 inline）。
     *
     * 与 [finishActivityInternal] 相同的策略：先收集再统一 finish。
     * `!clazz.isInstance(a)` 表示"不是目标类型时才 finish"。
     */
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> finishAllExceptInternal(clazz: Class<T>) {
        val toFinish = activityStack.mapNotNull { ref ->
            val a = ref.get()
            if (a != null && !clazz.isInstance(a)) a else null
        }
        toFinish.forEach { it.finish() }
        Log.d(TAG, "finishAllExcept → kept ${clazz.simpleName}, finishing ${toFinish.size} others")
    }

    /**
     * 关闭栈中所有 Activity。通常在"退出应用"时调用。
     *
     * **栈清理策略**：本方法只负责调用 finish()，不主动清空栈（不调用 clear()）。
     * 每个 Activity 完成销毁后，系统会回调 onActivityDestroyed → [popActivity] 统一负责移除，
     * 保证栈状态与系统实际生命周期一致。
     *
     * 如果 finish 后立即 clear 栈，会导致 onDestroy 回调时找不到对应条目，栈状态语义不完整。
     */
    @Synchronized
    fun finishAll() {
        val toFinish = activityStack.mapNotNull { ref ->
            ref.get()?.takeIf { !it.isFinishing }
        }
        toFinish.forEach { it.finish() }
        Log.d(TAG, "finishAll → finishing ${toFinish.size} activities.")
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 调试工具
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 获取当前所有存活 Activity 的类名快照（从栈底到栈顶排列）。
     *
     * `mapNotNull`：映射集合元素，自动过滤掉 lambda 返回 null 的项（即已被 GC 回收的引用）。
     * 返回的是快照，不受后续栈变化影响。
     */
    @Synchronized
    fun getStackSnapshot(): List<String> =
        activityStack.mapNotNull { it.get()?.javaClass?.simpleName }

    /**
     * 将当前 Activity 栈和 Resumed 状态打印到 Logcat（便于调试）。
     *
     * 输出示例：
     * ```
     * D/ActivityStackManager: ── Activity Stack (top → bottom) ──
     * D/ActivityStackManager:   [TOP] DetailActivity
     * D/ActivityStackManager:         ListActivity
     * D/ActivityStackManager:   [BTM] MainActivity
     * D/ActivityStackManager: ── Resumed Activities ──
     * D/ActivityStackManager:   [RESUMED] DetailActivity
     * ```
     *
     * 分屏模式下 Resumed Activities 区域可能显示两个条目。
     *
     * `snapshot.indices.reversed()`：从最大索引（栈顶）到 0（栈底）倒序遍历。
     * `when` 表达式：Kotlin 的模式匹配，替代 Java 的 switch/if-else 链。
     */
    @Synchronized
    fun printStack() {
        Log.d(TAG, "── Activity Stack (top → bottom) ──")
        val snapshot = getStackSnapshot()
        if (snapshot.isEmpty()) {
            Log.d(TAG, "  (empty)")
        } else {
            for (i in snapshot.indices.reversed()) {
                val prefix = when (i) {
                    snapshot.lastIndex -> "[TOP] "
                    0 -> "[BTM] "
                    else -> "      "
                }
                Log.d(TAG, "  $prefix${snapshot[i]}")
            }
        }
        // 打印 Resumed 状态（分屏模式下可能有多个）
        val resumed = resumedActivitiesList
        if (resumed.isNotEmpty()) {
            Log.d(TAG, "── Resumed Activities ──")
            resumed.forEach { Log.d(TAG, "  [RESUMED] ${it.javaClass.simpleName}") }
        }
    }

    /**
     * 重建栈中所有存活的 Activity（保持栈顺序不变）。
     *
     * 常用于全局换肤、切换语言、动态改变系统字体缩放等需要让所有页面重新走一遍
     * onCreate 的场景。与 [finishAll] 不同，这里触发系统重建（[Activity.recreate]），
     * 栈结构和入栈顺序保持不变。
     *
     * **注意**：一次性 recreate 多个 Activity 会让它们在短时间内同时经历完整的生命周期
     * （onPause → onStop → onDestroy → onCreate → onStart → onResume），如果某些页面有
     * 网络请求、Fragment、WebView、播放器等状态，可能产生明显的开销。
     * 建议仅在换肤、语言切换等全局配置变更场景下使用。
     */
    @Synchronized
    fun recreateAll() {
        activityStack.forEach { ref ->
            ref.get()?.takeIf { !it.isFinishing }?.recreate()
        }
        Log.d(TAG, "recreateAll → all activities recreated.")
    }

    /**
     * 仅重建当前栈顶（最后创建）的 Activity。
     *
     * 与 [recreateAll] 不同，只影响栈顶一个页面，其余页面不受影响。
     * 适合单个页面需要响应配置变更的场景。
     */
    fun recreateTop() {
        topActivity?.takeIf { !it.isFinishing }?.recreate()
    }
}
