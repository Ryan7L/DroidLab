package com.scwang.smart.refresh.layout.internal

import com.scwang.smart.refresh.layout.constant.RefreshState

/**
 * [com.scwang.smart.refresh.layout.SmartRefreshLayout] 的无状态核心状态机决策器。
 *
 * 集中封装 `RefreshKernel.setState` 主/副状态路由、拖动位移阈值判定与松手 `overSpinner` 决策。
 * 返回值仅使用枚举或既有 [RefreshState] 单例，并通过 [ConditionProvider] 保持短路求值，
 * 既避免高频拖动产生额外分配，又严格还原原版 `isEnableRefreshOrLoadMore` 的调用次数与顺序。
 */
internal object RefreshStateMachine {

    /**
     * 按需查询刷新/加载开关状态的零分配提供器；仅在短路条件真正到达对应分支时求值。
     */
    internal interface ConditionProvider {
        fun isRefreshEnabled(): Boolean
        fun isLoadMoreEnabled(): Boolean
    }

    /** `RefreshKernel.setState` 执行动作 */
    internal enum class KernelStateAction {
        /** 状态无需变更 */
        NO_OP,
        /** 直接通知切换主状态 */
        NOTIFY_STATE,
        /** 通知取消态后立即重置回 `None` */
        NOTIFY_AND_RESET_NONE,
        /** 仅更新副状态，避免覆盖当前打开/禁用中的主状态 */
        SET_VICE_STATE,
        /** 当前仍有位移，需动画回弹归零 */
        ANIM_SPINNER_TO_ZERO,
        /** 进入刷新态 */
        ENTER_REFRESHING,
        /** 进入加载态 */
        ENTER_LOADING,
    }

    /** 手势松手 `overSpinner` 执行动作 */
    internal enum class OverSpinnerAction {
        NO_OP,
        ANIM_TO_FLOOR_HEIGHT,
        FINISH_TWO_LEVEL,
        ANIM_TO_HEADER_HEIGHT,
        ANIM_TO_NEGATIVE_FOOTER_HEIGHT,
        ANIM_TO_ZERO,
        SET_PULL_DOWN_CANCELED,
        SET_PULL_UP_CANCELED,
        SET_REFRESHING,
        SET_LOADING,
        SET_TWO_LEVEL_RELEASED,
    }

    /**
     * 决策 `RefreshKernel.setState(targetState)` 应执行的状态切换或回弹动作。
     *
     * 不变式：主状态处于打开态（`isOpening`）或对应方向未启用时，拉动/取消态只能写入副状态，
     * 不得打断正在进行的刷新/加载业务态。
     */
    fun resolveKernelStateAction(
        targetState: RefreshState,
        currentState: RefreshState,
        spinner: Int,
        conditions: ConditionProvider,
        footerFollowNoMoreDataActive: Boolean,
    ): KernelStateAction = when (targetState) {
        RefreshState.None -> when {
            (currentState !== RefreshState.None) && (spinner == 0) -> KernelStateAction.NOTIFY_STATE
            spinner != 0 -> KernelStateAction.ANIM_SPINNER_TO_ZERO
            else -> KernelStateAction.NO_OP
        }

        RefreshState.PullDownToRefresh,
        RefreshState.ReleaseToRefresh,
        RefreshState.ReleaseToTwoLevel,
        RefreshState.RefreshReleased,
        -> if (!currentState.isOpening && conditions.isRefreshEnabled()) {
            KernelStateAction.NOTIFY_STATE
        } else {
            KernelStateAction.SET_VICE_STATE
        }

        RefreshState.PullDownCanceled -> if (!currentState.isOpening && conditions.isRefreshEnabled()) {
            KernelStateAction.NOTIFY_AND_RESET_NONE
        } else {
            KernelStateAction.SET_VICE_STATE
        }

        RefreshState.PullUpToLoad,
        RefreshState.ReleaseToLoad,
        -> if (conditions.isLoadMoreEnabled() &&
            !currentState.isOpening &&
            !currentState.isFinishing &&
            !footerFollowNoMoreDataActive
        ) {
            // 收尾中或“无更多数据跟随”激活时禁止重新进入上拉加载态，只同步副状态
            KernelStateAction.NOTIFY_STATE
        } else {
            KernelStateAction.SET_VICE_STATE
        }

        RefreshState.PullUpCanceled -> if (conditions.isLoadMoreEnabled() &&
            !currentState.isOpening &&
            !footerFollowNoMoreDataActive
        ) {
            KernelStateAction.NOTIFY_AND_RESET_NONE
        } else {
            KernelStateAction.SET_VICE_STATE
        }

        RefreshState.LoadReleased -> if (!currentState.isOpening && conditions.isLoadMoreEnabled()) {
            KernelStateAction.NOTIFY_STATE
        } else {
            KernelStateAction.SET_VICE_STATE
        }

        RefreshState.Refreshing -> KernelStateAction.ENTER_REFRESHING
        RefreshState.Loading -> KernelStateAction.ENTER_LOADING
        else -> KernelStateAction.NOTIFY_STATE
    }

    /**
     * 根据拖动偏移 [spinner] 与触发阈值计算目标拖动状态；无需切换时返回 `null`。
     */
    fun resolveDragStateForSpinner(
        spinner: Int,
        headerTrigger: Float,
        footerTrigger: Float,
        currentState: RefreshState,
        footerNoMoreData: Boolean,
    ): RefreshState? = when {
        spinner > headerTrigger -> {
            // 已达二楼触发态时保持 ReleaseToTwoLevel，避免被降回 ReleaseToRefresh
            if (currentState !== RefreshState.ReleaseToTwoLevel) {
                RefreshState.ReleaseToRefresh
            } else {
                null
            }
        }

        -spinner > footerTrigger && !footerNoMoreData -> RefreshState.ReleaseToLoad
        spinner < 0 && !footerNoMoreData -> RefreshState.PullUpToLoad
        spinner > 0 -> RefreshState.PullDownToRefresh
        else -> null
    }

    /**
     * 决策手势松手（`overSpinner`）后的状态流转或回弹目标位置。
     */
    fun resolveOverSpinnerAction(
        currentState: RefreshState,
        spinner: Int,
        currentVelocity: Int,
        layoutHeight: Int,
        headerHeight: Int,
        footerHeight: Int,
        isBeingDragged: Boolean,
        hasReboundAnimator: Boolean,
        conditions: ConditionProvider,
        footerFollowNoMoreDataActive: Boolean,
    ): OverSpinnerAction = when {
        currentState === RefreshState.TwoLevel -> when {
            // 非快速上甩且仍展开过半时弹回二楼全高，否则在手动拖动松手后关闭二楼
            currentVelocity > -1000 && spinner > layoutHeight / 2 -> OverSpinnerAction.ANIM_TO_FLOOR_HEIGHT
            isBeingDragged -> OverSpinnerAction.FINISH_TWO_LEVEL
            else -> OverSpinnerAction.NO_OP
        }

        currentState === RefreshState.Loading ||
            (footerFollowNoMoreDataActive && spinner < 0 && conditions.isLoadMoreEnabled()) -> when {
            // 加载中/无更多数据跟随超拉回弹至 -footerHeight，反向误拉至顶部则归零
            spinner < -footerHeight -> OverSpinnerAction.ANIM_TO_NEGATIVE_FOOTER_HEIGHT
            spinner > 0 -> OverSpinnerAction.ANIM_TO_ZERO
            else -> OverSpinnerAction.NO_OP
        }

        currentState === RefreshState.Refreshing -> when {
            spinner > headerHeight -> OverSpinnerAction.ANIM_TO_HEADER_HEIGHT
            spinner < 0 -> OverSpinnerAction.ANIM_TO_ZERO
            else -> OverSpinnerAction.NO_OP
        }

        currentState === RefreshState.PullDownToRefresh -> OverSpinnerAction.SET_PULL_DOWN_CANCELED
        currentState === RefreshState.PullUpToLoad -> OverSpinnerAction.SET_PULL_UP_CANCELED
        currentState === RefreshState.ReleaseToRefresh -> OverSpinnerAction.SET_REFRESHING
        currentState === RefreshState.ReleaseToLoad -> OverSpinnerAction.SET_LOADING
        currentState === RefreshState.ReleaseToTwoLevel -> OverSpinnerAction.SET_TWO_LEVEL_RELEASED
        currentState === RefreshState.RefreshReleased -> {
            if (!hasReboundAnimator) OverSpinnerAction.ANIM_TO_HEADER_HEIGHT else OverSpinnerAction.NO_OP
        }

        currentState === RefreshState.LoadReleased -> {
            if (!hasReboundAnimator) OverSpinnerAction.ANIM_TO_NEGATIVE_FOOTER_HEIGHT else OverSpinnerAction.NO_OP
        }

        currentState === RefreshState.LoadFinish -> OverSpinnerAction.NO_OP
        spinner != 0 -> OverSpinnerAction.ANIM_TO_ZERO
        else -> OverSpinnerAction.NO_OP
    }
}
