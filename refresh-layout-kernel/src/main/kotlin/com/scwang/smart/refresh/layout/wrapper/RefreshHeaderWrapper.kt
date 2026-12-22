package com.scwang.smart.refresh.layout.wrapper

import android.annotation.SuppressLint
import android.view.View
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.simple.SimpleComponent

/**
 * 刷新头部视图包装器，将普通 [View] 或已有组件适配为 [RefreshHeader]。
 */
@SuppressLint("ViewConstructor")
open class RefreshHeaderWrapper(wrapper: View) : SimpleComponent(wrapper), RefreshHeader
