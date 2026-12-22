package com.scwang.smart.refresh.layout.internal

import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.observer.RefreshDirection
import com.scwang.smart.refresh.layout.observer.RefreshObserverHandle
import com.scwang.smart.refresh.layout.observer.RefreshRequest
import com.scwang.smart.refresh.layout.observer.RefreshSnapshot

/**
 * [com.scwang.smart.refresh.layout.SmartRefreshLayout] 的独立观察者与单所有权业务请求注册表。
 *
 * 1. 状态/快照/离窗观察者支持多订阅、幂等注销及分发期间安全移除，与传统单监听器互不干扰；
 * 2. 业务请求处理器按方向强制单所有权，重复绑定显式抛出 [IllegalStateException]；
 * 3. 无订阅者时零分配、零快照采样，不改变 `isEnableRefreshOrLoadMore` 的调用次数。
 */
internal class RefreshObserverRegistry {

    /** 状态变化观察者节点，通过 [active] 在迭代期间安全过滤已注销订阅 */
    private class StateObserverNode(
        val observer: (RefreshState, RefreshState) -> Unit,
    ) {
        var active: Boolean = true
    }

    /** 快照观察者节点，独立记录每个订阅者的 [lastDelivered] 以按订阅者维度去重 */
    private class SnapshotObserverNode(
        val observer: (RefreshSnapshot) -> Unit,
    ) {
        var active: Boolean = true
        var lastDelivered: RefreshSnapshot? = null
    }

    /** 离窗观察者节点 */
    private class DetachObserverNode(
        val observer: () -> Unit,
    ) {
        var active: Boolean = true
    }

    private val stateObservers = ArrayList<StateObserverNode>(2)
    private val snapshotObservers = ArrayList<SnapshotObserverNode>(2)
    private val detachObservers = ArrayList<DetachObserverNode>(2)

    /** 防止快照分发重入导致栈溢出或乱序的互斥与待重试标记 */
    private var dispatchingSnapshot: Boolean = false
    private var snapshotDispatchPending: Boolean = false

    /** 按方向单所有权绑定的业务请求处理器 */
    private var refreshRequestHandler: ((RefreshRequest) -> Unit)? = null
    private var loadMoreRequestHandler: ((RefreshRequest) -> Unit)? = null

    /** 当前是否存在已绑定的下拉刷新业务请求处理器 */
    val hasRefreshRequestHandler: Boolean
        get() = refreshRequestHandler != null

    /** 当前是否存在已绑定的上拉加载业务请求处理器 */
    val hasLoadMoreRequestHandler: Boolean
        get() = loadMoreRequestHandler != null

    /** 当前是否存在已注册的快照观察者 */
    val hasSnapshotObservers: Boolean
        get() = snapshotObservers.isNotEmpty()

    /** 注册状态变化观察者，返回幂等注销句柄 */
    fun addStateObserver(
        observer: (oldState: RefreshState, newState: RefreshState) -> Unit,
    ): RefreshObserverHandle {
        val node = StateObserverNode(observer)
        stateObservers.add(node)
        return RefreshObserverHandle {
            if (node.active) {
                node.active = false
                stateObservers.remove(node)
            }
        }
    }

    /**
     * 注册快照观察者并记录其初始基线快照，返回幂等注销句柄。
     *
     * 仅在 [emitImmediately] 为 `true` 时立即回调当前快照，且不影响其他观察者的去重状态。
     */
    fun addSnapshotObserver(
        emitImmediately: Boolean,
        snapshotProvider: () -> RefreshSnapshot,
        observer: (RefreshSnapshot) -> Unit,
    ): RefreshObserverHandle {
        val node = SnapshotObserverNode(observer)
        snapshotObservers.add(node)
        val initialSnapshot = snapshotProvider()
        node.lastDelivered = initialSnapshot
        if (emitImmediately && node.active) {
            observer(initialSnapshot)
        }
        return RefreshObserverHandle {
            if (node.active) {
                node.active = false
                snapshotObservers.remove(node)
            }
        }
    }

    /** 注册脱离窗口观察者，返回幂等注销句柄 */
    fun addDetachObserver(observer: () -> Unit): RefreshObserverHandle {
        val node = DetachObserverNode(observer)
        detachObservers.add(node)
        return RefreshObserverHandle {
            if (node.active) {
                node.active = false
                detachObservers.remove(node)
            }
        }
    }

    /**
     * 按方向绑定唯一业务请求处理器；若目标方向已存在未注销绑定则抛出 [IllegalStateException]。
     */
    fun bindRequestHandler(
        handleRefresh: Boolean = true,
        handleLoadMore: Boolean = true,
        handler: (RefreshRequest) -> Unit,
    ): RefreshObserverHandle {
        require(handleRefresh || handleLoadMore) {
            "At least one of handleRefresh or handleLoadMore must be true."
        }
        check(!handleRefresh || refreshRequestHandler == null) {
            "A refresh request handler is already bound to this SmartRefreshLayout. Dispose the previous binding first."
        }
        check(!handleLoadMore || loadMoreRequestHandler == null) {
            "A load-more request handler is already bound to this SmartRefreshLayout. Dispose the previous binding first."
        }
        if (handleRefresh) {
            refreshRequestHandler = handler
        }
        if (handleLoadMore) {
            loadMoreRequestHandler = handler
        }
        var disposed = false
        return RefreshObserverHandle {
            if (!disposed) {
                disposed = true
                // 校验引用一致，防止旧句柄误清后续新绑定的处理器
                if (handleRefresh && refreshRequestHandler === handler) {
                    refreshRequestHandler = null
                }
                if (handleLoadMore && loadMoreRequestHandler === handler) {
                    loadMoreRequestHandler = null
                }
            }
        }
    }

    /** 向全部活跃状态观察者分发状态变更（单订阅零拷贝，多订阅拷贝快照防并发修改） */
    fun dispatchStateChanged(oldState: RefreshState, newState: RefreshState) {
        val size = stateObservers.size
        if (size == 0) {
            return
        }
        if (size == 1) {
            val node = stateObservers[0]
            if (node.active) {
                node.observer(oldState, newState)
            }
            return
        }
        val nodesCopy = stateObservers.toTypedArray()
        for (node in nodesCopy) {
            if (node.active) {
                node.observer(oldState, newState)
            }
        }
    }

    /**
     * 按各观察者上次已投递快照独立去重并分发最新快照。
     *
     * 重入保护：回调期间若触发重入，先标记 [snapshotDispatchPending]；
     * 回调返回后再比对当前快照，若仍等于本轮 `latestSnapshot`（如同值重复设置或同步 A->B->A 往返），
     * 直接继续分发其余观察者而不重启循环；仅当快照确实变化时才中断本轮并重新采样。
     */
    fun dispatchSnapshotIfChanged(snapshotProvider: () -> RefreshSnapshot) {
        if (snapshotObservers.isEmpty()) {
            return
        }
        if (dispatchingSnapshot) {
            snapshotDispatchPending = true
            return
        }
        dispatchingSnapshot = true
        try {
            do {
                snapshotDispatchPending = false
                val size = snapshotObservers.size
                if (size == 0) {
                    break
                }
                val latestSnapshot = snapshotProvider()
                if (size == 1) {
                    val node = snapshotObservers[0]
                    if (node.active && node.lastDelivered != latestSnapshot) {
                        node.lastDelivered = latestSnapshot
                        node.observer(latestSnapshot)
                    }
                } else {
                    val nodesCopy = snapshotObservers.toTypedArray()
                    for (node in nodesCopy) {
                        if (!node.active || node.lastDelivered == latestSnapshot) {
                            continue
                        }
                        node.lastDelivered = latestSnapshot
                        node.observer(latestSnapshot)
                        if (snapshotDispatchPending) {
                            if (snapshotProvider() != latestSnapshot) {
                                break
                            }
                            snapshotDispatchPending = false
                        }
                    }
                }
            } while (snapshotDispatchPending)
        } finally {
            dispatchingSnapshot = false
            snapshotDispatchPending = false
        }
    }

    /** 向全部活跃离窗观察者分发脱离窗口事件 */
    fun dispatchDetachedFromWindow() {
        val size = detachObservers.size
        if (size == 0) {
            return
        }
        if (size == 1) {
            val node = detachObservers[0]
            if (node.active) {
                node.observer()
            }
            return
        }
        val nodesCopy = detachObservers.toTypedArray()
        for (node in nodesCopy) {
            if (node.active) {
                node.observer()
            }
        }
    }

    /**
     * 向对应方向唯一业务请求处理器派发请求；若该方向未绑定处理器则返回 `false`。
     */
    fun dispatchRequest(request: RefreshRequest): Boolean {
        val handler = when (request.direction) {
            RefreshDirection.REFRESH -> refreshRequestHandler
            RefreshDirection.LOAD_MORE -> loadMoreRequestHandler
        } ?: return false
        handler.invoke(request)
        return true
    }
}
