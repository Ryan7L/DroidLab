package com.scwang.smart.refresh.layout.internal

import android.annotation.SuppressLint
import android.view.View
import android.view.View.MeasureSpec.AT_MOST
import android.view.View.MeasureSpec.EXACTLY
import android.view.View.MeasureSpec.getSize
import android.view.View.MeasureSpec.makeMeasureSpec
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewGroup.MarginLayoutParams
import android.view.ViewGroup.getChildMeasureSpec
import androidx.core.view.isGone
import com.scwang.smart.refresh.layout.SmartRefreshPhysics
import com.scwang.smart.refresh.layout.api.RefreshComponent
import com.scwang.smart.refresh.layout.api.RefreshContent
import com.scwang.smart.refresh.layout.api.RefreshKernel
import com.scwang.smart.refresh.layout.constant.DimensionStatus
import com.scwang.smart.refresh.layout.constant.SpinnerStyle
import com.scwang.smart.refresh.layout.kernel.R
import kotlin.math.max

/**
 * [com.scwang.smart.refresh.layout.SmartRefreshLayout] 的测量协调器。
 *
 * 负责 Header、Footer 与 Content 的测量规格计算、[DimensionStatus] 优先级演进、
 * `SpinnerStyle` 动态高度策略、布局预览模式留空以及首次测量后的 `onInitialized` 回调。
 */
@SuppressLint("RestrictedApi")
internal class RefreshMeasure(
    private val host: Host,
) {

    /** 测量协调器访问宿主子视图与尺寸配置的窄接口 */
    internal interface Host {
        val childCount: Int
        val isInEditMode: Boolean
        val enablePreviewInEditMode: Boolean
        val paddingLeft: Int
        val paddingRight: Int
        val paddingTop: Int
        val paddingBottom: Int
        val suggestedMinimumWidth: Int
        val suggestedMinimumHeight: Int
        val spinner: Int
        val enableRefresh: Boolean
        val enableLoadMore: Boolean
        val enableHeaderTranslationContent: Boolean
        val enableFooterTranslationContent: Boolean
        var headerHeight: Int
        var headerHeightStatus: DimensionStatus
        val headerMaxDragRate: Float
        var footerHeight: Int
        var footerHeightStatus: DimensionStatus
        val footerMaxDragRate: Float
        val refreshHeader: RefreshComponent?
        val refreshFooter: RefreshComponent?
        val refreshContent: RefreshContent?
        val kernel: RefreshKernel
        val defaultMarginLp: MarginLayoutParams

        fun getChildAt(index: Int): View
        fun isEnableRefreshOrLoadMore(enable: Boolean): Boolean
        fun isEnableTranslationContent(enable: Boolean, internal: RefreshComponent?): Boolean
        fun applyMeasuredDimension(measuredWidth: Int, measuredHeight: Int)
        fun onMeasureComplete()
    }

    /** 标记组件已在 `WRAP_CONTENT` 分支完成测量，无需再次以 `EXACTLY` 重复测量 */
    private companion object {
        const val HEIGHT_ALREADY_MEASURED = -1
    }

    /** 测量所有可见子视图（Header / Footer / Content），回写宿主尺寸并触发收尾回调 */
    fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        var minimumWidth = 0
        var minimumHeight = 0
        val needPreview = host.isInEditMode && host.enablePreviewInEditMode

        val childCount = host.childCount
        for (i in 0 until childCount) {
            val child = host.getChildAt(i)
            if (child.isGone || "GONE" == child.getTag(R.id.srl_tag)) {
                continue
            }

            val refreshHeader = host.refreshHeader
            if (refreshHeader != null && refreshHeader.getView() === child) {
                measureHeader(refreshHeader, widthMeasureSpec, heightMeasureSpec, needPreview)
                if (needPreview && host.isEnableRefreshOrLoadMore(host.enableRefresh)) {
                    val headerView = refreshHeader.getView()
                    minimumWidth += headerView.measuredWidth
                    minimumHeight += headerView.measuredHeight
                }
            }

            val refreshFooter = host.refreshFooter
            if (refreshFooter != null && refreshFooter.getView() === child) {
                measureFooter(refreshFooter, widthMeasureSpec, heightMeasureSpec, needPreview)
                if (needPreview && host.isEnableRefreshOrLoadMore(host.enableLoadMore)) {
                    val footerView = refreshFooter.getView()
                    minimumWidth += footerView.measuredWidth
                    minimumHeight += footerView.measuredHeight
                }
            }

            val refreshContent = host.refreshContent
            if (refreshContent != null && refreshContent.getView() === child) {
                val contentView = refreshContent.getView()
                val layoutParams = contentView.layoutParams
                val marginParams = layoutParams as? MarginLayoutParams ?: host.defaultMarginLp
                val showHeader = refreshHeader != null &&
                    host.isEnableRefreshOrLoadMore(host.enableRefresh) &&
                    host.isEnableTranslationContent(host.enableHeaderTranslationContent, refreshHeader)
                val showFooter = refreshFooter != null &&
                    host.isEnableRefreshOrLoadMore(host.enableLoadMore) &&
                    host.isEnableTranslationContent(host.enableFooterTranslationContent, refreshFooter)
                val widthSpec = getChildMeasureSpec(
                    widthMeasureSpec,
                    host.paddingLeft + host.paddingRight + marginParams.leftMargin + marginParams.rightMargin,
                    layoutParams.width,
                )
                // 编辑态预览时扣除需要平移展示的 Header/Footer 高度，使内容区与头尾同屏可见
                val heightSpec = getChildMeasureSpec(
                    heightMeasureSpec,
                    host.paddingTop + host.paddingBottom + marginParams.topMargin + marginParams.bottomMargin +
                        (if (needPreview && showHeader) host.headerHeight else 0) +
                        (if (needPreview && showFooter) host.footerHeight else 0),
                    layoutParams.height,
                )
                contentView.measure(widthSpec, heightSpec)
                minimumWidth += contentView.measuredWidth + marginParams.leftMargin + marginParams.rightMargin
                minimumHeight += contentView.measuredHeight + marginParams.topMargin + marginParams.bottomMargin
            }
        }
        minimumWidth += host.paddingLeft + host.paddingRight
        minimumHeight += host.paddingTop + host.paddingBottom
        host.applyMeasuredDimension(
            View.resolveSize(max(minimumWidth, host.suggestedMinimumWidth), widthMeasureSpec),
            View.resolveSize(max(minimumHeight, host.suggestedMinimumHeight), heightMeasureSpec),
        )
        host.onMeasureComplete()
    }

    /** 测量 Header：按 [DimensionStatus] 确定基准高度，叠加样式覆盖并在首次完成时通知 `onInitialized` */
    private fun measureHeader(
        refreshHeader: RefreshComponent,
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
        needPreview: Boolean,
    ) {
        val headerView = refreshHeader.getView()
        val layoutParams = headerView.layoutParams
        val marginParams = layoutParams as? MarginLayoutParams ?: host.defaultMarginLp
        val widthSpec = getChildMeasureSpec(
            widthMeasureSpec,
            marginParams.leftMargin + marginParams.rightMargin,
            layoutParams.width,
        )
        var targetHeight = host.headerHeight

        // 仅当当前高度来源优先级低于 XML 布局属性时，才采用子视图自身宽高更新基准高度
        if (host.headerHeightStatus.ordinal < DimensionStatus.XmlLayoutUnNotify.ordinal) {
            if (layoutParams.height > 0) {
                targetHeight = layoutParams.height + marginParams.bottomMargin + marginParams.topMargin
                if (host.headerHeightStatus.canReplaceWith(DimensionStatus.XmlExactUnNotify)) {
                    host.headerHeight = targetHeight
                    host.headerHeightStatus = DimensionStatus.XmlExactUnNotify
                }
            } else if (layoutParams.height == WRAP_CONTENT &&
                (refreshHeader.getSpinnerStyle() !== SpinnerStyle.MatchLayout || !host.headerHeightStatus.notified)
            ) {
                val maxHeight = max(getSize(heightMeasureSpec) - marginParams.bottomMargin - marginParams.topMargin, 0)
                headerView.measure(widthSpec, makeMeasureSpec(maxHeight, AT_MOST))
                val measuredHeight = headerView.measuredHeight
                if (measuredHeight > 0) {
                    targetHeight = HEIGHT_ALREADY_MEASURED
                    // 仅当测量结果未撑满父容器上限时，将其记录为真实包裹高度
                    if (measuredHeight != maxHeight &&
                        host.headerHeightStatus.canReplaceWith(DimensionStatus.XmlWrapUnNotify)
                    ) {
                        host.headerHeight = measuredHeight + marginParams.bottomMargin + marginParams.topMargin
                        host.headerHeightStatus = DimensionStatus.XmlWrapUnNotify
                    }
                }
            }
        }

        if (refreshHeader.getSpinnerStyle() === SpinnerStyle.MatchLayout) {
            targetHeight = getSize(heightMeasureSpec)
        } else if (refreshHeader.getSpinnerStyle().scale && !needPreview) {
            targetHeight = max(0, if (host.isEnableRefreshOrLoadMore(host.enableRefresh)) host.spinner else 0)
        }

        if (targetHeight != HEIGHT_ALREADY_MEASURED) {
            headerView.measure(
                widthSpec,
                makeMeasureSpec(max(targetHeight - marginParams.bottomMargin - marginParams.topMargin, 0), EXACTLY),
            )
        }

        if (!host.headerHeightStatus.notified) {
            val maxDragHeight = SmartRefreshPhysics.resolveHeightByRate(host.headerHeight, host.headerMaxDragRate)
            host.headerHeightStatus = host.headerHeightStatus.notified()
            refreshHeader.onInitialized(host.kernel, host.headerHeight, maxDragHeight.toInt())
        }
    }

    /** 测量 Footer：按 [DimensionStatus] 确定基准高度，叠加样式覆盖并在首次完成时通知 `onInitialized` */
    private fun measureFooter(
        refreshFooter: RefreshComponent,
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
        needPreview: Boolean,
    ) {
        val footerView = refreshFooter.getView()
        val layoutParams = footerView.layoutParams
        val marginParams = layoutParams as? MarginLayoutParams ?: host.defaultMarginLp
        val widthSpec = getChildMeasureSpec(
            widthMeasureSpec,
            marginParams.leftMargin + marginParams.rightMargin,
            layoutParams.width,
        )
        var targetHeight = host.footerHeight

        if (host.footerHeightStatus.ordinal < DimensionStatus.XmlLayoutUnNotify.ordinal) {
            if (layoutParams.height > 0) {
                targetHeight = layoutParams.height + marginParams.topMargin + marginParams.bottomMargin
                if (host.footerHeightStatus.canReplaceWith(DimensionStatus.XmlExactUnNotify)) {
                    host.footerHeight = targetHeight
                    host.footerHeightStatus = DimensionStatus.XmlExactUnNotify
                }
            } else if (layoutParams.height == WRAP_CONTENT &&
                (refreshFooter.getSpinnerStyle() !== SpinnerStyle.MatchLayout || !host.footerHeightStatus.notified)
            ) {
                val maxHeight = max(getSize(heightMeasureSpec) - marginParams.bottomMargin - marginParams.topMargin, 0)
                footerView.measure(widthSpec, makeMeasureSpec(maxHeight, AT_MOST))
                val measuredHeight = footerView.measuredHeight
                if (measuredHeight > 0) {
                    targetHeight = HEIGHT_ALREADY_MEASURED
                    if (measuredHeight != maxHeight &&
                        host.footerHeightStatus.canReplaceWith(DimensionStatus.XmlWrapUnNotify)
                    ) {
                        host.footerHeight = measuredHeight + marginParams.topMargin + marginParams.bottomMargin
                        host.footerHeightStatus = DimensionStatus.XmlWrapUnNotify
                    }
                }
            }
        }

        if (refreshFooter.getSpinnerStyle() === SpinnerStyle.MatchLayout) {
            targetHeight = getSize(heightMeasureSpec)
        } else if (refreshFooter.getSpinnerStyle().scale && !needPreview) {
            targetHeight = max(0, if (host.isEnableRefreshOrLoadMore(host.enableLoadMore)) -host.spinner else 0)
        }

        if (targetHeight != HEIGHT_ALREADY_MEASURED) {
            footerView.measure(
                widthSpec,
                makeMeasureSpec(max(targetHeight - marginParams.bottomMargin - marginParams.topMargin, 0), EXACTLY),
            )
        }

        if (!host.footerHeightStatus.notified) {
            val maxDragHeight = SmartRefreshPhysics.resolveHeightByRate(host.footerHeight, host.footerMaxDragRate)
            host.footerHeightStatus = host.footerHeightStatus.notified()
            refreshFooter.onInitialized(host.kernel, host.footerHeight, maxDragHeight.toInt())
        }
    }
}
