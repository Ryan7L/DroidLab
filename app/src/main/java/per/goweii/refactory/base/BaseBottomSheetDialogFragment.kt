package per.goweii.refactory.base

import android.os.Bundle
import android.view.View
import androidx.annotation.LayoutRes
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * Material 3 BottomSheetDialogFragment 基础类（无 ViewBinding 依赖）。
 * 需要 ViewBinding 的底部弹层请继承 [BaseBindingBottomSheetDialogFragment]。
 */
abstract class BaseBottomSheetDialogFragment(
    @LayoutRes contentLayoutId: Int = 0,
) : BottomSheetDialogFragment(contentLayoutId) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        applyInsets()
        initView(savedInstanceState)
        observeState()
        loadData()
    }

    /** 底部弹层系统栏与软键盘 Insets 适配入口。 */
    protected open fun applyInsets() = Unit

    /** 初始化底部弹层控件与点击监听。 */
    protected open fun initView(savedInstanceState: Bundle?) = Unit

    /** 订阅底部弹层关联的状态流。 */
    protected open fun observeState() = Unit

    /** 触发底部弹层所需数据加载。 */
    protected open fun loadData() = Unit
}
