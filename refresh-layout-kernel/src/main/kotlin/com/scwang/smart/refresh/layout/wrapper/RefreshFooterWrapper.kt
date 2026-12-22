package com.scwang.smart.refresh.layout.wrapper

import android.annotation.SuppressLint
import android.view.View
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.simple.SimpleComponent

/**
 * 上拉加载底部视图包装器，将普通 [View] 或已有组件适配为 [RefreshFooter]。
 */
@SuppressLint("ViewConstructor")
open class RefreshFooterWrapper(wrapper: View) : SimpleComponent(wrapper), RefreshFooter
