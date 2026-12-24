package per.goweii.wanandroid.core.event

import androidx.fragment.app.Fragment
import androidx.lifecycle.LifecycleOwner
import per.goweii.wanandroid.core.ext.collectWhenStarted
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

/**
 * 基于 Kotlin Coroutines [MutableSharedFlow] 的类型安全事件总线基类。
 *
 * ### 核心特性
 * - **防静默丢事件**：默认配置 `extraBufferCapacity = 64` + `DROP_OLDEST`，非挂起的 [tryPost] 也能可靠入队。
 * - **类型安全过滤**：通过 `observe<T>()` 仅接收指定子类事件，无需手写 `is` 判断。
 * - **可选粘性事件**：按事件类型隔离 [MutableStateFlow]，支持 [postSticky] / [observeSticky] / [removeSticky]。
 * - **可独立实例化**：单元测试可直接构造独立 `FlowEventBus<AppEvent>()`，避免全局状态串扰。
 */
open class FlowEventBus<E : Any>(
    extraBufferCapacity: Int = DEFAULT_BUFFER_CAPACITY,
    onBufferOverflow: BufferOverflow = BufferOverflow.DROP_OLDEST,
) {
    private val _events = MutableSharedFlow<E>(
        replay = 0,
        extraBufferCapacity = extraBufferCapacity,
        onBufferOverflow = onBufferOverflow,
    )

    /** 全部非粘性事件流（只读） */
    val events: SharedFlow<E> = _events.asSharedFlow()

    /** 当前活跃订阅者数量（便于调试与测试同步） */
    val subscriberCount: StateFlow<Int>
        get() = _events.subscriptionCount

    /** 按事件具体类型隔离的粘性事件槽位 */
    private val stickyStore = ConcurrentHashMap<KClass<out E>, MutableStateFlow<E?>>()

    /**
     * 挂起式发送事件（在协程内优先使用）。
     */
    suspend fun post(event: E) {
        _events.emit(event)
    }

    /**
     * 非挂起式尝试发送事件（适用于非协程回调，如拦截器或点击监听）。
     *
     * @return 是否成功写入缓冲区或分发给订阅者
     */
    fun tryPost(event: E): Boolean = _events.tryEmit(event)

    /**
     * 订阅指定类型 [T] 的非粘性事件流。
     */
    inline fun <reified T : E> observe(): Flow<T> = events.filterIsInstance()

    /**
     * 发送粘性事件：会保留最新一条该类型事件，后续订阅者通过 [observeSticky] 也能立即收到。
     *
     * 注意：长期共享的领域状态（如登录态、用户资料、主题设置）仍建议优先使用单一数据源 `StateFlow` Repository。
     */
    fun postSticky(event: E) {
        val stickySlot = stickyStore.computeIfAbsent(event::class) { MutableStateFlow(null) }
        stickySlot.value = event
    }

    /**
     * 订阅指定类型 [T] 的粘性事件流（自动过滤 null）。
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : E> observeSticky(eventClass: KClass<T>): Flow<T> {
        val stickySlot = stickyStore.computeIfAbsent(eventClass) { MutableStateFlow(null) }
        return stickySlot.filterNotNull() as Flow<T>
    }

    inline fun <reified T : E> observeSticky(): Flow<T> = observeSticky(T::class)

    /**
     * 同步读取某类粘性事件的最新快照（无则返回 null）。
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : E> getSticky(eventClass: KClass<T>): T? =
        stickyStore[eventClass]?.value as? T

    inline fun <reified T : E> getSticky(): T? = getSticky(T::class)

    /**
     * 移除指定类型的粘性事件，避免后续页面重复消费。
     */
    fun removeSticky(eventClass: KClass<out E>) {
        // 仅置空而不移除槽位，确保已有 observeSticky 订阅者能继续收到后续新事件
        stickyStore[eventClass]?.value = null
    }

    inline fun <reified T : E> removeSticky() = removeSticky(T::class)

    /**
     * 清空全部粘性事件（如退出登录或测试清理）。
     */
    fun clearAllSticky() {
        stickyStore.values.forEach { it.value = null }
        stickyStore.clear()
    }

    companion object {
        const val DEFAULT_BUFFER_CAPACITY = 64
    }
}

/**
 * 应用全局强类型事件总线单例。
 */
object AppEventBus : FlowEventBus<AppEvent>()

/**
 * 在 Activity / LifecycleOwner 的 `STARTED` 生命周期内订阅全局事件（仅前台响应，自动取消防泄漏）。
 */
inline fun <reified T : AppEvent> LifecycleOwner.observeAppEvent(
    crossinline action: suspend (T) -> Unit,
): Job = collectWhenStarted(AppEventBus.observe<T>()) { event ->
    action(event)
}

/**
 * Fragment 专用重载：自动绑定 `viewLifecycleOwner`，防止视图销毁后泄漏。
 */
inline fun <reified T : AppEvent> Fragment.observeAppEvent(
    crossinline action: suspend (T) -> Unit,
): Job = collectWhenStarted(AppEventBus.observe<T>()) { event ->
    action(event)
}

/**
 * 在指定 [CoroutineScope]（推荐 `viewModelScope`）内订阅全局事件。
 *
 * 适用于不能在页面退到后台时漏收的状态同步事件（如 [AppEvent.ArticleCollectChanged]）。
 */
inline fun <reified T : AppEvent> CoroutineScope.observeAppEvent(
    crossinline action: suspend (T) -> Unit,
): Job = launch {
    AppEventBus.observe<T>().collect { event ->
        action(event)
    }
}
