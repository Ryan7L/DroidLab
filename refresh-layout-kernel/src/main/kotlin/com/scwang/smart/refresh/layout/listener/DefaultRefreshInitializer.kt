package com.scwang.smart.refresh.layout.listener

import android.content.Context
import com.scwang.smart.refresh.layout.api.RefreshLayout

/**
 * 全局默认刷新布局初始化器，在每个 `SmartRefreshLayout` 构造阶段统一配置默认属性。
 */
fun interface DefaultRefreshInitializer {
    /**
     * 初始化 [layout] 的全局默认配置。
     */
    fun initialize(context: Context, layout: RefreshLayout)
}
