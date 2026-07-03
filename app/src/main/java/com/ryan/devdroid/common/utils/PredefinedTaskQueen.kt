package com.ryan.devdroid.common.utils

import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * 串行任务队列。
 *
 * 设计要点：
 * 1. 任务的结束只能通过 [Task.done] / [Task.skip] / [Task.failed] 三个显式方法触发，
 *    不再有语义含糊的 complete()，调用处必须明确表达"任务是怎么结束的"。
 * 2. 所有结束请求最终都收敛到 [resolve]，是队列内部唯一的推进入口，避免结束逻辑分散。
 * 3. 支持声明式级联（cascadeTo）：一个任务以 Skip/Failed 结束时，自动结束其声明的下游任务，
 *    减少"忘记手动 complete 下游"的遗漏。级联只在非 Done 结束时触发——如果任务本身正常做完
 *    只是业务上判断下游不需要执行，那属于业务分支决策，仍需调用方显式 skip 下游（详见
 *    MainActivity 中 updateSuccess 的用法和下方说明）。
 * 4. 看门狗（watchdog）：任务开始后若长时间未结束，只记录警告日志，不会强制跳过——因为这个
 *    队列里的很多任务都在等待用户与弹窗交互，等待几分钟是正常的，强制超时跳过反而是新 bug。
 * 5. release()：在 Activity/宿主销毁时调用，清空所有任务持有的闭包引用，切断对 Activity 的间接持有。
 * 6. 所有公开方法都断言主线程，队列不做任何跨线程同步，调用方必须保证在主线程操作。
 */
class PredefinedTaskQueen {
    
    companion object {
        private const val TAG = "TaskQueen"
        private const val DEFAULT_WATCHDOG_MS = 30_000L
    }
    
    /** 任务的三种终结结果，语义分别是：正常完成 / 本次不需要执行而跳过 / 执行失败 */
    sealed class Result {
        object Done : Result() {
            override fun toString() = "Done"
        }
        object Skip : Result() {
            override fun toString() = "Skip"
        }
        data class Failed(val reason: String? = null) : Result()
    }
    
    private val tasks: MutableList<Task> = mutableListOf()
    private val nameIndex: MutableMap<String, Task> = mutableMapOf()
    private var index = -1
    private var isReleased = false
        private set
    
    private val mainHandler = Handler(Looper.getMainLooper())
    private var watchdogRunnable: Runnable? = null
    private var watchdogMs = DEFAULT_WATCHDOG_MS
    
    internal val released: Boolean get() = isReleased
    
    val isCompleted: Boolean
        get() = index >= tasks.size
    
    val isRunning: Boolean
        get() = index in tasks.indices
    
    private fun assertMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "PredefinedTaskQueen 只能在主线程访问"
        }
    }
    
    /**
     * 注册一个任务。
     * @param cascadeTo 声明"若本任务以 Skip/Failed 结束，则自动结束"的下游任务名列表。
     */
    fun append(name: String, cascadeTo: List<String> = emptyList()): Task {
        assertMainThread()
        check(!isReleased) { "队列已 release，不能再注册任务" }
        check(index == -1) { "start() 之后不能再 append" }
        if (nameIndex.containsKey(name)) {
            throw IllegalArgumentException("The task name cannot be duplicated: $name")
        }
        val task = Task(this, name, cascadeTo)
        tasks.add(task)
        nameIndex[name] = task
        return task
    }
    
    fun get(name: String): Task {
        return nameIndex[name] ?: throw NoSuchElementException("The task is not added: $name")
    }
    
    /**
     * 启动队列。
     * @param watchdogMs 单个任务的看门狗时长，超时只打警告日志，不会强制结束任务；
     *                    传 0 可关闭看门狗。
     */
    fun start(watchdogMs: Long = DEFAULT_WATCHDOG_MS) {
        assertMainThread()
        check(!isReleased) { "队列已 release" }
        check(index == -1) { "start() 只能调用一次" }
        this.watchdogMs = watchdogMs
        tasks.forEach { task ->
            task.cascadeTo.forEach { cascadeName ->
                check(nameIndex.containsKey(cascadeName)) {
                    "任务 [${task.name}] 声明了级联到未注册的任务 [$cascadeName]"
                }
            }
        }
        index = 0
        executeCurrTask()
    }
    
    /** 队列内部唯一的"结束任务并推进"入口，Task 的 done/skip/failed 最终都会走到这里 */
    internal fun resolve(task: Task, result: Result) {
        assertMainThread()
        if (isReleased) return
        if (task.isCompleted) {
            Log.w(TAG, "任务 [${task.name}] 已完成，忽略重复的结束请求：$result")
            return
        }
        task.markCompleted(result)
        Log.d(TAG, "任务 [${task.name}] 结束，result=$result")
        
        // 级联：仅在非 Done 结束时，自动结束声明的下游任务
        if (result !is Result.Done) {
            task.cascadeTo.forEach { cascadeName ->
                val dep = nameIndex[cascadeName]
                if (dep != null && !dep.isCompleted) {
                    Log.d(TAG, "级联结束任务 [${dep.name}]（因 [${task.name}] 未成功完成）")
                    resolve(dep, Result.Skip)
                }
            }
        }
        
        if (task === currTask()) {
            cancelWatchdog()
            next()
        }
    }
    
    private fun next() {
        index++
        logProgress()
        executeCurrTask()
    }
    
    private fun currTask(): Task? {
        if (index !in tasks.indices) return null
        return tasks[index]
    }
    
    private fun executeCurrTask() {
        val task = currTask() ?: return
        execute(task)
    }
    
    private fun execute(task: Task) {
        if (task.isCompleted) {
            Log.d(TAG, "任务 [${task.name}] 在队列到达前已结束（result=${task.result}），跳过，执行下一个")
            next()
            return
        }
        scheduleWatchdog(task)
        task.execute()
    }
    
    private fun scheduleWatchdog(task: Task) {
        cancelWatchdog()
        if (watchdogMs <= 0) return
        val runnable = Runnable {
            Log.w(
                TAG,
                "任务 [${task.name}] 已运行超过 ${watchdogMs}ms 仍未结束。" +
                        "如果这是等待用户交互的弹窗，属正常现象；如果不是，请检查是否漏调用 done/skip/failed。"
            )
        }
        watchdogRunnable = runnable
        mainHandler.postDelayed(runnable, watchdogMs)
    }
    
    private fun cancelWatchdog() {
        watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        watchdogRunnable = null
    }
    
    private fun logProgress() {
        Log.d(TAG, "队列进度: $index / ${tasks.size}，isCompleted=$isCompleted")
    }
    
    /**
     * 释放队列：取消看门狗，清空所有任务持有的闭包引用（切断对 Activity/View 的间接持有），
     * 并阻止后续任何 resolve 生效。应在宿主（如 Activity）的 onDestroy 中调用。
     */
    fun release() {
        assertMainThread()
        if (isReleased) return
        isReleased = true
        cancelWatchdog()
        tasks.forEach { it.releaseBinder() }
        index = tasks.size
    }
    
    class Task internal constructor(
        private val queen: PredefinedTaskQueen,
        internal val name: String,
        internal val cascadeTo: List<String>
    ) {
        private var binder: ((Task) -> Unit)? = null
        
        var isRunning = false
            private set
        var isCompleted = false
            private set
        var result: Result? = null
            private set
        
        /** 是否已经有人绑定了执行体（原 isRunnable，改名以准确表达语义：这不是"能否执行"，而是"是否已被认领"） */
        val isClaimed: Boolean
            get() = binder != null
        
        internal fun execute() {
            isRunning = true
            val b = binder
            if (b != null) {
                Log.d(TAG, "任务 [$name] 开始执行，等待完成...")
                b.invoke(this)
            }
            // b == null 时静默等待，这是设计意图：任务先占位入队，
            // 之后由业务代码在合适的时机调用 bind() 补上执行体。
        }
        
        /**
         * 绑定执行体。如果队列已经推进到本任务（isRunning == true），会立即调用一次。
         *
         * 允许在 isRunning 为 true 时重复调用（例如：用户复制了新的链接，需要用新的弹窗
         * 重新绑定 sTaskCopiedLink 的执行体），此时会直接以新的绑定重新触发一次，
         * 这是 MainActivity 里 showCopiedLinkDialog / showWanPwdDialog 依赖的正常行为，
         * 因此这里不做阻断，只做日志提示，避免误伤合法用法。
         */
        fun bind(binder: (Task) -> Unit) {
            if (queen.released) return
            if (isClaimed && isRunning) {
                Log.d(TAG, "任务 [$name] 重新绑定执行体（多为同一任务的新一轮触发）")
            }
            this.binder = binder
            if (isRunning && !isCompleted) {
                Log.d(TAG, "任务 [$name] 开始执行，等待完成...")
                binder.invoke(this)
            }
        }
        
        /** 正常完成 */
        fun done() = queen.resolve(this, Result.Done)
        
        /** 本次判断不需要执行，跳过 */
        fun skip() = queen.resolve(this, Result.Skip)
        
        /** 执行失败 */
        fun failed(reason: String? = null) = queen.resolve(this, Result.Failed(reason))
        
        /** 若尚未被认领（没人调用过 bind），直接跳过；已认领则忽略，交由认领方自行结束 */
        fun completeIfUnclaimed() {
            if (!isClaimed && !isCompleted) queen.resolve(this, Result.Skip)
        }
        
        internal fun markCompleted(r: Result) {
            isCompleted = true
            result = r
        }
        
        internal fun releaseBinder() {
            binder = null
        }
        
        companion object {
            private const val TAG = "TaskQueen"
        }
    }
}