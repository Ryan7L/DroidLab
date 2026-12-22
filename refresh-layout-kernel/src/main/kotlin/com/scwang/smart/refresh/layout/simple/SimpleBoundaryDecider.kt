package com.scwang.smart.refresh.layout.simple

import android.graphics.PointF
import android.view.View
import com.scwang.smart.refresh.layout.listener.ScrollBoundaryDecider
import com.scwang.smart.refresh.layout.util.SmartUtil

/**
 * 默认滚动边界判断器实现。
 *
 * 支持代理外部自定义的 [boundary]；未设置时委托给 [SmartUtil.canRefresh] 与 [SmartUtil.canLoadMore]。
 */
open class SimpleBoundaryDecider : ScrollBoundaryDecider {

    //<editor-fold desc="内部状态">

    /** 最近一次按下的触摸点坐标（用于嵌套容器的递归命中判断，为 `null` 时不递归） */
    @JvmField var mActionEvent: PointF? = null

    /** 外部注入的自定义边界判断器代理 */
    @JvmField var boundary: ScrollBoundaryDecider? = null

    /** 内容不满一页时是否允许触发上拉加载更多 */
    @JvmField var mEnableLoadMoreWhenContentNotFull: Boolean = true
    //</editor-fold>

    //<editor-fold desc="ScrollBoundaryDecider">

    override fun canRefresh(content: View): Boolean =
        boundary?.canRefresh(content) ?: SmartUtil.canRefresh(content, mActionEvent)

    override fun canLoadMore(content: View): Boolean =
        boundary?.canLoadMore(content)
            ?: SmartUtil.canLoadMore(content, mActionEvent, mEnableLoadMoreWhenContentNotFull)
    //</editor-fold>
}
