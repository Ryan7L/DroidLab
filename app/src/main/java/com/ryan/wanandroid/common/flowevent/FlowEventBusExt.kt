package com.ryan.wanandroid.common.flowevent

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch


// ─────────────────────────────────────────────────────────────────────────────
// 1. LifecycleOwner 扩展（Activity / Fragment）
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 在 LifecycleOwner 中安全收集 Flow 事件。
 *
 * - 在 [state]（默认 STARTED）时激活，低于此状态自动暂停，销毁时自动取消。
 * - [onError] 捕获收集过程中的异常，默认只打日志。
 * - [dispatcher] 指定运行线程，默认主线程。
 *
 * 示例：
 * ```kotlin
 * collectOn(LoginEventBus.on<LoginEvent.NotLogin>()) {
 *     navigateToLogin()
 * }
 * ```
 */
fun <T> LifecycleOwner.collectOn(
    flow: Flow<T>,
    state: Lifecycle.State = Lifecycle.State.STARTED,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    onError: (Throwable) -> Unit = { it.printStackTrace() },
    action: suspend (T) -> Unit
): Job = lifecycleScope.launch {
    repeatOnLifecycle(state) {
        flow
            .flowOn(dispatcher)
            .catch { onError(it) }
            .collect { action(it) }
    }
}

/**
 * 直接从 Bus 按类型订阅的快捷方式。
 *
 * 示例：
 * ```kotlin
 * collectEvent<LoginEvent.NotLogin>(LoginEventBus) {
 *     navigateToLogin()
 * }
 * ```
 */
inline fun <reified T : Any> LifecycleOwner.collectEvent(
    bus: FlowEventBus<in T>,
    state: Lifecycle.State = Lifecycle.State.STARTED,
    noinline onError: (Throwable) -> Unit = { it.printStackTrace() },
    noinline action: suspend (T) -> Unit
): Job = collectOn(bus.on<T>(), state, onError = onError, action = action)


// ─────────────────────────────────────────────────────────────────────────────
// 2. ViewModel 扩展
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 在 ViewModel 中收集 Flow 事件。
 * ViewModel 销毁时自动取消，无需手动管理 Job。
 *
 * 示例：
 * ```kotlin
 * class MainViewModel : ViewModel() {
 *     init {
 *         collectEvent<LoginEvent.NotLogin>(LoginEventBus) {
 *             handleNotLogin()
 *         }
 *     }
 * }
 * ```
 */
fun <T> ViewModel.collectOn(
    flow: Flow<T>,
    dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    onError: (Throwable) -> Unit = { it.printStackTrace() },
    action: suspend (T) -> Unit
): Job = viewModelScope.launch {
    flow
        .flowOn(dispatcher)
        .catch { onError(it) }
        .collect { action(it) }
}

inline fun <reified T : Any> ViewModel.collectEvent(
    bus: FlowEventBus<in T>,
    noinline onError: (Throwable) -> Unit = { it.printStackTrace() },
    noinline action: suspend (T) -> Unit
): Job = collectOn(bus.on<T>(), onError = onError, action = action)


// ─────────────────────────────────────────────────────────────────────────────
// 3. FlowBusRegistry 全局注册表快捷扩展
// ─────────────────────────────────────────────────────────────────────────────

/** Activity / Fragment 中直接按类型订阅全局注册表 */
inline fun <reified T : Any> LifecycleOwner.collectGlobalEvent(
    state: Lifecycle.State = Lifecycle.State.STARTED,
    sticky: Boolean = false,
    noinline onError: (Throwable) -> Unit = { it.printStackTrace() },
    noinline action: suspend (T) -> Unit
): Job = collectOn(
    flow = FlowBusRegistry.on<T>(sticky),
    state = state,
    onError = onError,
    action = action
)

/** ViewModel 中直接按类型订阅全局注册表 */
inline fun <reified T : Any> ViewModel.collectGlobalEvent(
    sticky: Boolean = false,
    noinline onError: (Throwable) -> Unit = { it.printStackTrace() },
    noinline action: suspend (T) -> Unit
): Job = collectOn(
    flow = FlowBusRegistry.on<T>(sticky),
    onError = onError,
    action = action
)