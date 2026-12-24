package per.goweii.wanandroid.core.ext

import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * 在 STARTED 生命周期状态下安全收集 Flow。
 */
fun <T> LifecycleOwner.collectWhenStarted(
    flow: Flow<T>,
    action: suspend (T) -> Unit,
): Job = lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        flow.collect { action(it) }
    }
}

/**
 * 在 STARTED 生命周期状态下安全收集 Flow 最新值（适用于高频状态更新）。
 */
fun <T> LifecycleOwner.collectLatestWhenStarted(
    flow: Flow<T>,
    action: suspend (T) -> Unit,
): Job = lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        flow.collectLatest { action(it) }
    }
}

/**
 * Fragment 专用重载：自动绑定 viewLifecycleOwner，防止视图销毁后继续收集或内存泄漏。
 */
fun <T> Fragment.collectWhenStarted(
    flow: Flow<T>,
    action: suspend (T) -> Unit,
): Job = viewLifecycleOwner.collectWhenStarted(flow, action)

/**
 * Fragment 专用重载：自动绑定 viewLifecycleOwner 收集最新值。
 */
fun <T> Fragment.collectLatestWhenStarted(
    flow: Flow<T>,
    action: suspend (T) -> Unit,
): Job = viewLifecycleOwner.collectLatestWhenStarted(flow, action)
