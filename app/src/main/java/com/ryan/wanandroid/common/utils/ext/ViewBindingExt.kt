package com.ryan.wanandroid.common.utils.ext


import android.view.LayoutInflater
import androidx.activity.ComponentActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.viewbinding.ViewBinding
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

inline fun <V : ViewBinding> ComponentActivity.viewBinding(
    crossinline inflater: (LayoutInflater) -> V
) = lazy(LazyThreadSafetyMode.NONE) { inflater(layoutInflater) }


/**
 * ViewBinding 属性委托 —— inflate 模式
 *
 * 专为 [com.ryan.droidlab.common.base.LazyFragment]（ViewPager 复用 rootView）场景设计，解决以下问题：
 * 1. **防止重复 inflate**：rootView 复用时直接返回已有 binding，不重新 inflate；
 * 2. **生命周期安全**：viewLifecycleOwner 销毁时清空 binding 引用，防止内存泄漏；
 * 3. **多次 viewLifecycle 兼容**：每次新的 viewLifecycleOwner 创建后重新注册观察者。
 *
 * 使用示例：
 * ```kotlin
 * class BookFragment : BaseFragment() {
 *     override val binding by viewBinding(FragmentBookBinding::inflate)
 * }
 * ```
 */
class FragmentInflateBindingDelegate<VB : ViewBinding>(
    private val inflate: (LayoutInflater) -> VB
) : ReadOnlyProperty<Fragment, VB> {

    private var binding: VB? = null

    /**
     * 每次访问 binding 时：
     * 1. 已有 binding → 直接复用（ViewPager 滑回场景）；
     * 2. 无 binding → inflate 新实例，注册生命周期观察，完成初始化。
     */
    override fun getValue(thisRef: Fragment, property: KProperty<*>): VB {
        binding?.let { return it }

        check(thisRef.isAdded) {
            "Cannot access '${property.name}': Fragment is not attached. " +
                    "Make sure you access binding only after onAttach() and before onDetach()."
        }

        return inflate(thisRef.layoutInflater).also { vb ->
            binding = vb
            // 监听 viewLifecycleOwner（非 Fragment 本身的 lifecycle），
            // viewLifecycle 销毁时清空引用，防止持有已销毁视图
            thisRef.viewLifecycleOwnerLiveData.observe(thisRef) { viewLifecycleOwner ->
                viewLifecycleOwner?.lifecycle?.addObserver(object : DefaultLifecycleObserver {
                    override fun onDestroy(owner: LifecycleOwner) {
                        // binding 置空，下次访问时重新判断（LazyFragment 会复用 rootView，
                        // 所以通常不会触发重新 inflate，而是由 BaseFragment.onCreateView 控制）
                        binding = null
                    }
                })
            }
        }
    }
}

/**
 * 扩展函数：简化委托创建
 *
 * 用法：`override val binding by viewBinding(FragmentBookBinding::inflate)`
 */
fun <VB : ViewBinding> Fragment.viewBinding(
    inflate: (LayoutInflater) -> VB
): ReadOnlyProperty<Fragment, VB> = FragmentInflateBindingDelegate(inflate)