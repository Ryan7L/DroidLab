package per.goweii.refactory.base

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.viewbinding.ViewBinding

/**
 * ViewBinding DialogFragment 基类，自动在 onDestroyView 中置空引用避免视图内存泄漏。
 */
abstract class BaseBindingDialogFragment<VB : ViewBinding>(
    private val inflate: (LayoutInflater, ViewGroup?, Boolean) -> VB,
) : BaseDialogFragment() {

    private var _binding: VB? = null

    /** 当前弹窗的 ViewBinding，仅在 `onCreateView` 至 `onDestroyView` 期间可访问。 */
    protected val binding: VB
        get() = checkNotNull(_binding) {
            "Binding is only valid between onCreateView and onDestroyView in ${this::class.java.simpleName}."
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = inflate(inflater, container, false)
        return binding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
