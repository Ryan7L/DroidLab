package com.scwang.smart.refresh.layout.internal

import com.scwang.smart.refresh.layout.constant.SpinnerStyle
import kotlin.math.max
import kotlin.math.min

/**
 * [com.scwang.smart.refresh.layout.SmartRefreshLayout] 的无状态布局与绘制几何计算器。
 *
 * 封装 Header/Footer 在不同 [SpinnerStyle] 下的 `onLayout` 基准坐标与 `drawChild` 背景/裁剪边界，
 * 全部为纯整数运算且零分配。
 */
internal object RefreshLayoutGeometry {

    /**
     * 计算 Header 在 `onLayout` 中的顶部坐标 `top`。
     *
     * 非预览模式下 `Translate` 样式需向上退隐自身高度，待下拉时随 `spinner` 滑入视野。
     */
    fun computeHeaderLayoutTop(
        topMargin: Int,
        headerInsetStart: Int,
        headerHeight: Int,
        style: SpinnerStyle,
        isPreviewMode: Boolean,
    ): Int {
        var top = topMargin + headerInsetStart
        if (!isPreviewMode && style === SpinnerStyle.Translate) {
            top -= headerHeight
        }
        return top
    }

    /**
     * 计算 Footer 在 `onLayout` 中的顶部坐标 `top`。
     *
     * 按样式优先级依次处理：无更多数据跟随内容底部、`MatchLayout` 铺满容器、
     * 预览/固定样式贴合底边内侧，以及 `scale` 样式按当前 `-spinner` 向上伸展。
     */
    fun computeFooterLayoutTop(
        topMargin: Int,
        parentMeasuredHeight: Int,
        footerInsetStart: Int,
        footerHeight: Int,
        spinner: Int,
        style: SpinnerStyle,
        isPreviewMode: Boolean,
        enableLoadMoreEffective: Boolean,
        followContentWhenNoMoreData: Boolean,
        parentPaddingTop: Int,
        contentTopMargin: Int,
        contentMeasuredHeight: Int,
    ): Int {
        var top = topMargin + parentMeasuredHeight - footerInsetStart
        if (followContentWhenNoMoreData && style === SpinnerStyle.Translate) {
            // 内容不足一屏时紧贴内容底部排布，而不是悬停在容器最底端
            top = parentPaddingTop + contentTopMargin + contentMeasuredHeight
        }
        if (style === SpinnerStyle.MatchLayout) {
            top = topMargin - footerInsetStart
        } else if (isPreviewMode ||
            style === SpinnerStyle.FixedFront ||
            style === SpinnerStyle.FixedBehind
        ) {
            top -= footerHeight
        } else if (style.scale && spinner < 0) {
            top -= max(if (enableLoadMoreEffective) -spinner else 0, 0)
        }
        return top
    }

    /**
     * 计算 `drawChild` 绘制 Header 背景与裁剪区域的下边界 `bottom`。
     */
    fun computeHeaderDrawBottom(
        contentTop: Int,
        contentPaddingTop: Int,
        childTop: Int,
        childBottom: Int,
        spinner: Int,
        style: SpinnerStyle,
        drawBackground: Boolean,
    ): Int {
        var bottom = max(contentTop + contentPaddingTop + spinner, childTop)
        if (drawBackground) {
            // scale 已直接拉伸子视图高度；Translate 需叠加实时位移 spinner
            if (style.scale) {
                bottom = childBottom
            } else if (style === SpinnerStyle.Translate) {
                bottom = childBottom + spinner
            }
        }
        return bottom
    }

    /**
     * 计算 `drawChild` 绘制 Footer 背景与裁剪区域的上边界 `top`。
     */
    fun computeFooterDrawTop(
        contentBottom: Int,
        contentPaddingBottom: Int,
        childTop: Int,
        childBottom: Int,
        spinner: Int,
        style: SpinnerStyle,
        drawBackground: Boolean,
    ): Int {
        var top = min(contentBottom - contentPaddingBottom + spinner, childBottom)
        if (drawBackground) {
            if (style.scale) {
                top = childTop
            } else if (style === SpinnerStyle.Translate) {
                top = childTop + spinner
            }
        }
        return top
    }

    /** 判断 `drawChild` 阶段是否需要按计算边界裁剪 Header/Footer 画布 */
    fun shouldClipComponent(
        enableClipWhenFixedBehind: Boolean,
        style: SpinnerStyle,
    ): Boolean = (enableClipWhenFixedBehind && style === SpinnerStyle.FixedBehind) || style.scale
}
