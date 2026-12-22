package com.scwang.smart.refresh.layout.observer

/**
 * 独立观察者或业务请求处理器的注销句柄。
 *
 * [dispose] 幂等且可重复安全调用，支持在回调分发过程中注销自身或其他观察者，
 * 不会影响同布局上其他观察者或传统 `setOnMultiListener` / `setOnRefreshListener` 监听器。
 */
fun interface RefreshObserverHandle {

    /** 注销当前绑定关系；多次调用为安全空操作。 */
    fun dispose()
}
