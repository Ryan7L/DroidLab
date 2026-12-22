package com.scwang.smart.refresh.layout

import com.scwang.smart.refresh.layout.util.SmartUtil
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * [SmartRefreshLayout] 的无状态阻尼与物理惯性计算器。
 *
 * 封装指数阻尼曲线、倍率/像素高度换算、Fling 可达性预判与越界回弹时长计算，
 * 数值行为与原版 Java 保持逐公式一致。
 */
internal object SmartRefreshPhysics {

    /**
     * 按约定将倍率或像素值换算为像素高度：`rate < 10f` 按 [baseHeight] 倍率计算，否则直接视为 px。
     */
    fun resolveHeightByRate(baseHeight: Int, rate: Float): Float =
        if (rate < 10f) baseHeight * rate else rate

    /**
     * 指数渐近阻尼公式：`y = min(M * (1 - 100^(-x / H)), x)`。
     *
     * 小位移阶段贴近 1:1 线性跟手，大位移阶段随 `rawDistance` 增大渐近趋于上限 `maxOffset`。
     *
     * @param rawDistance 乘以 `dragRate` 后的正数拖动距离 `x`（px）
     * @param maxOffset 允许的最大额外偏移上限 `M`（px）
     * @param viewportHeight 衰减参考视口高度 `H`（px；`0.0` 时保护为 `1.0` 防止除零）
     */
    fun calculateDampedDistance(
        rawDistance: Double,
        maxOffset: Double,
        viewportHeight: Double,
    ): Double {
        val safeViewport = if (viewportHeight == 0.0) 1.0 else viewportHeight
        return min(maxOffset * (1.0 - 100.0.pow(-rawDistance / safeViewport)), rawDistance)
    }

    /**
     * 计算“刷新中继续下拉”的视觉偏移（px）：不超过 [headerHeight] 时 1:1 线性，超出部分按指数阻尼衰减。
     */
    fun calculateRefreshingDragSpinner(
        spinner: Float,
        headerHeight: Int,
        headerMaxDragRate: Float,
        dragRate: Float,
        screenHeightPixels: Int,
        layoutHeight: Int,
    ): Int {
        if (spinner < headerHeight) {
            return spinner.toInt()
        }
        val maxDragHeight = resolveHeightByRate(headerHeight, headerMaxDragRate)
        val maxOffset = (maxDragHeight - headerHeight).toDouble()
        val viewportHeight = (max(screenHeightPixels * 4 / 3, layoutHeight) - headerHeight).toDouble()
        val scaledDragDistance = max(0f, (spinner - headerHeight) * dragRate).toDouble()
        val dampedOffset = calculateDampedDistance(scaledDragDistance, maxOffset, viewportHeight)
        return dampedOffset.toInt() + headerHeight
    }

    /**
     * 计算“加载中 / 无更多数据跟随 / 自动加载时继续上拉”的视觉偏移（px，负值）：
     * 未超过 `-footerHeight` 时 1:1 线性，超出部分按指数阻尼衰减。
     */
    fun calculateLoadingDragSpinner(
        spinner: Float,
        footerHeight: Int,
        footerMaxDragRate: Float,
        dragRate: Float,
        screenHeightPixels: Int,
        layoutHeight: Int,
    ): Int {
        if (spinner > -footerHeight) {
            return spinner.toInt()
        }
        val maxDragHeight = resolveHeightByRate(footerHeight, footerMaxDragRate)
        val maxOffset = (maxDragHeight - footerHeight).toDouble()
        val viewportHeight = (max(screenHeightPixels * 4 / 3, layoutHeight) - footerHeight).toDouble()
        val scaledDragDistance = (-min(0f, (spinner + footerHeight) * dragRate)).toDouble()
        val dampedOffset = -calculateDampedDistance(scaledDragDistance, maxOffset, viewportHeight)
        return dampedOffset.toInt() - footerHeight
    }

    /** 计算常规下拉阻尼偏移（px，非负值） */
    fun calculatePullDownSpinner(
        spinner: Float,
        headerHeight: Int,
        headerMaxDragRate: Float,
        dragRate: Float,
        screenHeightPixels: Int,
        layoutHeight: Int,
    ): Int {
        val maxOffset = resolveHeightByRate(headerHeight, headerMaxDragRate).toDouble()
        val viewportHeight = max(screenHeightPixels / 2, layoutHeight).toDouble()
        val scaledDragDistance = max(0f, spinner * dragRate).toDouble()
        return calculateDampedDistance(scaledDragDistance, maxOffset, viewportHeight).toInt()
    }

    /** 计算常规上拉阻尼偏移（px，负值或 0） */
    fun calculatePullUpSpinner(
        spinner: Float,
        footerHeight: Int,
        footerMaxDragRate: Float,
        dragRate: Float,
        screenHeightPixels: Int,
        layoutHeight: Int,
    ): Int {
        val maxOffset = resolveHeightByRate(footerHeight, footerMaxDragRate).toDouble()
        val viewportHeight = max(screenHeightPixels / 2, layoutHeight).toDouble()
        val scaledDragDistance = (-min(0f, spinner * dragRate)).toDouble()
        return (-calculateDampedDistance(scaledDragDistance, maxOffset, viewportHeight)).toInt()
    }

    /**
     * 按逐帧指数衰减预演 `FlingRunnable` 轨迹，判断初速度是否足以将 [spinner] 推进至归零或有效打开区间。
     */
    fun canFlingReachTarget(
        spinner: Int,
        initialVelocity: Float,
        damping: Float,
        frameDelay: Int,
        isOpening: Boolean,
        isRefreshing: Boolean,
        headerHeight: Int,
        footerHeight: Int,
    ): Boolean {
        var frameIndex = 0
        var simulatedSpinner = spinner
        var velocity = initialVelocity
        // 只要尚未越过 0 点便按 10ms 单位指数衰减速度并累加单帧位移
        while (spinner * simulatedSpinner > 0) {
            velocity = (velocity * damping.toDouble().pow((++frameIndex) * frameDelay / 10.0)).toFloat()
            val frameDelta = velocity * (1f * frameDelay / 1000)
            if (abs(frameDelta) < 1f) {
                // 单帧位移不足 1px 即视为停滞：非打开态或仍停留在头/尾高度之外时判定不可达
                if (!isOpening ||
                    (isRefreshing && simulatedSpinner > headerHeight) ||
                    (!isRefreshing && simulatedSpinner < -footerHeight)
                ) {
                    return false
                }
                break
            }
            simulatedSpinner = (simulatedSpinner + frameDelta).toInt()
        }
        return true
    }

    /** 根据剩余像素距离按 10ms/dp 换算越界回弹时长，钳制在 `[300ms, 1000ms]` */
    fun calculateBounceReboundDuration(distancePx: Int): Int {
        val distanceDp = SmartUtil.px2dp(abs(distancePx)).toInt()
        return 10 * min(max(distanceDp, 30), 100)
    }
}
