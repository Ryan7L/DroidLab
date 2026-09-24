package com.ryan.wanandroid.common.utils

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.TextView

/**
 * 文本输入管理类
 *
 * 核心功能：监听多个 EditText/TextView 的输入状态，
 * 当所有输入框均非空（且满足自定义条件）时，自动启用目标按钮；
 * 任意一个为空时，自动禁用按钮。
 *
 * 典型场景：注册/登录表单的提交按钮联动控制。
 *
 * 使用方式（Builder 模式）：
 * ```
 * InputTextManager.with(this)
 *     .setMain(btnSubmit)
 *     .addView(etUsername)
 *     .addView(etPassword)
 *     .setAlpha(true)
 *     .setListener { etPassword.text.length >= 8 }
 *     .build()
 * ```
 *
 * 生命周期：build() 内部会自动注册 ActivityLifecycleCallbacks，
 * Activity 销毁时自动解除所有监听，无需手动清理。
 *
 */
class InputTextManager private constructor(
    /** 被控制的目标 View（通常是提交按钮），其 enabled 状态由本类管理 */
    private val view: View,
    /** 禁用时是否同步设置半透明（true = 禁用时 alpha 0.5，启用时 alpha 1.0） */
    private val alpha: Boolean
) : TextWatcher {
    
    companion object {
        /**
         * 创建 Builder 的入口，传入当前 Activity 用于注册生命周期回调。
         * 推荐在 onCreate() 中调用。
         */
        fun with(activity: Activity): Builder {
            return Builder(activity)
        }
    }
    
    /** 被监听的 TextView 集合（通常是 EditText），任意一个为空则禁用按钮 */
    private var viewSet: MutableList<TextView> = mutableListOf()
    
    /**
     * 自定义输入条件，使用函数类型替代接口，调用更简洁。
     *
     * 触发时机：所有输入框均非空后，进一步由此函数决定按钮是否启用。
     * 参数：[InputTextManager] 实例，可按需调用其公开方法。
     * 返回值：true = 启用按钮，false = 继续禁用。
     *
     * 与接口方案的区别：
     * - 接口：.setListener(object : OnInputTextListener { override fun onInputChange(...) = ... })
     * - 函数类型：.setListener { manager -> etPassword.text.length >= 8 }  ← 更简洁
     */
    private var listener: ((manager: InputTextManager) -> Boolean)? = null
    
    // -------------------------------------------------------------------------
    // 监听器管理
    // -------------------------------------------------------------------------
    
    /**
     * 批量添加需要监听的 TextView（List 形式）。
     * 添加后立即触发一次状态检查，确保初始状态正确。
     *
     * @param views 需要监听的 TextView 列表
     */
    fun addViews(views: MutableList<TextView>) {
        viewSet.addAll(views)
        for (view in views) {
            view.addTextChangedListener(this)
        }
        notifyChanged()
    }
    
    /**
     * 批量添加需要监听的 TextView（vararg 形式），支持传入单个或多个。
     * 内部会去重，避免同一个 View 被重复监听导致回调触发多次。
     * 添加后立即触发一次状态检查。
     *
     * @param views 需要监听的 TextView，可传入多个
     */
    fun addViews(vararg views: TextView) {
        for (view in views) {
            if (!viewSet.contains(view)) {
                view.addTextChangedListener(this)
                viewSet.add(view)
            }
        }
        notifyChanged()
    }
    
    /**
     * 移除指定 TextView 的监听。
     * 当某个输入框动态从表单中移除时调用，防止其继续影响按钮状态。
     * 移除后立即触发一次状态检查。
     *
     * @param views 需要移除监听的 TextView
     */
    fun removeViews(vararg views: TextView) {
        if (viewSet.isEmpty()) return
        for (view in views) {
            view.removeTextChangedListener(this)
            viewSet.remove(view)
        }
        notifyChanged()
    }
    
    /**
     * 移除所有 TextView 的监听。
     * 通常由 [TextInputLifecycle] 在 Activity 销毁时自动调用，
     * 也可手动调用提前释放资源。
     */
    fun removeAllViews() {
        for (view in viewSet) {
            view.removeTextChangedListener(this)
        }
        viewSet.clear()
    }
    
    /**
     * 设置自定义输入条件。
     *
     * 使用函数类型，支持 lambda 传入，无需定义匿名对象：
     * ```
     * // 密码长度必须 >= 8 位
     * manager.setListener { etPassword.text.length >= 8 }
     *
     * // 两次密码必须一致
     * manager.setListener { etPassword.text.toString() == etConfirm.text.toString() }
     * ```
     *
     * 传入 null 表示清除自定义条件，此后只要所有框非空即启用按钮。
     *
     * @param listener 条件函数，返回 true 启用按钮，返回 false 禁用按钮；传 null 则清除
     */
    fun setListener(listener: ((manager: InputTextManager) -> Boolean)?) {
        this.listener = listener
    }
    
    // -------------------------------------------------------------------------
    // TextWatcher 实现
    // -------------------------------------------------------------------------
    
    override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
        // 文本变化前，无需处理
    }
    
    override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
        // 文本变化中，无需处理
    }
    
    /**
     * 文本变化完成后触发状态检查。
     * 每次任意输入框内容变化都会走到这里，再统一判断所有框的状态。
     */
    override fun afterTextChanged(s: Editable?) {
        notifyChanged()
    }
    
    // -------------------------------------------------------------------------
    // 核心状态判断
    // -------------------------------------------------------------------------
    
    /**
     * 重新检查所有输入框状态，更新目标 View 的 enabled。
     *
     * 判断流程：
     * 1. 遍历所有 TextView，任意一个为空 → 直接禁用，结束
     * 2. 所有框非空，且 listener 为 null → 直接启用，结束
     * 3. 所有框非空，且 listener 不为 null → 由 listener 返回值决定是否启用
     */
    fun notifyChanged() {
        // 第一步：检查是否有空输入框
        for (view in viewSet) {
            if (view.text.toString() == "") {
                setEnabled(false)
                return
            }
        }
        
        // 第二步：所有框非空，检查自定义条件
        // listener?.invoke(this) 为 null 说明未设置自定义条件，直接启用
        setEnabled(listener?.invoke(this) ?: true)
    }
    
    /**
     * 设置目标 View 的启用状态。
     * 若状态未变化则跳过，避免重复设置属性触发不必要的重绘。
     *
     * @param enabled true = 启用（可点击），false = 禁用（不可点击）
     */
    fun setEnabled(enabled: Boolean) {
        // 状态未变化，跳过
        if (enabled == view.isEnabled) return
        
        view.isEnabled = enabled
        if (alpha) {
            // 根据启用状态同步调整透明度，提供视觉反馈
            view.alpha = if (enabled) 1f else 0.5f
        }
    }
    
    // -------------------------------------------------------------------------
    // Builder
    // -------------------------------------------------------------------------
    
    /**
     * InputTextManager 构建器。
     * 使用链式调用配置参数，最终通过 [build] 创建实例并自动注册生命周期。
     *
     * @param activity 用于注册 ActivityLifecycleCallbacks，实现自动内存释放
     */
    class Builder(private val activity: Activity) {
        
        /** 被控制的目标按钮 View */
        private var view: View? = null
        
        /** 禁用时是否设置半透明 */
        private var alpha: Boolean = false
        
        /** 待监听的 TextView 集合 */
        private val viewSet: MutableList<TextView> = mutableListOf()
        
        /**
         * 自定义输入条件函数。
         * 函数类型与 [InputTextManager.listener] 保持一致，build() 时直接透传。
         */
        private var listener: ((manager: InputTextManager) -> Boolean)? = null
        
        /**
         * 添加需要监听的输入框。
         * 传入 null 时自动忽略，调用方无需判空。
         */
        fun addView(view: TextView?): Builder = apply {
            if (view != null) viewSet.add(view)
        }
        
        /**
         * 设置被控制的目标 View（必填）。
         * build() 时若未设置会抛出 IllegalArgumentException。
         */
        fun setMain(view: View): Builder = apply {
            this.view = view
        }
        
        /**
         * 设置禁用时是否变半透明（默认 false）。
         * true：禁用时 alpha=0.5，启用时 alpha=1.0
         * false：只控制 enabled，不改变透明度
         */
        fun setAlpha(alpha: Boolean): Builder = apply {
            this.alpha = alpha
        }
        
        /**
         * 设置自定义输入条件（可选），支持 lambda 直接传入：
         * ```
         * .setListener { etPassword.text.length >= 8 }
         * ```
         * 所有框非空后，由此函数的返回值最终决定按钮是否启用。
         * 不设置则只要所有框非空即启用。
         */
        fun setListener(listener: ((manager: InputTextManager) -> Boolean)?): Builder = apply {
            this.listener = listener
        }
        
        /**
         * 构建 InputTextManager 实例。
         * - view 必须已通过 [setMain] 设置，否则抛出异常
         * - 自动注册生命周期回调，Activity 销毁时自动清理监听器
         *
         * @return 构建完成的 InputTextManager
         * @throws IllegalArgumentException 若未调用 [setMain] 设置目标 View
         */
        fun build(): InputTextManager {
            val manager = InputTextManager(requireNotNull(view), alpha)
            manager.addViews(viewSet)
            manager.setListener(listener)
            // 注册生命周期，Activity 销毁时自动 removeAllViews() 防止内存泄漏
            TextInputLifecycle.register(activity, manager)
            return manager
        }
    }
    
    // -------------------------------------------------------------------------
    // 生命周期管理
    // -------------------------------------------------------------------------
    
    /**
     * Activity 生命周期观察者，负责在 Activity 销毁时自动清理 InputTextManager。
     *
     * 为什么需要它：
     * TextWatcher 持有对 EditText 的引用，EditText 又持有 Activity 的引用。
     * 若不在 Activity 销毁时主动 removeTextChangedListener，
     * 则 InputTextManager → EditText → Activity 的引用链会导致内存泄漏。
     *
     * Android 10+ 使用 Activity 级别的回调（更精准，只收到当前 Activity 的事件）；
     * 低版本使用 Application 级别的回调（会收到所有 Activity 的事件，需手动过滤）。
     */
    private class TextInputLifecycle private constructor(
        /** 目标 Activity，destroy 时用于过滤非目标 Activity 的回调（低版本需要） */
        private var activity: Activity?,
        /** 持有 InputTextManager，destroy 时调用其 removeAllViews() 断开引用链 */
        private var textHelper: InputTextManager?
    ) : Application.ActivityLifecycleCallbacks {
        
        companion object {
            /**
             * 创建并注册生命周期观察者。
             *
             * @param activity 目标 Activity
             * @param helper   需要自动清理的 InputTextManager
             */
            fun register(activity: Activity, helper: InputTextManager?) {
                val lifecycle = TextInputLifecycle(activity, helper)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    // Android 10+：Activity 级别注册，只接收当前 Activity 的生命周期事件
                    activity.registerActivityLifecycleCallbacks(lifecycle)
                } else {
                    // 低版本：只能注册到 Application，会收到所有 Activity 的回调
                    // 需在 onActivityDestroyed 中用 === 判断是否为目标 Activity
                    activity.application.registerActivityLifecycleCallbacks(lifecycle)
                }
            }
        }
        
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
        override fun onActivityStarted(activity: Activity) {}
        override fun onActivityResumed(activity: Activity) {}
        override fun onActivityPaused(activity: Activity) {}
        override fun onActivityStopped(activity: Activity) {}
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
        
        /**
         * Activity 销毁时执行清理：
         * 1. 过滤非目标 Activity（低版本会收到所有 Activity 的回调）
         * 2. 调用 removeAllViews() 解除所有 TextWatcher，断开引用链防止内存泄漏
         * 3. 注销自身回调，避免 TextInputLifecycle 本身也造成泄漏
         * 4. 将所有引用置 null，辅助 GC 回收
         */
        override fun onActivityDestroyed(activity: Activity) {
            // 非目标 Activity，忽略（低版本 Application 级别回调场景下的过滤）
            if (this.activity !== activity) return
            
            // 解除所有 TextWatcher 监听，断开 InputTextManager → EditText → Activity 引用链
            textHelper?.removeAllViews()
            
            // 注销生命周期回调自身，防止 TextInputLifecycle 被 Activity/Application 持有而泄漏
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                this.activity?.unregisterActivityLifecycleCallbacks(this)
            } else {
                this.activity?.application?.unregisterActivityLifecycleCallbacks(this)
            }
            
            // 释放所有引用，辅助 GC 回收
            textHelper = null
            this.activity = null
        }
    }
}