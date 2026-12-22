package com.scwang.smart.refresh.layout.listener

/**
 * 刷新与加载更多组合监听器，同时继承 [OnRefreshListener] 与 [OnLoadMoreListener]。
 */
interface OnRefreshLoadMoreListener : OnRefreshListener, OnLoadMoreListener
