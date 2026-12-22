package com.scwang.smart.refresh.layout.api

import android.view.View
import androidx.annotation.ColorInt
import androidx.annotation.RestrictTo
import androidx.annotation.RestrictTo.Scope.LIBRARY
import androidx.annotation.RestrictTo.Scope.LIBRARY_GROUP
import androidx.annotation.RestrictTo.Scope.SUBCLASSES
import com.scwang.smart.refresh.layout.constant.SpinnerStyle
import com.scwang.smart.refresh.layout.listener.OnStateChangedListener

/**
 * 刷新组件抽象接口，是 [RefreshHeader] 和 [RefreshFooter] 的公共基类。
 */
interface RefreshComponent : OnStateChangedListener {

    /**
     * 获取组件对应的实体 [View]。
     */
    fun getView(): View

    /**
     * 获取组件的位移变换样式 [SpinnerStyle]（必须返回非空值）。
     */
    fun getSpinnerStyle(): SpinnerStyle

    /**
     * 【仅限框架内调用】设置主题颜色。
     *
     * 参数 [colors] 为只读颜色输入，组件实现不应原地修改该数组内容。
     *
     * @param colors 对应 XML 中配置的 `srlPrimaryColor`、`srlAccentColor` 等颜色值
     */
    @RestrictTo(LIBRARY, LIBRARY_GROUP, SUBCLASSES)
    fun setPrimaryColors(@ColorInt vararg colors: Int)

    /**
     * 【仅限框架内调用】尺寸定义完成回调。
     *
     * 若高度未发生变化，在 [com.scwang.smart.refresh.layout.SmartRefreshLayout.onMeasure] 中仅调用一次。
     *
     * @param kernel 刷新核心控制器 [RefreshKernel]
     * @param height 组件标准高度（HeaderHeight 或 FooterHeight，单位 px）
     * @param maxDragHeight 允许的最大拖动高度（单位 px）
     */
    @RestrictTo(LIBRARY, LIBRARY_GROUP, SUBCLASSES)
    fun onInitialized(kernel: RefreshKernel, height: Int, maxDragHeight: Int)

    /**
     * 【仅限框架内调用】拖动或回弹过程中持续回调。
     *
     * @param isDragging `true` 表示手指拖动中，`false` 表示回弹动画中
     * @param percent 拖动比例（`offset / triggerHeight`，超过触发高度时可大于 `1f`）
     * @param offset 当前像素偏移量（`0 .. maxDragHeight`）
     * @param height 组件标准高度（px）
     * @param maxDragHeight 允许的最大拖动高度（px）
     */
    @RestrictTo(LIBRARY, LIBRARY_GROUP, SUBCLASSES)
    fun onMoving(isDragging: Boolean, percent: Float, offset: Int, height: Int, maxDragHeight: Int)

    /**
     * 【仅限框架内调用】松手释放并准备进入刷新或加载状态时回调（触发一次）。
     *
     * @param refreshLayout 所属的 [RefreshLayout]
     * @param height 组件标准高度（px）
     * @param maxDragHeight 允许的最大拖动高度（px）
     */
    @RestrictTo(LIBRARY, LIBRARY_GROUP, SUBCLASSES)
    fun onReleased(refreshLayout: RefreshLayout, height: Int, maxDragHeight: Int)

    /**
     * 【仅限框架内调用】开始播放刷新或加载动画时回调。
     *
     * @param refreshLayout 所属的 [RefreshLayout]
     * @param height 组件标准高度（px）
     * @param maxDragHeight 允许的最大拖动高度（px）
     */
    @RestrictTo(LIBRARY, LIBRARY_GROUP, SUBCLASSES)
    fun onStartAnimator(refreshLayout: RefreshLayout, height: Int, maxDragHeight: Int)

    /**
     * 【仅限框架内调用】刷新或加载结束时回调。
     *
     * @param refreshLayout 所属的 [RefreshLayout]
     * @param success 本次数据刷新或加载是否成功
     * @return 结束动画所需的停留时长（ms）；若返回 [Int.MAX_VALUE] 则取消本次关闭，保持原有状态
     */
    @RestrictTo(LIBRARY, LIBRARY_GROUP, SUBCLASSES)
    fun onFinish(refreshLayout: RefreshLayout, success: Boolean): Int

    /**
     * 【仅限框架内调用】水平方向拖动时回调（仅当 [isSupportHorizontalDrag] 返回 `true` 时触发）。
     *
     * @param percentX 触摸点 X 坐标占布局宽度的比例（`0f .. 1f`）
     * @param offsetX 触摸点 X 坐标偏移像素值（`0 .. offsetMax`）
     * @param offsetMax 布局最大宽度（px）
     */
    @RestrictTo(LIBRARY, LIBRARY_GROUP, SUBCLASSES)
    fun onHorizontalDrag(percentX: Float, offsetX: Int, offsetMax: Int)

    /**
     * 是否支持水平方向拖动（决定是否回调 [onHorizontalDrag]）。
     *
     * 水平拖动会增加触摸与绘制开销，如不需要请返回 `false`。
     */
    fun isSupportHorizontalDrag(): Boolean

    /**
     * 组件自行处理自动打开动画（用于 `autoRefresh` / `autoLoadMore`）。
     *
     * 约定与建议：
     * - 自定义组件若通过异步任务/动画自行调用 `RefreshKernel.onAutoRefreshAnimationEnd` 或
     *   `RefreshKernel.onAutoLoadMoreAnimationEnd`，应在脱离窗口、取消或再次启动时撤销上一次未完成回调；
     * - 如需彻底隔离跨轮次重叠回调（例如快速脱离重挂载并切换 `animationOnly` 场景），推荐额外实现
     *   [ScopedAutoOpenComponent]，直接调用内核传入的轮次绑定完成回调；
     * - 自定义打开动画进行期间，如需主动撤销打开请调用 [RefreshLayout.closeHeaderOrFooter]（`finishRefresh` /
     *   `finishLoadMore` 用于业务完成或取消内置 `reboundAnimator`）。
     *
     * @param duration 拖拽动画持续时长（ms）
     * @param dragRate 拉拽高度比率（大于等于 `10` 时视为像素值）
     * @param animationOnly `true` 表示仅播放动画、不触发业务回调
     * @return 返回 `true` 表示由组件接管自动打开；返回 `false` 表示使用默认自动打开动画
     */
    fun autoOpen(duration: Int, dragRate: Float, animationOnly: Boolean): Boolean
}
