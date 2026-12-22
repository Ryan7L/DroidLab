package com.scwang.smart.refresh.layout.constant

/**
 * 顶部 Header 和底部 Footer 在拖动过程中的位移与绘制变换方式。
 */
@Suppress("DeprecatedIsStillUsed")
open class SpinnerStyle protected constructor(
    /** 枚举索引值，与 XML 属性 `srlSpinnerStyle` 一一对应 */
    @JvmField val ordinal: Int,
    /** 是否绘制在内容视图前景层（`true` 在内容之上，`false` 在内容之后） */
    @JvmField val front: Boolean,
    /** 是否在拖动过程中动态测量并缩放高度 */
    @JvmField val scale: Boolean,
) {
    companion object {
        /** 平行移动：组件随内容视图同步平移 */
        @JvmField val Translate: SpinnerStyle = SpinnerStyle(0, front = true, scale = false)

        /**
         * 拉伸形变：下拉过程中会动态重新测量与布局，开销较高。
         * 官方自带 Header 已从 [Scale] 迁移为 [FixedBehind] 以提升性能。
         */
        @Deprecated("Use FixedBehind")
        @JvmField val Scale: SpinnerStyle = SpinnerStyle(1, front = true, scale = true)

        /** 固定在背后：组件固定于内容视图后方，拖动内容时逐渐显露 */
        @JvmField val FixedBehind: SpinnerStyle = SpinnerStyle(2, front = false, scale = false)

        /** 固定在前面：组件固定覆盖于内容视图前方 */
        @JvmField val FixedFront: SpinnerStyle = SpinnerStyle(3, front = true, scale = false)

        /** 填满布局：组件尺寸与刷新容器一致（常用于二级刷新等全屏组件） */
        @JvmField val MatchLayout: SpinnerStyle = SpinnerStyle(4, front = true, scale = false)

        /** 按 [ordinal] 顺序排列的全部样式数组 */
        @Suppress("DEPRECATION")
        @JvmField val values: Array<SpinnerStyle> = arrayOf(
            Translate,
            Scale,
            FixedBehind,
            FixedFront,
            MatchLayout,
        )
    }
}
