package com.ryan.dev.utils

import android.app.Activity
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.View
import com.ryan.dev.common.utils.ActivityStackManager

/**
 * 全局置灰管理器 — 用于清明节 / 国家公祭日等特殊日期的全屏灰度效果。
 *
 * ### 与 ThemeManager 的关系
 * **完全独立。** 主题是用户偏好（皮肤 + 日/夜），置灰是日期/运营驱动。
 * 两者触发源不同、生命周期不同，不应耦合。
 *
 * ### 实现原理
 * 对每个 Activity 的 `decorView` 设置 `LAYER_TYPE_HARDWARE` + `ColorMatrixColorFilter`，
 * 让整个界面在硬件层渲染时降饱和度为 0（灰度）。
 *
 * ### 用法
 * ```kotlin
 * // 初始化（Application 或 Initializer 中调用一次）
 * GrayFilterManager.init()
 *
 * // 开启置灰（如清明节当天）
 * GrayFilterManager.enable()
 *
 * // 关闭置灰
 * GrayFilterManager.disable()
 *
 * // 查询当前状态
 * val isGray = GrayFilterManager.isEnabled
 * ```
 */
object GrayFilterManager {

    /** 当前置灰是否生效。 */
    var isEnabled: Boolean = false
        private set

    /**
     * 复用的 Paint + ColorMatrix，避免每次 enable 都创建新对象。
     * 灰度矩阵只需初始化一次（saturation = 0），之后可对任意 View 复用。
     */
    private val grayPaint: Paint by lazy {
        val matrix = ColorMatrix().apply { setSaturation(0f) }
        Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
    }

    private var initialized = false

    /**
     * 初始化 — 注册 Activity 生命周期监听，新建 Activity 自动应用当前灰度状态。
     * Application 或 Initializer 中调用一次，重复调用安全。
     */
    fun init() {
        if (initialized) return
        initialized = true
        ActivityStackManager.addListener(onCreated = { activity, _ ->
            applyTo(activity)
        })
    }

    /**
     * 开启全局置灰。
     * 对当前所有存活 Activity 立即生效，后续新建 Activity 自动应用。
     */
    fun enable() {
        if (isEnabled) return
        isEnabled = true
        forEachAliveActivity { applyGray(it) }
    }

    /**
     * 关闭全局置灰。
     * 对当前所有存活 Activity 立即恢复彩色，后续新建 Activity 自动跳过。
     */
    fun disable() {
        if (!isEnabled) return
        isEnabled = false
        forEachAliveActivity { clearGray(it) }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 内部实现
    // ─────────────────────────────────────────────────────────────────────────

    /** 对单个 Activity 应用当前灰度状态（供生命周期回调使用）。 */
    private fun applyTo(activity: Activity) {
        if (isEnabled) applyGray(activity) else clearGray(activity)
    }

    /** 给 Activity 的 decorView 施加灰度滤镜。 */
    private fun applyGray(activity: Activity) {
        activity.window?.decorView?.setLayerType(View.LAYER_TYPE_HARDWARE, grayPaint)
    }

    /** 移除灰度滤镜，恢复默认渲染。 */
    private fun clearGray(activity: Activity) {
        activity.window?.decorView?.setLayerType(View.LAYER_TYPE_NONE, null)
    }

    /** 遍历当前存活的 Activity。 */
    private inline fun forEachAliveActivity(action: (Activity) -> Unit) {
        ActivityStackManager.activityStack.forEach { ref ->
            ref.get()?.let(action)
        }
    }
}
