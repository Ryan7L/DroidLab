package per.goweii.refactory.base

import android.os.Bundle
import android.view.View
import androidx.annotation.LayoutRes
import androidx.fragment.app.DialogFragment

/**
 * DialogFragment 基础类（无 ViewBinding 依赖），适用于直接构建 MaterialAlertDialog 或简单布局弹窗。
 * 需要 ViewBinding 的弹窗请继承 [BaseBindingDialogFragment]。
 */
abstract class BaseDialogFragment(
    @LayoutRes contentLayoutId: Int = 0,
) : DialogFragment(contentLayoutId) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initView(savedInstanceState)
        observeState()
        loadData()
    }

    /** 初始化弹窗控件与点击监听。 */
    protected open fun initView(savedInstanceState: Bundle?) = Unit

    /** 订阅弹窗关联的状态流。 */
    protected open fun observeState() = Unit

    /** 触发弹窗所需数据加载。 */
    protected open fun loadData() = Unit
}
