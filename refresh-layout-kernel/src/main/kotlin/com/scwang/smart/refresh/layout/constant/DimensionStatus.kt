package com.scwang.smart.refresh.layout.constant

/**
 * 尺寸值的定义状态，用于在高度值覆盖时决定优先级。
 *
 * 状态按定义来源由低到高排列（[ordinal] 越大优先级越高），且每个来源分为：
 * - `UnNotify`：尺寸已更新，但尚未通知组件完成初始化（[notified] = `false`）
 * - 已通知状态：已调用组件 `onInitialized` 确认（[notified] = `true`）
 */
@Suppress("WeakerAccess")
open class DimensionStatus private constructor(
    /** 优先级序号（数值越大优先级越高） */
    @JvmField val ordinal: Int,
    /** 是否已经通知对应刷新组件完成尺寸初始化 */
    @JvmField val notified: Boolean,
) {

    /**
     * 转换为对应的未通知状态；若当前本身即为未通知状态则返回自身。
     */
    open fun unNotify(): DimensionStatus {
        if (notified) {
            // values 中每个已通知状态紧跟其同来源的 UnNotify 状态，异常兜底回退至 DefaultUnNotify
            val previousStatus = values[ordinal - 1]
            return if (!previousStatus.notified) previousStatus else DefaultUnNotify
        }
        return this
    }

    /**
     * 转换为对应的已通知状态；若当前本身即为已通知状态则返回自身。
     */
    open fun notified(): DimensionStatus = if (!notified) values[ordinal + 1] else this

    /**
     * 判断当前尺寸状态是否允许被新状态 [status] 替换。
     *
     * 优先级规则：
     * 1. 高优先级来源始终覆盖低优先级来源（`ordinal < status.ordinal`）；
     * 2. 同优先级仅在当前尚未通知组件，或当前为 [CodeExact]（允许代码重复动态更新高度）时才允许覆盖。
     */
    open fun canReplaceWith(status: DimensionStatus): Boolean =
        ordinal < status.ordinal || ((!notified || CodeExact == this) && ordinal == status.ordinal)

    companion object {
        /** 默认值，尚未通知确认 */
        @JvmField val DefaultUnNotify: DimensionStatus = DimensionStatus(0, false)

        /** 默认值，已通知确认 */
        @JvmField val Default: DimensionStatus = DimensionStatus(1, true)

        /** XML `wrap_content` 测量计算值，尚未通知确认 */
        @JvmField val XmlWrapUnNotify: DimensionStatus = DimensionStatus(2, false)

        /** XML `wrap_content` 测量计算值，已通知确认 */
        @JvmField val XmlWrap: DimensionStatus = DimensionStatus(3, true)

        /** XML 子 View 精确指定高度，尚未通知确认 */
        @JvmField val XmlExactUnNotify: DimensionStatus = DimensionStatus(4, false)

        /** XML 子 View 精确指定高度，已通知确认 */
        @JvmField val XmlExact: DimensionStatus = DimensionStatus(5, true)

        /** XML 布局属性（`srlHeaderHeight`/`srlFooterHeight`）指定高度，尚未通知确认 */
        @JvmField val XmlLayoutUnNotify: DimensionStatus = DimensionStatus(6, false)

        /** XML 布局属性（`srlHeaderHeight`/`srlFooterHeight`）指定高度，已通知确认 */
        @JvmField val XmlLayout: DimensionStatus = DimensionStatus(7, true)

        /** 代码动态指定的精确高度，尚未通知确认 */
        @JvmField val CodeExactUnNotify: DimensionStatus = DimensionStatus(8, false)

        /** 代码动态指定的精确高度，已通知确认 */
        @JvmField val CodeExact: DimensionStatus = DimensionStatus(9, true)

        /** 锁定高度（不可再被覆盖），尚未通知确认 */
        @JvmField val DeadLockUnNotify: DimensionStatus = DimensionStatus(10, false)

        /** 锁定高度（不可再被覆盖），已通知确认 */
        @JvmField val DeadLock: DimensionStatus = DimensionStatus(11, true)

        /** 按声明顺序排列的全部状态数组 */
        @JvmField val values: Array<DimensionStatus> = arrayOf(
            DefaultUnNotify,
            Default,
            XmlWrapUnNotify,
            XmlWrap,
            XmlExactUnNotify,
            XmlExact,
            XmlLayoutUnNotify,
            XmlLayout,
            CodeExactUnNotify,
            CodeExact,
            DeadLockUnNotify,
            DeadLock,
        )
    }
}
