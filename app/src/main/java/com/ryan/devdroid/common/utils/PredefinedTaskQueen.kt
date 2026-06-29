package com.ryan.devdroid.common.utils

import android.util.Log

class PredefinedTaskQueen {

    companion object {
        private const val TAG = "TAG"
    }

    private val tasks: MutableList<Task> = mutableListOf()
    private var index = -1

    val isCompleted: Boolean
        get() = index >= tasks.size

    val isRunning: Boolean
        get() = index in 0 until tasks.size

    fun append(task: Task) {
        tasks.forEach {
            if (it.name == task.name) {
                throw IllegalArgumentException("The task name cannot be duplicated")
            }
        }
        tasks.add(task)
    }

    fun get(name: String): Task {
        return tasks.find {
            it.name == name
        } ?: throw NullPointerException("The task is not added")
    }

    fun start() {
        index = 0
        executeCurrTask()
    }

    private fun next() {
        index++
        logProgress()
        executeCurrTask()
    }

    private fun currTask(): Task? {
        if (index !in 0 until tasks.size) return null
        return tasks[index]
    }

    private fun executeCurrTask() {
        currTask()?.let { task -> execute(task) }
    }

    private fun execute(task: Task) {
        if (task.isCompleted) {
            Log.d(TAG, "任务 [${task.name}] 已提前完成，跳过，执行下一个")
            next()
        } else {
            task.onCompleted = {
                Log.d(TAG, "任务 [${task.name}] 完成，执行下一个")
                next()
            }
            task.execute()
        }
    }

    private fun logProgress() {
        val completed = index
        val total = tasks.size
        Log.d(TAG, "队列进度: $completed / $total，isCompleted=$isCompleted")
    }

    class Task(internal val name: String) : Completion {
        private var runnable: ((Completion) -> Unit)? = null
        internal var onCompleted: (() -> Unit)? = null

        var isRunning = false
            private set
        var isCompleted = false
            private set

        val isRunnable: Boolean
            get() = runnable != null

        internal fun execute() {
            isRunning = true
            if (runnable != null) {
                Log.d(TAG, "任务 [$name] 开始执行，等待完成...")
                runnable?.invoke(this)
            }
            // runnable 为 null 时说明还未设置，等 runnable() 被调用时再打印
        }

        fun runnable(runnable: ((Completion) -> Unit)) {
            this.runnable = runnable
            if (isRunning) {
                Log.d(TAG, "任务 [$name] 开始执行，等待完成...")
                runnable.invoke(this)
            }
        }

        override fun complete() {
            if (!isCompleted) {
                isCompleted = true
                onCompleted?.invoke()
            }
        }

        companion object {
            private const val TAG = "TAG"
        }
    }

    interface Completion {
        fun complete()
    }
}