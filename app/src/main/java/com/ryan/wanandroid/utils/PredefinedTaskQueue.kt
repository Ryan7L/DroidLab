package com.ryan.wanandroid.utils

import android.util.Log

/**
 * 预定义任务队列
 *
 * 按照任务添加的顺序依次执行，每个任务完成后自动触发下一个。
 * 支持任务在执行前已提前完成（[Task.isCompleted] 为 true）的情况，此时会自动跳过。
 * 支持任务的 [Task.action] 在 [Task.execute] 之后才被设置的延迟绑定场景。
 */
class PredefinedTaskQueue {

    companion object {
        private const val TAG = "PredefinedTaskQueue"
    }

    /** 按插入顺序保存的任务列表 */
    private val tasks: MutableList<Task> = mutableListOf()

    /**
     * 当前执行任务的下标，初始为 -1 表示队列尚未启动。
     * 当 [index] >= [tasks].size 时，说明所有任务已执行完毕。
     */
    private var index = -1

    /** 队列是否已全部执行完毕 */
    val isCompleted: Boolean
        get() = index >= tasks.size

    /** 队列是否正在执行中（已启动且尚未完成） */
    val isRunning: Boolean
        get() = isIndexInBounds()

    // ------------------------------------------------------------------ 公开 API

    /**
     * 追加一个任务到队列末尾。
     *
     * @param task 待追加的任务
     * @throws IllegalArgumentException 若已存在同名任务
     */
    fun append(task: Task) {
        val duplicate = tasks.any { it.name == task.name }
        if (duplicate) throw IllegalArgumentException("任务名称不允许重复：${task.name}")
        tasks.add(task)
    }

    /**
     * 按名称查找任务。
     *
     * @param name 任务名称
     * @return 对应的 [Task] 实例
     * @throws NullPointerException 若任务尚未通过 [append] 添加
     */
    fun get(name: String): Task {
        return tasks.find { it.name == name }
            ?: throw NullPointerException("未找到任务：$name，请先通过 append() 添加")
    }

    /**
     * 启动队列，从第一个任务开始依次执行。
     * 重复调用会重置队列并从头开始。
     */
    fun start() {
        index = 0
        logProgress()
        executeCurrentTask()
    }

    // ------------------------------------------------------------------ 私有实现

    /** 将下标推进到下一个任务并触发执行 */
    private fun moveToNext() {
        index++
        logProgress()
        executeCurrentTask()
    }

    /** 返回当前下标对应的任务，若下标越界则返回 null */
    private fun currentTask(): Task? {
        return if (isIndexInBounds()) tasks[index] else null
    }

    /** 执行当前任务（若当前下标有效） */
    private fun executeCurrentTask() {
        currentTask()?.let { execute(it) }
    }

    /**
     * 执行单个任务的核心逻辑：
     * - 若任务已提前完成，直接跳过并推进到下一个；
     * - 否则，注册完成回调后调用任务的 [Task.execute]。
     */
    private fun execute(task: Task) {
        if (task.isCompleted) {
            Log.d(TAG, "任务 [${task.name}] 已提前完成，跳过，执行下一个")
            moveToNext()
            return
        }

        task.onFinished = {
            Log.d(TAG, "任务 [${task.name}] 完成，执行下一个")
            moveToNext()
        }
        task.execute()
    }

    /** 当前 [index] 是否在 [tasks] 的有效范围内 */
    private fun isIndexInBounds(): Boolean = index in tasks.indices

    /** 打印当前队列进度日志 */
    private fun logProgress() {
        val completedCount = index
        val total = tasks.size
        Log.d(TAG, "队列进度：$completedCount / $total，isCompleted=$isCompleted")
    }

    // ================================================================== Task

    /**
     * 队列中的单个任务单元。
     *
     * ### 典型用法
     * ```kotlin
     * val task = Task("login")
     * task.runnable { completion ->
     *     doLogin { completion.complete() }
     * }
     * queue.append(task)
     * ```
     *
     * ### 延迟绑定
     * 允许先将 Task 加入队列并启动队列，再通过 [runnable] 设置执行体。
     * 队列会等待 [runnable] 被设置后立即执行，适用于初始化顺序不确定的场景。
     *
     * @param name 任务唯一标识，同一队列内不允许重复
     */
    class Task(internal val name: String) : Completion {

        companion object {
            private const val TAG = "PredefinedTaskQueue.Task"
        }

        /**
         * 任务的实际执行体。
         * 参数为 [Completion] 实例，执行完毕后须调用 [Completion.complete] 通知队列继续。
         */
        private var action: ((Completion) -> Unit)? = null

        /**
         * 由队列注入的完成回调，任务完成时触发以驱动队列推进。
         * 仅供队列内部使用。
         */
        internal var onFinished: (() -> Unit)? = null

        /** 任务是否正在执行中 */
        var isRunning = false
            private set

        /** 任务是否已完成（调用过 [complete]） */
        var isCompleted = false
            private set

        /** 任务是否已绑定执行体 */
        val isRunnable: Boolean
            get() = action != null

        // -------------------------------------------------------------- 内部调用

        /**
         * 由队列调用，启动任务执行。
         * - 若 [action] 已设置，立即调用；
         * - 若 [action] 尚未设置，标记为运行中并等待外部通过 [runnable] 延迟绑定。
         */
        internal fun execute() {
            isRunning = true
            if (action != null) {
                Log.d(TAG, "任务 [$name] 开始执行，等待完成...")
                action?.invoke(this)
            }
            // action 为 null 时表示延迟绑定场景，等 runnable() 被调用时再执行
        }

        // -------------------------------------------------------------- 公开 API

        /**
         * 设置任务的执行体。
         *
         * 若任务已被队列调度（[isRunning] 为 true）但 [action] 尚未设置，
         * 调用此方法会立即触发执行，支持延迟绑定场景。
         *
         * @param action 执行体，接收 [Completion] 参数，完成后须调用 [Completion.complete]
         */
        fun runnable(action: (Completion) -> Unit) {
            this.action = action
            if (isRunning) {
                Log.d(TAG, "任务 [$name] 延迟绑定完成，立即开始执行，等待完成...")
                action.invoke(this)
            }
        }

        /**
         * 标记任务完成，通知队列执行下一个任务。
         * 重复调用无效，仅首次调用生效。
         */
        override fun complete() {
            if (!isCompleted) {
                isCompleted = true
                onFinished?.invoke()
            }
        }
    }

    // ================================================================== Completion

    /**
     * 任务完成通知接口。
     * 执行体在异步操作结束后调用 [complete] 告知队列当前任务已完成。
     */
    interface Completion {
        fun complete()
    }
}