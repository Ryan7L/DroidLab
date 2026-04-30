# FlowEventBus 使用文档

> 基于 Kotlin Coroutines Flow 的增强型 Android 事件总线，支持优先级调度、三种投递模式、拦截器链与命名作用域。

---

## 目录

1. [架构概览](#1-架构概览)
2. [快速开始](#2-快速开始)
3. [核心模型](#3-核心模型)
4. [发布事件](#4-发布事件)
5. [订阅事件](#5-订阅事件)
6. [拦截器](#6-拦截器)
7. [命名作用域（Scope）](#7-命名作用域scope)
8. [粘性事件管理](#8-粘性事件管理)
9. [事件日志与监控](#9-事件日志与监控)
10. [最佳实践](#10-最佳实践)
11. [Bug 修复说明](#11-bug-修复说明)
12. [API 速查表](#12-api-速查表)

---

## 1. 架构概览

```
publish() / publishSticky() / publishOnce()
        │
        ▼
  enqueue()  ──▶  RealInterceptorChain
                  （Log → Dedup → Filter → Transform → RateLimit → ...）
        │（通过拦截链）
        ▼
  PriorityBlockingQueue（按 EventPriority 排序）
        │（调度协程 take）
        ▼
  dispatchEnvelope()
   ├─ BROADCAST ──▶ MutableSharedFlow（全局广播，replay=0）
   ├─ STICKY    ──▶ MutableSharedFlow per Type（按类型粘性，replay=1）
   └─ UNICAST   ──▶ Channel per Type（单播竞争消费，capacity=128）
```

**核心设计原则：**

- **信封模式（Envelope Pattern）**：业务事件被 `EventEnvelope` 包裹，携带优先级、模式、ID、时间戳等调度元数据，业务层只感知 `payload`。
- **责任链模式（Interceptor Chain）**：参考 OkHttp，所有事件发布前均经过可配置的拦截器链，支持过滤、变换、限流、日志等横切关注点。
- **优先级调度（Priority Dispatch）**：事件通过 `PriorityBlockingQueue` 调度，高优先级事件优先分发，全局总线与每个 Scope 均有独立队列。

---

## 2. 快速开始

### 2.1 定义事件类

```kotlin
// 普通数据类即可，无需继承任何基类
data class UserLoginEvent(val userId: String, val token: String)
data class OrderCreatedEvent(val orderId: String, val amount: Double)
data class AppConfigEvent(val darkMode: Boolean, val language: String)
```

### 2.2 发布事件

```kotlin
// 在协程中（推荐）
class LoginViewModel : ViewModel() {
    fun onLoginSuccess(userId: String, token: String) {
        viewModelScope.launch {
            UserLoginEvent(userId, token).publish()
        }
    }
}
```

### 2.3 订阅事件（Activity / Fragment）

```kotlin
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 生命周期感知订阅，页面销毁时自动取消
        observeEvent<UserLoginEvent> { event ->
            showWelcome(event.userId)
        }
    }
}
```

### 2.4 订阅事件（ViewModel）

```kotlin
class DashboardViewModel : ViewModel() {
    init {
        // 绑定到 viewModelScope，ViewModel 销毁时自动取消
        viewModelScope.collectEvent<OrderCreatedEvent> { event ->
            refreshOrderList()
        }
    }
}
```

---

## 3. 核心模型

### 3.1 EventPriority（事件优先级）

| 枚举值 | level | 推荐使用场景 |
|--------|-------|------------|
| `LOW` | 0 | 后台同步、日志埋点、统计上报 |
| `NORMAL` | 5 | 普通业务事件（**默认值**） |
| `HIGH` | 10 | 用户直接交互（支付、导航、重要通知） |
| `CRITICAL` | 20 | 系统级紧急事件（网络断开、强制登出） |

优先级决定事件在 `PriorityBlockingQueue` 中的出队顺序，**level 越大越先被处理**。

```kotlin
// 高优先级发布示例
NetworkDisconnectedEvent().publish(priority = EventPriority.CRITICAL)
PaymentSuccessEvent(orderId).publish(priority = EventPriority.HIGH)
AnalyticsEvent(action).publish(priority = EventPriority.LOW)
```

### 3.2 DeliveryMode（投递模式）

| 模式 | 底层实现 | 语义 | 适用场景 |
|------|---------|------|---------|
| `BROADCAST` | `SharedFlow(replay=0)` | 所有活跃订阅者均收到，不回放历史 | 登录通知、数据刷新信号 |
| `STICKY` | `SharedFlow(replay=1)` | 新订阅者立即收到最近一条，持续广播 | 全局配置、登录状态、网络状态 |
| `UNICAST` | `Channel(capacity=128)` | 仅一个订阅者消费，FIFO 竞争 | 导航指令、一次性 Toast/Dialog |

### 3.3 EventEnvelope（事件信封）

```kotlin
data class EventEnvelope<out T : Any>(
    val payload: T,               // 业务事件对象
    val priority: EventPriority,  // 调度优先级
    val mode: DeliveryMode,       // 投递模式
    val id: String,               // UUID，用于追踪
    val timestamp: Long,          // 发布时间戳（Unix 毫秒）
    val scope: String?,           // 所属 Scope 名称，null 表示全局
    val tag: String?              // 业务自定义标签（如 "payment"）
)
```

通常业务层无需直接操作 `EventEnvelope`，但当需要读取元数据时，使用 `subscribeEnvelope` 或 `observeEnvelopeEvent`：

```kotlin
observeEnvelopeEvent<PaymentEvent> { envelope ->
    Log.d("Bus", "id=${envelope.id}, priority=${envelope.priority}, tag=${envelope.tag}")
    handlePayment(envelope.payload)
}
```

---

## 4. 发布事件

### 4.1 挂起函数发布（推荐）

```kotlin
// 广播
FlowEventBus.publish(UserLoginEvent("alice", token))
// 粘性广播
FlowEventBus.publishSticky(AppConfigEvent(darkMode = true))
// 单播
FlowEventBus.publishOnce(NavigateToDetailEvent(itemId = 42L))

// 携带优先级和标签
FlowEventBus.publish(PaymentEvent(orderId), priority = EventPriority.HIGH, tag = "payment")
```

### 4.2 扩展函数（语法糖，推荐）

```kotlin
// 在协程中调用，等价于上面的写法
UserLoginEvent("alice", token).publish()
AppConfigEvent(darkMode = true).publishSticky()
NavigateToDetailEvent(itemId = 42L).publishOnce()

// 发布到指定 Scope
PaymentSuccessEvent(orderId).publishToScope("payment")
OrderStatusEvent("processing").publishStickyToScope("order")
```

### 4.3 非挂起发布（适用于 onClick 等非协程场景）

```kotlin
// 方式一：使用 publishSync（需传入 CoroutineScope）
FlowEventBus.publishSync(UserLoginEvent("alice"), scope = viewModelScope)

// 方式二：手动 launch
lifecycleScope.launch {
    UserLoginEvent("alice").publish()
}

// 方式三：ScopedEventBus 的 publishSync（使用 Scope 内部协程）
FlowEventBus.scope("order").publishSync(OrderCreatedEvent(id))
```

---

## 5. 订阅事件

### 5.1 Activity / Fragment（生命周期感知）

```kotlin
class MyFragment : Fragment() {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // 广播订阅（页面不可见时暂停，销毁时取消）
        observeEvent<UserLoginEvent> { event ->
            updateUI(event.userId)
        }

        // 粘性订阅（立即收到最新配置，此后持续更新）
        observeStickyEvent<AppConfigEvent> { config ->
            applyTheme(config.darkMode)
        }

        // 单播订阅（只有一个页面能处理）
        observeOnceEvent<NavigateEvent> { event ->
            findNavController().navigate(event.destination)
        }

        // 指定 Scope 订阅
        observeScopedEvent<OrderUpdatedEvent>("order") { event ->
            refreshOrder(event.orderId)
        }

        // 只在前台（RESUMED）接收
        observeEvent<PlaybackEvent>(Lifecycle.State.RESUMED) { event ->
            mediaPlayer.handleEvent(event)
        }
        
        // 携带元数据订阅
        observeEnvelopeEvent<PaymentEvent> { envelope ->
            analytics.track(envelope.id, envelope.tag)
            processPayment(envelope.payload)
        }
    }
}
```

### 5.2 ViewModel / Repository（CoroutineScope）

```kotlin
class OrderViewModel : ViewModel() {
    init {
        // 广播订阅（含后台，ViewModel 存活期间持续接收）
        viewModelScope.collectEvent<OrderCreatedEvent> { event ->
            loadOrderDetail(event.orderId)
        }

        // 粘性订阅（立即同步状态）
        viewModelScope.collectStickyEvent<NetworkStatusEvent> { status ->
            updateNetworkBanner(status.isConnected)
        }

        // 单播订阅
        viewModelScope.collectOnceEvent<RefreshCommand> {
            fetchLatestData()
        }

        // Scope 订阅
        viewModelScope.collectScopedEvent<PaymentCompletedEvent>("payment") { event ->
            markOrderAsPaid(event.orderId)
        }
    }
}
```

### 5.3 原始 Flow API（完全自定义）

```kotlin
// 获取 Flow 后自行控制生命周期
val job = FlowEventBus.subscribe<UserLoginEvent>()
    .filter { it.userId.isNotEmpty() }         // 额外过滤
    .map { LoginState.LoggedIn(it.userId) }    // 映射转换
    .distinctUntilChanged()                    // 去重
    .onEach { state -> updateUI(state) }
    .launchIn(lifecycleScope)

// 手动取消
job.cancel()
```

---

## 6. 拦截器

拦截器在事件进入 `PriorityBlockingQueue` **之前**执行，可以：过滤（丢弃）、变换（修改）、监控（日志）事件。

### 6.1 内置拦截器

| 拦截器 | order | 功能 |
|--------|-------|------|
| `LoggingInterceptor` | `Int.MIN_VALUE` | 自动记录 PUBLISH / CANCEL 日志（默认已添加） |
| `DeduplicationInterceptor` | 10 | 时间窗口内去重，防止重复事件 |
| `FilterInterceptor` | 20 | 自定义谓词过滤 |
| `TransformInterceptor` | 30 | 变换事件内容（修改 payload/priority/tag 等） |
| `RateLimitInterceptor` | 40 | 每秒最大事件数限流 |

### 6.2 使用内置拦截器

```kotlin
// 去重：300ms 内同类型事件只通过一次
FlowEventBus.addInterceptor(DeduplicationInterceptor(windowMs = 300L))

// 自定义去重粒度（按 payload 内容字段）
FlowEventBus.addInterceptor(object : DeduplicationInterceptor() {
    override fun getDedupeKey(envelope: EventEnvelope<*>): String {
        val payload = envelope.payload
        return if (payload is SearchEvent) "search:${payload.query}"
        else super.getDedupeKey(envelope)
    }
})

// 过滤：只允许 HIGH 及以上优先级事件通过
FlowEventBus.addInterceptor(FilterInterceptor { envelope ->
    envelope.priority.level >= EventPriority.HIGH.level
})

// 变换：为所有支付事件自动附加 tag
FlowEventBus.addInterceptor(TransformInterceptor { envelope ->
    if (envelope.payload is PaymentEvent) envelope.copy(tag = "payment")
    else envelope
})

// 限流：全局最多 50 个事件/秒
FlowEventBus.addInterceptor(RateLimitInterceptor(maxPerSecond = 50))
```

### 6.3 自定义拦截器

```kotlin
class AuthInterceptor : EventInterceptor {
    override val order: Int = 50  // 在内置拦截器之后执行

    override suspend fun intercept(
        envelope: EventEnvelope<*>,
        chain: InterceptorChain
    ): EventEnvelope<*>? {
        // 未登录时拦截需要鉴权的事件
        if (envelope.payload is AuthRequiredEvent && !UserSession.isLoggedIn()) {
            return null  // 返回 null 丢弃事件
        }
        return chain.proceed(envelope)  // 继续传递
    }
}

FlowEventBus.addInterceptor(AuthInterceptor())
```

### 6.4 Scope 内独立拦截器

每个 `ScopedEventBus` 有独立的拦截器链，不影响全局总线：

```kotlin
val orderBus = FlowEventBus.scope("order")

// 只在 order scope 内生效
orderBus.addInterceptor(FilterInterceptor { envelope ->
    envelope.payload is OrderEvent  // 只允许订单相关事件
})
```

### 6.5 移除拦截器

```kotlin
val myInterceptor = FilterInterceptor { ... }
FlowEventBus.addInterceptor(myInterceptor)

// 之后移除
FlowEventBus.removeInterceptor(myInterceptor)
```

---

## 7. 命名作用域（Scope）

Scope 提供完全隔离的子事件总线，适用于模块解耦和生命周期管理。

### 7.1 获取 Scope

```kotlin
// 同名 Scope 全局唯一，computeIfAbsent 原子操作
val orderBus = FlowEventBus.scope("order")
val paymentBus = FlowEventBus.scope("payment")
```

### 7.2 在 Scope 内发布和订阅

```kotlin
// 发布（事件只在 "order" Scope 内分发）
viewModelScope.launch {
    OrderCreatedEvent(orderId = "123").publishToScope("order")
    // 或
    FlowEventBus.scope("order").publish(OrderCreatedEvent(orderId = "123"))
}

// 订阅（只接收 "order" Scope 的事件）
observeScopedEvent<OrderCreatedEvent>("order") { event ->
    showOrderConfirmation(event.orderId)
}

// 粘性订阅
observeScopedStickyEvent<OrderStatusEvent>("order") { status ->
    updateOrderStatusBar(status.status)
}
```

### 7.3 Scope 生命周期管理

```kotlin
class OrderActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 订阅 Scope 事件
        observeScopedEvent<OrderUpdatedEvent>("order") { event -> ... }
    }

    override fun onDestroy() {
        super.onDestroy()
        // 可选：销毁 Scope 释放资源（如此 Scope 不再需要）
        // 注意：observeEvent 系列已绑定生命周期，不销毁 Scope 也不会泄漏
        FlowEventBus.destroyScope("order")
    }
}

// 查看当前活跃 Scope
val scopes: List<String> = FlowEventBus.activeScopes()
```

### 7.4 已销毁 Scope 的处理

```kotlin
val bus = FlowEventBus.scope("temp")
FlowEventBus.destroyScope("temp")

try {
    bus.publish(SomeEvent())  // 抛出 IllegalStateException
} catch (e: IllegalStateException) {
    // "ScopedEventBus[temp] has already been destroyed."
}

// 重新创建同名 Scope（返回全新实例）
val newBus = FlowEventBus.scope("temp")
```

---

## 8. 粘性事件管理

粘性事件（STICKY 模式）让新订阅者能立即收到该类型的最近一条事件，适合"状态同步"场景。

### 8.1 发布粘性事件

```kotlin
// 发布后，所有当前及未来的 subscribeSticky 订阅者都能收到此事件
AppConfigEvent(darkMode = true, language = "zh-CN").publishSticky()

// 带优先级
NetworkStatusEvent(isConnected = false).publishSticky(priority = EventPriority.HIGH)
```

### 8.2 订阅粘性事件

```kotlin
// Fragment 打开时立即获取最新配置（即使配置在 Fragment 创建之前发布）
observeStickyEvent<AppConfigEvent> { config ->
    applyDarkMode(config.darkMode)
    applyLanguage(config.language)
}
```

### 8.3 清除粘性缓存

```kotlin
// 清除全局总线上 AppConfigEvent 的粘性缓存
// 此后新订阅者不再立即收到旧的配置事件
FlowEventBus.clearSticky(AppConfigEvent::class)

// 清除 Scope 内的粘性缓存
FlowEventBus.scope("order").clearSticky(OrderStatusEvent::class)
```

> **注意**：清除操作通过发布内部哨兵值（`StickyCleared`）覆盖旧缓存实现，订阅侧会自动过滤哨兵，业务回调不会被触发。

---

## 9. 事件日志与监控

### 9.1 查看统计数据

```kotlin
val stats = FlowEventBus.logger.stats()
// EventLogStats(published=100, delivered=95, cancelled=5, cancelRate=5.0%, avgDelivery=0.23ms)
Log.d("EventBus", stats.toString())
```

### 9.2 查询日志

```kotlin
val logger = FlowEventBus.logger

// 按类型查询（查所有 PaymentEvent 相关日志）
val paymentLogs = logger.filterByType(PaymentEvent::class)

// 按动作查询（只看被取消的事件）
val cancelledLogs = logger.filterByAction(EventAction.CANCEL)

// 按 Scope 查询
val orderLogs = logger.filterByScope("order")

// 按时间段查询（最近 5 分钟）
val recentLogs = logger.filterByTimeRange(
    fromMs = System.currentTimeMillis() - 5 * 60 * 1000,
    toMs = System.currentTimeMillis()
)

// 按 tag 查询
val paymentTagLogs = logger.filterByTag("payment")

// 追踪单条事件完整生命周期（PUBLISH → DELIVER 或 CANCEL）
val lifecycle = logger.traceById(someEventId)
```

### 9.3 日志条目格式

```
[14:23:01.456] DELIVER   [order] PaymentEvent (HIGH) id=a1b2c3d4 | subscribers=3, 2ms
[14:23:01.460] CANCEL    [global] LoginEvent (NORMAL) id=e5f6g7h8 | reason=cancelled by interceptor chain
[14:23:01.462] PUBLISH   [global] AppConfigEvent (NORMAL) id=f9a0b1c2
[14:23:01.463] TRANSFORM [global] AnalyticsEvent (LOW) id=d3e4f5a6 | by=TransformInterceptor
```

### 9.4 自定义日志输出

```kotlin
// 将日志写入文件或上报服务器
val customConfig = EventLoggerConfig(
    enabled = BuildConfig.DEBUG,  // 仅在 Debug 模式下启用
    maxEntries = 1000,
    sink = { entry ->
        // 写入文件
        fileWriter.appendLine(entry.format())
        // 或上报远程监控
        if (entry.action == EventAction.CANCEL) {
            remoteMonitor.reportCancelledEvent(entry.envelope.id)
        }
    }
)
val logger = EventLogger(customConfig)
// 注意：FlowEventBus.logger 是默认实例，如需自定义需重新初始化 FlowEventBus
```

### 9.5 重置日志

```kotlin
// 只清内存日志，保留统计计数器
FlowEventBus.logger.clear()

// 完全重置（日志 + 统计计数器归零）
FlowEventBus.logger.reset()
```

---

## 10. 最佳实践

### 10.1 事件类命名规范

```kotlin
// 推荐：动词 + 名词 + Event 后缀，清晰表达"发生了什么"
data class UserLoggedInEvent(val userId: String)
data class OrderCreatedEvent(val orderId: String)
data class PaymentFailedEvent(val orderId: String, val reason: String)
data class NetworkConnectedEvent(val networkType: String)

// 避免：模糊命名
data class DataEvent(val data: Any)        // 不推荐
data class UpdateEvent(val type: String)   // 不推荐
```

### 10.2 选择合适的投递模式

```kotlin
// ✅ BROADCAST：通知型事件，有则处理，无也无妨
UserLoggedOutEvent().publish()
DataRefreshedEvent().publish()

// ✅ STICKY：状态型事件，新订阅者需要立即同步最新状态
AppThemeChangedEvent(isDark = true).publishSticky()
NetworkStatusEvent(isConnected = false).publishSticky()

// ✅ UNICAST：指令型事件，只需处理一次
NavigateToLoginEvent().publishOnce()
ShowOneTimeDialogEvent(message).publishOnce()
```

### 10.3 合理使用优先级

```kotlin
// 紧急系统事件
ForceLogoutEvent(reason = "token_expired").publish(priority = EventPriority.CRITICAL)

// 用户主动操作
PaymentSuccessEvent(orderId).publish(priority = EventPriority.HIGH)

// 普通业务更新（默认，大多数情况）
OrderListUpdatedEvent().publish()  // priority = NORMAL（默认）

// 后台低优先级任务
AnalyticsTrackEvent(action).publish(priority = EventPriority.LOW)
```

### 10.4 Scope 的使用策略

```kotlin
// ✅ 推荐：按业务模块划分 Scope
val orderBus = FlowEventBus.scope("order")
val paymentBus = FlowEventBus.scope("payment")
val chatBus = FlowEventBus.scope("chat")

// ✅ 在模块入口统一管理 Scope 生命周期
class OrderModule {
    fun init() {
        val bus = FlowEventBus.scope("order")
        // 初始化订阅
    }
    
    fun destroy() {
        FlowEventBus.destroyScope("order")
    }
}

// ❌ 避免：为每个页面创建 Scope（可能导致 Scope 泄漏）
class DetailActivity : AppCompatActivity() {
    val bus = FlowEventBus.scope("detail_${System.nanoTime()}")  // 不推荐
}
```

### 10.5 避免在订阅回调中执行耗时操作

```kotlin
// ❌ 不推荐：在 UI 线程回调中执行耗时操作
observeEvent<DataEvent> { event ->
    val result = database.query(event.id)  // 阻塞操作（虽然是挂起函数，也应注意调度器）
    updateUI(result)
}

// ✅ 推荐：明确切换线程
observeEvent<DataEvent> { event ->
    val result = withContext(Dispatchers.IO) {
        database.query(event.id)
    }
    updateUI(result)  // 已在 Main 线程（lifecycleScope 默认）
}
```

### 10.6 全局关闭（测试/进程退出场景）

```kotlin
class MyApplication : Application() {
    override fun onTerminate() {
        super.onTerminate()
        FlowEventBus.shutdown()  // 释放所有资源
    }
}

// 单元测试 tearDown
@After
fun tearDown() {
    FlowEventBus.shutdown()
}
```

---

## 11. Bug 修复说明

本版本相对原版修复了以下问题：

### Fix-1：shutdown() 线程泄漏

**问题**：`PriorityBlockingQueue.take()` 是 Java 阻塞调用，协程取消信号无法中断它。调用 `shutdown()` 取消协程后，IO 线程仍永久阻塞，导致线程泄漏。

**修复**：使用 `runInterruptible { _priorityQueue.take() }` 包裹，协程取消时自动向 IO 线程发送 `Thread.interrupt()`，`take()` 抛出 `InterruptedException` 后线程正常释放。

### Fix-2：getOrPut 并发竞态

**问题**：`ConcurrentHashMap.getOrPut`（Kotlin 扩展函数）非原子操作，并发场景下可能导致 `ScopedEventBus`、`Channel` 等对象被重复创建，旧实例泄漏。

**修复**：全部改用 `ConcurrentHashMap.computeIfAbsent`（JDK 原子操作）。

### Fix-3：粘性事件多类型互相覆盖

**问题**：原来使用单个 `SharedFlow(replay=1)` 存储所有类型的粘性事件。当 `publishSticky(EventA)` 后 `publishSticky(EventB)` 时，EventB 覆盖了 replay buffer，新订阅 EventA 的订阅者收不到历史事件。

**修复**：改为 `ConcurrentHashMap<KClass<*>, MutableSharedFlow(replay=1)>`，每种事件类型独立缓存，互不覆盖。

### Fix-4：clearSticky 绕过拦截链

**问题**：原来 `clearSticky` 直接向粘性流 `emit` 哨兵值，绕过了拦截链，导致日志拦截器无法记录清除操作。

**修复**：改走 `enqueue()`，清除操作经过完整拦截链后再分发，可被日志和其他拦截器正常处理。

### Fix-5：ScopedEventBus 不支持优先级

**问题**：原 `ScopedEventBus` 直接 `emit`/`send`，`priority` 参数被忽略，事件按发布时间顺序分发。

**修复**：为每个 `ScopedEventBus` 引入独立的 `PriorityBlockingQueue` 和调度协程，与全局总线保持一致。

### Fix-6：SimpleDateFormat 每次 new 对象

**问题**：日志格式化的 `format()` 扩展函数每次调用都 `new SimpleDateFormat(...)`，高频日志场景下加重 GC 压力；`EventLogger` 中存在未使用的 `dateFmt` 死代码字段。

**修复**：将格式化器提升为文件级 `ThreadLocal` 单例复用（因 `SimpleDateFormat` 非线程安全，用 `ThreadLocal` 每线程各持一实例）；移除死代码字段。

### Fix-7：DeduplicationInterceptor 内存无限增长

**问题**：`lastPassTimestamps` 只增不减，随着事件类型增多持续累积，无清理机制。

**修复**：新增基于 TTL 的惰性清理（`cleanupThresholdMs = windowMs * 10`），每次进入 `intercept` 时顺带移除过期条目，避免内存无限增长。

---

## 12. API 速查表

### 全局总线发布

| 方法 | 投递模式 | 说明 |
|------|---------|------|
| `FlowEventBus.publish(event)` | BROADCAST | 挂起，广播 |
| `FlowEventBus.publishSticky(event)` | STICKY | 挂起，粘性广播 |
| `FlowEventBus.publishOnce(event)` | UNICAST | 挂起，单播 |
| `FlowEventBus.publishSync(event, scope)` | BROADCAST | 非挂起，异步广播 |
| `event.publish()` | BROADCAST | 扩展函数，挂起 |
| `event.publishSticky()` | STICKY | 扩展函数，挂起 |
| `event.publishOnce()` | UNICAST | 扩展函数，挂起 |

### 全局总线订阅

| 方法 | 适用层 | 投递模式 | 说明 |
|------|-------|---------|------|
| `observeEvent<T> { }` | Activity/Fragment | BROADCAST | 生命周期感知 |
| `observeStickyEvent<T> { }` | Activity/Fragment | STICKY | 生命周期感知 |
| `observeOnceEvent<T> { }` | Activity/Fragment | UNICAST | 生命周期感知 |
| `observeEnvelopeEvent<T> { }` | Activity/Fragment | BROADCAST | 含元数据，生命周期感知 |
| `viewModelScope.collectEvent<T> { }` | ViewModel | BROADCAST | Scope 绑定 |
| `viewModelScope.collectStickyEvent<T> { }` | ViewModel | STICKY | Scope 绑定 |
| `viewModelScope.collectOnceEvent<T> { }` | ViewModel | UNICAST | Scope 绑定 |
| `FlowEventBus.subscribe<T>()` | 任意 | BROADCAST | 返回 Flow |
| `FlowEventBus.subscribeSticky<T>()` | 任意 | STICKY | 返回 Flow |
| `FlowEventBus.subscribeOnce<T>()` | 任意 | UNICAST | 返回 Flow |
| `FlowEventBus.subscribeEnvelope<T>()` | 任意 | BROADCAST | 返回含元数据 Flow |

### Scope 发布

| 方法 | 说明 |
|------|------|
| `event.publishToScope("name")` | 广播到指定 Scope |
| `event.publishStickyToScope("name")` | 粘性广播到指定 Scope |
| `event.publishOnceToScope("name")` | 单播到指定 Scope |
| `FlowEventBus.scope("name").publish(event)` | 等价写法 |

### Scope 订阅

| 方法 | 适用层 | 说明 |
|------|-------|------|
| `observeScopedEvent<T>("name") { }` | Activity/Fragment | 生命周期感知 |
| `observeScopedStickyEvent<T>("name") { }` | Activity/Fragment | 生命周期感知，粘性 |
| `viewModelScope.collectScopedEvent<T>("name") { }` | ViewModel | Scope 绑定 |

### Scope 管理

| 方法 | 说明 |
|------|------|
| `FlowEventBus.scope("name")` | 获取/创建 Scope |
| `FlowEventBus.destroyScope("name")` | 销毁 Scope，释放资源 |
| `FlowEventBus.activeScopes()` | 查看所有活跃 Scope |

### 拦截器管理

| 方法 | 说明 |
|------|------|
| `FlowEventBus.addInterceptor(interceptor)` | 添加全局拦截器 |
| `FlowEventBus.removeInterceptor(interceptor)` | 移除全局拦截器 |
| `FlowEventBus.interceptors()` | 获取当前拦截器列表 |
| `FlowEventBus.scope("name").addInterceptor(interceptor)` | 添加 Scope 内拦截器 |

### 日志与监控

| 方法 | 说明 |
|------|------|
| `FlowEventBus.logger.stats()` | 获取统计报告 |
| `FlowEventBus.logger.snapshot()` | 获取所有日志条目 |
| `FlowEventBus.logger.filterByType(kClass)` | 按事件类型过滤 |
| `FlowEventBus.logger.filterByScope(scope)` | 按 Scope 过滤 |
| `FlowEventBus.logger.filterByAction(action)` | 按动作（PUBLISH/DELIVER/CANCEL）过滤 |
| `FlowEventBus.logger.filterByTimeRange(from, to)` | 按时间段过滤 |
| `FlowEventBus.logger.filterByTag(tag)` | 按标签过滤 |
| `FlowEventBus.logger.traceById(eventId)` | 追踪单条事件完整生命周期 |
| `FlowEventBus.logger.clear()` | 清除日志缓冲区 |
| `FlowEventBus.logger.reset()` | 重置日志 + 统计计数器 |

### 全局生命周期

| 方法 | 说明 |
|------|------|
| `FlowEventBus.shutdown()` | 关闭总线，释放所有资源 |
| `FlowEventBus.clearSticky(kClass)` | 清除指定类型的粘性缓存 |