package per.goweii.wanandroid.ui.base

import android.os.Bundle
import android.view.View
import androidx.annotation.LayoutRes
import androidx.fragment.app.Fragment

/**
 * Fragment 基础类（无 ViewBinding 依赖）。
 * 统一标准初始化流程；需要 ViewBinding 的页面请继承 [BaseBindingFragment]。
 */
abstract class BaseFragment(
    @LayoutRes contentLayoutId: Int = 0,
) : Fragment(contentLayoutId) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        applyInsets()
        initView(savedInstanceState)
        observeState()
        loadData()
    }

    /** Edge-to-Edge 系统栏与刘海 Insets 适配入口，在 [onViewCreated] 最先执行。 */
    protected open fun applyInsets() = Unit

    /** 初始化控件、适配器与交互监听。 */
    protected open fun initView(savedInstanceState: Bundle?) = Unit

    /** 订阅 ViewModel 状态流（建议配合 `viewLifecycleOwner.repeatOnLifecycle`）。 */
    protected open fun observeState() = Unit

    /**
     * 触发页面数据加载。注意视图重建也会重走 onViewCreated，建议在 ViewModel 内部判重或使用 StateFlow 缓存。
     */
    protected open fun loadData() = Unit
}
