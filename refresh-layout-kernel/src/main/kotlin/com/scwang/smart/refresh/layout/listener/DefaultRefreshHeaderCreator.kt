package com.scwang.smart.refresh.layout.listener

import android.content.Context
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout

/**
 * 全局默认 Header 创建器。
 */
fun interface DefaultRefreshHeaderCreator {
    /**
     * 创建默认的 [RefreshHeader] 实例，可返回 `null`。
     */
    fun createRefreshHeader(context: Context, layout: RefreshLayout): RefreshHeader?
}
