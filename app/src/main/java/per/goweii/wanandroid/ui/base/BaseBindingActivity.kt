package per.goweii.wanandroid.ui.base

import android.view.LayoutInflater
import android.view.View
import androidx.viewbinding.ViewBinding

/**
 * ViewBinding Activity 基类，继承自 [BaseActivity] 复用主题与 Edge-to-Edge 能力。
 * 通过构造 Lambda 传入 `ActivityXxxBinding::inflate`，避免反射开销且兼容 R8 混淆。
 */
abstract class BaseBindingActivity<VB : ViewBinding>(
    private val inflate: (LayoutInflater) -> VB,
) : BaseActivity() {

    /** 当前页面的 ViewBinding 实例，在 [setupContentView] 阶段完成初始化。 */
    protected lateinit var binding: VB
        private set

    override fun setupContentView() {
        binding = inflate(layoutInflater)
        setContentView(binding.root)
    }

    override fun resolveInsetsRootView(): View = binding.root
}
