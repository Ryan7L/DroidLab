package per.goweii.wanandroid.ui.base

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.viewbinding.ViewBinding
import per.goweii.wanandroid.core.ext.applySystemBarsPadding

/**
 * ViewBinding DialogFragment 基类，自动在 onDestroyView 中置空引用避免视图内存泄漏。
 * 当子类声明 `centerInWindow = true` 时，自动以透明全屏 [FrameLayout] 包裹内容视图，
 * 保留 XML 根节点的 `layout_margin` / `layout_gravity` 并支持安全区避让与点击外部关闭。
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
        if (!centerInWindow) {
            _binding = inflate(inflater, container, false)
            return binding.root
        }
        val backdrop = FrameLayout(inflater.context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setOnClickListener {
                if (isCancelable) {
                    dismissAllowingStateLoss()
                }
            }
            applySystemBarsPadding(left = true, top = true, right = true, bottom = true)
        }
        val contentBinding = inflate(inflater, backdrop, false)
        _binding = contentBinding
        val contentRoot = contentBinding.root
        contentRoot.isClickable = true
        val lp = (contentRoot.layoutParams as? FrameLayout.LayoutParams)
            ?: FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        if (lp.gravity == FrameLayout.LayoutParams.UNSPECIFIED_GRAVITY) {
            lp.gravity = Gravity.CENTER
        }
        backdrop.addView(contentRoot, lp)
        return backdrop
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
