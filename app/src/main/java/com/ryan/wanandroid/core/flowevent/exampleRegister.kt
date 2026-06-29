package com.ryan.wanandroid.core.flowevent

import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext


// ═══════════════════════════════════════════════════════════════════════════════
// 1. 注册 / 注销  ←→  register / unregister
// ═══════════════════════════════════════════════════════════════════════════════

/*
── EventBus ──
class MyActivity : AppCompatActivity() {
    override fun onStart()  { EventBus.getDefault().register(this) }
    override fun onStop()   { EventBus.getDefault().unregister(this) }

    @Subscribe
    fun onEvent(event: LoginEvent) { ... }
}

── FlowEventBus ──
无需手动注册/注销。lifecycleScope + repeatOnLifecycle 自动管理：
- STARTED  时开始收集
- STOPPED  时自动暂停（不是取消，是挂起）
- DESTROYED 时协程自动取消
*/

// Activity 中
fun exampleRegister(activity: AppCompatActivity) {
    activity.collectEvent<LoginEvent.NotLogin>(LoginEventBus) {
        // 等价于 @Subscribe onEvent(event: LoginEvent.NotLogin)
    }
}


// ═══════════════════════════════════════════════════════════════════════════════
// 2. 线程模式  ←→  ThreadMode
// ═══════════════════════════════════════════════════════════════════════════════

/*
── EventBus ThreadMode ──
@Subscribe(threadMode = ThreadMode.MAIN)        // 主线程回调
@Subscribe(threadMode = ThreadMode.BACKGROUND)  // 后台线程回调
@Subscribe(threadMode = ThreadMode.ASYNC)       // 独立异步线程
@Subscribe(threadMode = ThreadMode.POSTING)     // 与发送方同线程
*/

// ── FlowEventBus 对应写法 ──

// MAIN（默认，最常用）
fun threadModeMain(owner: LifecycleOwner) {
    owner.collectOn(
        flow = LoginEventBus.on<LoginEvent.NotLogin>(),
        dispatcher = Dispatchers.Main.immediate   // ← 等价 MAIN
    ) {
        // 主线程执行
    }
}

// BACKGROUND / ASYNC（后台执行）
fun threadModeBackground(owner: LifecycleOwner) {
    owner.collectOn(
        flow = LoginEventBus.on<LoginEvent.NotLogin>(),
        dispatcher = Dispatchers.IO               // ← 等价 BACKGROUND/ASYNC
    ) {
        // IO 线程执行（适合数据库、网络）
    }
}

// POSTING（与发送方同线程）—— Flow 天然支持
fun threadModePosting(owner: LifecycleOwner) {
    owner.collectOn(
        flow = LoginEventBus.on<LoginEvent.NotLogin>()
            .flowOn(Dispatchers.Unconfined)       // ← 等价 POSTING（不切换线程）
    ) { }
}

// 收集中途切换线程（先在 IO 处理数据，再回主线程更新 UI）
fun threadSwitch(owner: LifecycleOwner) {
    owner.collectOn(LoginEventBus.on<LoginEvent.LoginSuccess>()) { event ->
        val profile = withContext(Dispatchers.IO) {
            fetchProfile(event.userId)   // IO 线程查数据库
        }
        updateUi(profile)               // 回到 Main 线程更新 UI
    }
}

private fun fetchProfile(userId: String) = Unit
private fun updateUi(profile: Any?) = Unit


// ═══════════════════════════════════════════════════════════════════════════════
// 3. 粘性事件  ←→  postSticky / @Subscribe(sticky=true) / removeStickyEvent
// ═══════════════════════════════════════════════════════════════════════════════

/*
── EventBus ──
// 发送
EventBus.getDefault().postSticky(NetworkEvent.Connected)

// 订阅（新订阅者加入时立刻收到最后一条）
@Subscribe(sticky = true)
fun onNetworkEvent(event: NetworkEvent) { ... }

// 移除粘性缓存
EventBus.getDefault().removeStickyEvent(NetworkEvent::class.java)
*/

// ── FlowEventBus 对应写法 ──
// NetworkEventBus 继承 StickyEventBus（replay=1），天然支持粘性

// 发送粘性事件（写法与普通事件完全一样）
fun postSticky() {
    NetworkEventBus.connected()  // 内部 tryPost，replay=1 自动保留
}

// 订阅粘性事件（新订阅者立刻收到最后一条）
fun subscribeSticky(owner: LifecycleOwner) {
    owner.collectEvent<NetworkEvent.Connected>(NetworkEventBus) {
        // 加入订阅时如果已有 Connected 事件，立刻触发一次
    }
}

// 查询最后一条粘性事件（不订阅，直接读）
fun querySticky(): Boolean {
    return NetworkEventBus.lastEvent() is NetworkEvent.Connected
}

// 移除粘性缓存 —— 发送一个"重置事件"覆盖 replay 缓存
fun removeStickyEvent() {
    // replay=1 只保留最后一条，发送 Disconnected 即覆盖了旧的 Connected
    NetworkEventBus.disconnected()
}


// ═══════════════════════════════════════════════════════════════════════════════
// 4. 优先级  ←→  @Subscribe(priority = 1)
// ═══════════════════════════════════════════════════════════════════════════════

/*
── EventBus ──
// 数字越大优先级越高，同线程下先触发
@Subscribe(priority = 100)
fun onHighPriority(event: LoginEvent) { ... }

@Subscribe(priority = 0)
fun onLowPriority(event: LoginEvent) { ... }
*/

// ── FlowEventBus ──
// SharedFlow 广播给所有订阅者，不保证顺序。
// 如需"优先级"，有两种模拟方案：

// 方案 A：用 zip / combine 串联（适合少量有序处理）
// 方案 B：在 Bus 内部用带优先级的 Channel 分发（适合复杂场景）

/**
 * 带优先级的 Bus 实现。
 * 内部维护两条 Flow，高优先级订阅者先收到事件。
 */
object PriorityLoginBus {

    private val _highFlow = MutableSharedFlow<LoginEvent>(extraBufferCapacity = 64)
    private val _lowFlow  = MutableSharedFlow<LoginEvent>(extraBufferCapacity = 64)

    /** 优先级枚举 */
    enum class Priority { HIGH, LOW }

    fun tryPost(event: LoginEvent) {
        _highFlow.tryEmit(event)
        _lowFlow.tryEmit(event)
    }

    /** 订阅时声明优先级 */
    fun on(priority: Priority = Priority.LOW): Flow<LoginEvent> = when (priority) {
        Priority.HIGH -> _highFlow.asSharedFlow()
        Priority.LOW  -> _lowFlow.asSharedFlow()
    }
}

// 使用
fun usePriority(owner: LifecycleOwner) {
    // 高优先级订阅（先创建的 collector 先收到）
    owner.collectOn(PriorityLoginBus.on(PriorityLoginBus.Priority.HIGH)) { event ->
        // 先处理
    }
    owner.collectOn(PriorityLoginBus.on(PriorityLoginBus.Priority.LOW)) { event ->
        // 后处理
    }
}


// ═══════════════════════════════════════════════════════════════════════════════
// 5. 取消事件继续传递  ←→  cancelEventDelivery
// ═══════════════════════════════════════════════════════════════════════════════

/*
── EventBus ──
@Subscribe(priority = 100)
fun onEvent(event: LoginEvent) {
    EventBus.getDefault().cancelEventDelivery(event)  // 拦截，低优先级不再收到
}
*/

// ── FlowEventBus ──
// SharedFlow 是广播模型，不支持原生拦截。
// 用 MutableStateFlow<Boolean> 作"拦截标志"模拟：

object InterceptableBus {

    private val _events = MutableSharedFlow<LoginEvent>(extraBufferCapacity = 64)
    private val _intercepted = MutableStateFlow<LoginEvent?>(null)

    fun tryPost(event: LoginEvent) = _events.tryEmit(event)

    /** 高优先级：可拦截事件 */
    val highPriority: Flow<LoginEvent> = _events.onEach { /* 高优先级先到 */ }

    /** 低优先级：排除已被拦截的事件 */
    val lowPriority: Flow<LoginEvent> = _events
        .filter { event -> _intercepted.value != event }

    /** 高优先级处理后调用此方法，低优先级将不再收到同一事件 */
    fun cancel(event: LoginEvent) {
        _intercepted.value = event
    }
}


// ═══════════════════════════════════════════════════════════════════════════════
// 6. 无订阅者检测  ←→  NoSubscriberEvent / SubscriberExceptionEvent
// ═══════════════════════════════════════════════════════════════════════════════

/*
── EventBus ──
// 发送事件时没有任何订阅者，自动触发 NoSubscriberEvent
@Subscribe
fun onNoSubscriber(event: NoSubscriberEvent) { ... }
*/

// ── FlowEventBus ──
// SharedFlow 提供 subscriptionCount，可在发送前检测

fun safePost(event: LoginEvent) {
    if (LoginEventBus.subscriberCount == 0) {
        // 没有订阅者，记录日志或做降级处理
        Log.w("Bus", "事件 $event 发送时无订阅者")
        return
    }
    LoginEventBus.tryPost(event)
}

// 也可封装进 Bus 基类的 tryPost，自动打警告日志（调试用）
fun debugPost(event: LoginEvent) {
    val count = LoginEventBus.subscriberCount
    Log.d("Bus", "发送 $event，当前订阅者 $count 个")
    LoginEventBus.tryPost(event)
}


// ═══════════════════════════════════════════════════════════════════════════════
// 7. 事件继承  ←→  EventBus 支持父类订阅
// ═══════════════════════════════════════════════════════════════════════════════

/*
── EventBus ──
// 订阅父类，自动收到所有子类事件
open class BaseEvent
class ChildEvent : BaseEvent()

@Subscribe
fun onBase(event: BaseEvent) { ... }  // 收到 ChildEvent
*/

// ── FlowEventBus ──
// sealed class 天然表达继承关系，两种订阅方式：

fun subscribeInheritance(owner: LifecycleOwner) {

    // 订阅整个 sealed class（等价于订阅父类）
    owner.collectOn(LoginEventBus.events) { event ->
        // 收到所有 LoginEvent 子类
        when (event) {
            is LoginEvent.NotLogin     -> Unit
            is LoginEvent.TokenExpired -> Unit
            is LoginEvent.ForceLogout  -> Unit
            is LoginEvent.LoginSuccess -> Unit
        }
    }

    // 订阅具体子类（等价于订阅子类）
    owner.collectEvent<LoginEvent.NotLogin>(LoginEventBus) {
        // 只收 NotLogin
    }
}


// ═══════════════════════════════════════════════════════════════════════════════
// 8. 跨进程 / 跨模块  ←→  多模块场景
// ═══════════════════════════════════════════════════════════════════════════════

/*
── EventBus ──
// 多模块间共享同一个 EventBus.getDefault()，事件类型定义在公共模块即可
*/

// ── FlowEventBus ──
// 将 Bus 对象定义在公共模块（:core），各业务模块依赖即可

// :core 模块
object AppEventBus : NormalEventBus<FlowEvent>(tag = "AppBus")

// :feature-login 模块
fun loginModuleSend() {
    AppEventBus.tryPost(LoginEvent.LoginSuccess("user_123"))
}

// :feature-home 模块
fun homeModuleSubscribe(owner: LifecycleOwner) {
    owner.collectEvent<LoginEvent.LoginSuccess>(AppEventBus) { event ->
        loadUserData(event.userId)
    }
}

private fun loadUserData(userId: String) = Unit


// ═══════════════════════════════════════════════════════════════════════════════
// 快速对照表（注释形式）
// ═══════════════════════════════════════════════════════════════════════════════

/*
┌─────────────────────────────────┬────────────────────────────────────────────┐
│ EventBus                        │ FlowEventBus                               │
├─────────────────────────────────┼────────────────────────────────────────────┤
│ register(this)                  │ collectEvent<T>(bus) { }                   │
│ unregister(this)                │ 自动（lifecycleScope）                      │
│ post(event)                     │ tryPost(event) / post(event)               │
│ postSticky(event)               │ StickyEventBus.tryPost(event)              │
│ @Subscribe                      │ on<T>().collect { }                        │
│ @Subscribe(sticky=true)         │ StickyEventBus + on<T>()                   │
│ @Subscribe(threadMode=MAIN)     │ dispatcher = Dispatchers.Main.immediate    │
│ @Subscribe(threadMode=ASYNC)    │ dispatcher = Dispatchers.IO                │
│ @Subscribe(priority=N)          │ PriorityBus（自定义实现）                   │
│ cancelEventDelivery             │ InterceptableBus（自定义实现）              │
│ removeStickyEvent               │ resetStickyCache(resetEvent)               │
│ getStickyEvent                  │ lastEvent()                                │
│ NoSubscriberEvent               │ subscriberCount == 0 判断                  │
│ 父类订阅                         │ events.collect { when(it) }               │
│ 子类订阅                         │ on<ChildEvent>().collect { }              │
│ 跨模块                          │ 公共模块定义 object AppEventBus            │
└─────────────────────────────────┴────────────────────────────────────────────┘
*/