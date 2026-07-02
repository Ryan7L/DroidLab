package com.ryan.devdroid.common.utils


import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.util.Log
import com.ryan.devdroid.common.utils.ActivityStackManager.activityStack
import com.ryan.devdroid.common.utils.ActivityStackManager.backToActivity
import com.ryan.devdroid.common.utils.ActivityStackManager.backToActivityInternal
import com.ryan.devdroid.common.utils.ActivityStackManager.findActivity
import com.ryan.devdroid.common.utils.ActivityStackManager.findActivityInternal
import com.ryan.devdroid.common.utils.ActivityStackManager.finishActivity
import com.ryan.devdroid.common.utils.ActivityStackManager.finishActivityInternal
import com.ryan.devdroid.common.utils.ActivityStackManager.finishAll
import com.ryan.devdroid.common.utils.ActivityStackManager.finishAllExcept
import com.ryan.devdroid.common.utils.ActivityStackManager.init
import com.ryan.devdroid.common.utils.ActivityStackManager.pushActivity
import java.lang.ref.WeakReference
import java.util.ArrayDeque

/**
 * Activity 堆栈管理类（Kotlin 单例 —— object 关键字）
 *
 * ### 职责
 * - 统一管理应用内所有 Activity 的生命周期
 * - 提供安全的 Activity 查找、关闭、跳转等操作
 * - 避免内存泄漏（使用 [WeakReference] 持有 Activity）
 *
 * ### 使用方式
 * ```kotlin
 * // 在 Application#onCreate() 中初始化一次即可
 * ActivityStackManager.init(this)
 *
 * // 在任意位置获取当前栈顶 Activity
 * val top = ActivityStackManager.topActivity
 * ```
 *
 * ### 注意
 * - 依赖 [Application.ActivityLifecycleCallbacks]，只需在 Application 中调用一次 [init]，
 *   无需在各个 Activity 中手动注册。
 * - 所有对 Activity 的持有均为弱引用，GC 可以正常回收已销毁的 Activity。
 *
 * ### inline 函数的两个编译器限制（及本文件的解决方案）
 *
 * **限制一：`inline` 函数无法访问 `private` 成员**
 * inline 函数在编译时会被"展开（内联）"到每一个调用处，
 * 调用处的代码文件无法访问本文件的 `private` 符号，
 * 因此编译器报错：`Public-API inline function cannot access non-public-API property`。
 *
 * 解决方案：将 [activityStack] 改为 `@PublishedApi internal`。
 * - `internal`：模块内可见（不暴露给外部模块）
 * - `@PublishedApi`：允许 `public inline` 函数访问该 `internal` 成员
 * - 效果：对普通调用者完全不可见，仅 inline 展开时编译器可见
 *
 * **限制二：`@Synchronized` 对 `inline` 函数无效**
 * `@Synchronized` 的本质是在 `this`（对象实例）上加 `synchronized` 锁。
 * 而 inline 函数在展开后不再以方法形式存在，也就没有可以加锁的方法入口，
 * 因此注解无效，编译器警告：`'@Synchronized' annotation has no effect on inline functions`。
 *
 * 解决方案：将真正需要同步的逻辑抽取到非 inline 的 `internal` 函数中，
 * inline 函数只负责泛型类型的转换与委托，同步由内部函数承担。
 * 本文件将此类函数统一命名为 `xxxInternal`，加 `@Synchronized` 保证线程安全。
 */
object ActivityStackManager {
    
    // ─────────────────────────────────────────────────────────────────────────
    // 常量
    // ─────────────────────────────────────────────────────────────────────────
    
    const val TAG = "ActivityStackManager"
    
    // ─────────────────────────────────────────────────────────────────────────
    // 核心数据结构
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * Activity 弱引用双端队列（充当栈使用）。
     *
     * **为什么是 `@PublishedApi internal` 而非 `private`？**
     *
     * `inline` 函数在编译期被展开到调用处，调用处无法访问 `private` 成员。
     * `@PublishedApi` + `internal` 是 Kotlin 官方推荐的折中方案：
     * - 对同模块内的普通代码：`internal` 使其不可见（IDE 不提示、外部模块无法访问）
     * - 对 `public inline` 函数展开后的字节码：`@PublishedApi` 使编译器允许访问
     *
     * 队列尾部（[ArrayDeque.peekLast]）= 栈顶 = 当前前台 Activity。
     */
    @PublishedApi
    internal val activityStack: ArrayDeque<WeakReference<Activity>> = ArrayDeque()
    
    // ─────────────────────────────────────────────────────────────────────────
    // 初始化
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 在 [Application.onCreate] 中调用，注册全局 Activity 生命周期回调。
     *
     * @param application 全局 Application 上下文
     */
    fun init(application: Application) {
        application.registerActivityLifecycleCallbacks(lifecycleCallbacks)
        Log.d(TAG, "ActivityStackManager initialized.")
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 生命周期回调（自动管理入栈 / 出栈）
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 全局 Activity 生命周期监听器。
     * Kotlin 用 `object : 接口 { }` 创建匿名对象，对应 Java 的匿名内部类。
     */
    private val lifecycleCallbacks = object : Application.ActivityLifecycleCallbacks {
        
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            pushActivity(activity)
        }
        
        // ActivityLifecycleCallbacks 是 Java 接口，无默认实现，必须显式 override。
        // `= Unit` 是 Kotlin 的单表达式函数写法，表示函数体为空操作。
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        
        override fun onActivityDestroyed(activity: Activity) {
            popActivity(activity)
        }
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 入栈 / 出栈（私有，仅由生命周期回调调用）
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 将 Activity 压入栈顶。
     * `@Synchronized` 在普通（非 inline）函数上有效，保证多线程原子性。
     */
    @Synchronized
    private fun pushActivity(activity: Activity) {
        cleanDeadReferences()
        activityStack.addLast(WeakReference(activity))
        Log.d(TAG, "push → ${activity.javaClass.simpleName}  stackSize=${activityStack.size}")
    }
    
    /**
     * 将指定 Activity 从栈中移除。
     * 同时顺便清除其他已被 GC 回收的空弱引用。
     *
     * Kotlin 中 `===` 是**引用相等**（对应 Java 的 `==`），
     * `==` 是**结构相等**（调用 `equals`）。
     * 这里需要判断是否是同一个对象，所以用 `===`。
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
     * 调用方 [pushActivity] 已持有锁，此处无需再加锁。
     */
    private fun cleanDeadReferences() {
        val iterator = activityStack.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().get() == null) iterator.remove()
        }
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 对外公开 API —— 计算属性
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 当前栈顶 Activity（前台可见的那个）。
     *
     * Kotlin **计算属性**：每次访问都执行 `get()` 函数体，等价于 Java 的 getter 方法。
     * `@get:Synchronized` 表示对该属性的 getter 加同步锁。
     */
    @get:Synchronized
    val topActivity: Activity?
        get() = activityStack.peekLast()?.get()
    
    /** 当前存活的 Activity 数量（已过滤被 GC 回收的引用）。 */
    @get:Synchronized
    val activityCount: Int
        get() = activityStack.count { it.get() != null }
    
    /** 当前栈是否为空（没有存活的 Activity）。 */
    @get:Synchronized
    val isStackEmpty: Boolean
        get() = activityCount == 0
    
    // ─────────────────────────────────────────────────────────────────────────
    // 对外公开 API —— 查找 & 判断
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 查找栈中第一个匹配类型 [T] 的 Activity（从栈顶向栈底搜索）。
     *
     * ### inline + reified 原理
     * 普通泛型在运行时会被擦除（Type Erasure），无法在运行时用 `is T` 判断类型。
     * `inline` 函数在编译时被展开到调用处，`reified` 让编译器在展开时把具体类型
     * 一并"烧录"进去，使得 `is T`、`T::class.java` 在运行时可以正常使用。
     *
     * ### 为什么不加 @Synchronized？
     * `@Synchronized` 对 `inline` 函数无效（编译器会警告）。
     * 真正的同步逻辑委托给 [findActivityInternal]，它是普通函数，`@Synchronized` 有效。
     *
     * ```kotlin
     * val login = ActivityStackManager.findActivity<LoginActivity>()
     * ```
     */
    inline fun <reified T : Activity> findActivity(): T? =
        // 将运行时类型信息传递给非 inline 的内部函数，由它完成实际的同步遍历
        findActivityInternal(T::class.java)
    
    /**
     * [findActivity] 的实际执行体（非 inline，可加 @Synchronized）。
     *
     * 接收 `Class<T>` 而非 reified 泛型，因为普通函数无法使用 reified。
     * 可见性为 `@PublishedApi internal`：
     * - 对普通调用者不可见（IDE 不提示）
     * - inline 函数展开后可以合法调用
     *
     * @param clazz 目标 Activity 的运行时 Class 对象（由 inline 层传入）
     */
    @Suppress("UNCHECKED_CAST")
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> findActivityInternal(clazz: Class<T>): T? {
        val iterator = activityStack.descendingIterator()
        while (iterator.hasNext()) {
            val a = iterator.next().get()
            // `isInstance` 等价于 Java 的 `instanceof`，但接受 Class 对象作为参数
            if (a != null && clazz.isInstance(a)) return a as T
        }
        return null
    }
    
    /**
     * 判断指定类型的 Activity 是否存在于栈中。
     *
     * 同样通过 inline + reified 获取类型，委托给 [findActivityInternal] 执行。
     *
     * ```kotlin
     * if (ActivityStackManager.containsActivity<LoginActivity>()) { ... }
     * ```
     */
    inline fun <reified T : Activity> containsActivity(): Boolean =
        findActivityInternal(T::class.java) != null
    
    // ─────────────────────────────────────────────────────────────────────────
    // 对外公开 API —— 关闭操作
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 关闭（finish）栈中所有指定类型的 Activity。
     *
     * 适用场景："退出登录后关闭所有个人中心页"等。
     * 同步逻辑委托给 [finishActivityInternal]。
     */
    inline fun <reified T : Activity> finishActivity() =
        finishActivityInternal(T::class.java)
    
    /** [finishActivity] 的实际执行体（加锁，非 inline）。 */
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> finishActivityInternal(clazz: Class<T>) {
        // `forEach` 是 Kotlin 集合扩展函数，对应 Java 的增强 for 循环
        activityStack.forEach { ref ->
            val a = ref.get()
            if (a != null && clazz.isInstance(a)) {
                a.finish()
                Log.d(TAG, "finished → ${clazz.simpleName}")
            }
        }
    }
    
    /**
     * 关闭除指定类型之外的所有 Activity。
     *
     * 典型场景：登录成功后，关闭所有中间页，只保留主页。
     * ```kotlin
     * ActivityStackManager.finishAllExcept<MainActivity>()
     * ```
     */
    inline fun <reified T : Activity> finishAllExcept() =
        finishAllExceptInternal(T::class.java)
    
    /** [finishAllExcept] 的实际执行体（加锁，非 inline）。 */
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> finishAllExceptInternal(clazz: Class<T>) {
        activityStack.forEach { ref ->
            val a = ref.get()
            // `!clazz.isInstance(a)`：不是目标类型时才 finish
            if (a != null && !clazz.isInstance(a)) a.finish()
        }
        Log.d(TAG, "finishAllExcept → kept ${clazz.simpleName}")
    }
    
    /**
     * 关闭栈中所有 Activity（含栈底）。通常在"退出应用"时调用。
     *
     * 从栈顶到栈底逐一 finish，保证关闭顺序与入栈顺序相反。
     * `takeIf` 是 Kotlin 的作用域函数：满足条件才返回自身，否则返回 null。
     */
    @Synchronized
    fun finishAll() {
        val iterator = activityStack.descendingIterator()
        while (iterator.hasNext()) {
            iterator.next().get()?.takeIf { !it.isFinishing }?.finish()
        }
        activityStack.clear()
        Log.d(TAG, "finishAll → all activities finished.")
    }
    
    /**
     * 关闭栈顶 Activity（等价于用户按下返回键）。
     * `?.` 安全调用：topActivity 为 null 时整条链路短路，不执行任何操作。
     */
    fun finishTopActivity() {
        topActivity?.takeIf { !it.isFinishing }?.finish()
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 对外公开 API —— 导航跳转
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 从当前栈顶回退到指定类型的 Activity，并关闭其上方的所有页面。
     *
     * - 目标**已在栈中**：从栈顶逐一 finish，直到目标成为新栈顶。
     * - 目标**不在栈中**：用 [Intent.FLAG_ACTIVITY_CLEAR_TOP] 启动新实例。
     *
     * 同步逻辑委托给 [backToActivityInternal]。
     *
     * ```kotlin
     * ActivityStackManager.backToActivity<MainActivity>()
     * ```
     */
    inline fun <reified T : Activity> backToActivity() =
        backToActivityInternal(T::class.java)
    
    /** [backToActivity] 的实际执行体（加锁，非 inline）。 */
    @PublishedApi
    @Synchronized
    internal fun <T : Activity> backToActivityInternal(clazz: Class<T>) {
        val top = topActivity ?: return  // `?:` Elvis 操作符：为 null 时执行右侧表达式
        val target = findActivityInternal(clazz)
        
        if (target != null) {
            // 目标已在栈中：从栈顶向下逐一 finish，遇到目标停止
            val iterator = activityStack.descendingIterator()
            while (iterator.hasNext()) {
                val a = iterator.next().get()
                if (a == null || a === target) break
                a.finish()
            }
            Log.d(TAG, "backTo → ${clazz.simpleName} (already in stack)")
        } else {
            // 目标不在栈中：启动新实例
            val intent = Intent(top, clazz).apply {
                // `apply` 作用域函数：在对象上执行配置代码块，返回对象本身
                // Kotlin 用 `or` 替代 Java 的 `|` 进行位运算，语义更清晰
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            top.startActivity(intent)
            Log.d(TAG, "backTo → ${clazz.simpleName} (new instance)")
        }
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 对外公开 API —— 调试工具
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 获取当前所有存活 Activity 的类名快照（从栈底到栈顶排列）。
     *
     * `mapNotNull`：映射集合元素，自动过滤掉 lambda 返回 null 的项，
     * 相当于 Java 的 `stream().map().filter(Objects::nonNull).collect()`，但更简洁。
     */
    @Synchronized
    fun getStackSnapshot(): List<String> =
        activityStack.mapNotNull { it.get()?.javaClass?.simpleName }
    
    /**
     * 将当前 Activity 栈打印到 Logcat（便于调试）。
     *
     * 输出示例：
     * ```
     * D/ActivityStackManager: ── Activity Stack (top → bottom) ──
     * D/ActivityStackManager:   [TOP] DetailActivity
     * D/ActivityStackManager:         ListActivity
     * D/ActivityStackManager:   [BTM] MainActivity
     * ```
     *
     * `snapshot.indices.reversed()`：从最大索引（栈顶）到 0（栈底）倒序遍历。
     * `when` 表达式：Kotlin 的模式匹配，替代 Java 的 switch/if-else 链。
     * 字符串模板 `"$var"` / `"${expr}"`：直接内嵌变量，替代 Java 的字符串拼接。
     */
    @Synchronized
    fun printStack() {
        Log.d(TAG, "── Activity Stack (top → bottom) ──")
        val snapshot = getStackSnapshot()
        if (snapshot.isEmpty()) {
            Log.d(TAG, "  (empty)")
            return
        }
        for (i in snapshot.indices.reversed()) {
            val prefix = when (i) {
                snapshot.lastIndex -> "[TOP] "
                0                 -> "[BTM] "
                else              -> "      "
            }
            Log.d(TAG, "  $prefix${snapshot[i]}")
        }
    }
    
    
    /**
     * 重建栈中所有存活的 Activity（保持栈顺序不变），常用于全局换肤、切换语言、
     * 动态改变系统字体缩放等需要让所有页面重新走一遍 onCreate 的场景。
     *
     * 与 [finishAll] 不同，这里不销毁 Activity 实例本身的生命周期归属，
     * 只是触发系统重建（[Activity.recreate]），栈结构和入栈顺序保持不变。
     */
    @Synchronized
    fun recreateAll() {
        activityStack.forEach { ref ->
            ref.get()?.takeIf { !it.isFinishing }?.recreate()
        }
        Log.d(TAG, "recreateAll → all activities recreated.")
    }
    /**
     * 仅重建当前栈顶（前台可见）的 Activity。
     */
    fun recreateTop() {
        topActivity?.takeIf { !it.isFinishing }?.recreate()
    }
}