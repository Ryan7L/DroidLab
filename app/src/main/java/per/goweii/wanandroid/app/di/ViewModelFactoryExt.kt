package per.goweii.wanandroid.app.di

import android.content.Context
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import per.goweii.wanandroid.app.WanApp

/**
 * 便捷获取全局手动 DI 容器 [AppContainer]。
 */
val Context.appContainer: AppContainer
    get() = (applicationContext as WanApp).appContainer

/**
 * Fragment 便捷获取全局手动 DI 容器 [AppContainer]。
 */
val Fragment.appContainer: AppContainer
    get() = requireContext().appContainer

/**
 * 轻量构造 [ViewModelProvider.Factory]，配合 `by viewModels { viewModelFactory { ... } }` 使用。
 */
inline fun <reified VM : ViewModel> viewModelFactory(
    crossinline creator: () -> VM,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(VM::class.java)) {
            "Unknown ViewModel class: ${modelClass.name}, expected ${VM::class.java.name}"
        }
        return creator() as T
    }
}
