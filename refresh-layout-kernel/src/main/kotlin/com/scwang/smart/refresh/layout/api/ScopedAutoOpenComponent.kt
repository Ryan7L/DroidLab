package com.scwang.smart.refresh.layout.api

/**
 * 绑定单次自动打开轮次的完成回调。
 *
 * 由内核在调用 [ScopedAutoOpenComponent.autoOpen] 时创建，内部绑定当次的挂载代数、方向、业务轮次与
 * `animationOnly` 语义：
 * - 仅在当前轮次仍然有效且首次调用 [onComplete] 时生效；
 * - 若布局已脱离窗口、重挂载、被取消、已切入新一轮或重复调用，[onComplete] 会被安全忽略，
 *   彻底避免跨轮次重叠回调误触发或吞掉下一轮业务。
 */
fun interface AutoOpenCompleteCallback {

    /** 通知内核本次自动打开动画已完成，进入后续刷新或加载状态流转。 */
    fun onComplete()
}

/**
 * 可选的轮次安全自动打开组件接口（由自定义 [RefreshHeader] 或 [RefreshFooter] 按需实现）。
 *
 * 相比旧版 [RefreshComponent.autoOpen] 依赖全局无状态的 `RefreshKernel.onAutoRefreshAnimationEnd` /
 * `onAutoLoadMoreAnimationEnd`，本接口通过内核每次下发的 [AutoOpenCompleteCallback] 精确标识归属轮次，
 * 避免快速脱离/重挂载或连续重叠动画时的跨轮次串扰；未实现本接口或返回 `false` 时会自动回退到
 * [RefreshComponent.autoOpen]。
 */
interface ScopedAutoOpenComponent {

    /**
     * 使用绑定本轮凭证的 [onComplete] 接管自动打开动画（用于 `autoRefresh` / `autoLoadMore`）。
     *
     * @param duration 拖拽动画持续时长（ms）
     * @param dragRate 拉拽高度比率（大于等于 `10` 时视为像素值）
     * @param animationOnly `true` 表示仅播放动画、不触发业务回调
     * @param onComplete 绑定本轮凭证的单次完成回调，组件动画结束时调用即可
     * @return 返回 `true` 表示组件接管本轮自动打开动画；返回 `false` 则回退到 [RefreshComponent.autoOpen]
     */
    fun autoOpen(
        duration: Int,
        dragRate: Float,
        animationOnly: Boolean,
        onComplete: AutoOpenCompleteCallback,
    ): Boolean
}
