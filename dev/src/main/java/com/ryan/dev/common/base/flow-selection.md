# Flow 选型：Channel / SharedFlow / StateFlow

> 适用范围：`dev` 模块 ViewModel 对外暴露的数据流。
> 结论依据：`MainViewModel` 已落地的 Event/State 划分（2026-02）。
> 一句话：**状态用 StateFlow，一次性动作用 Channel，只有「多订阅者广播」才用 SharedFlow。**

---

## 1. 三者本质差异

| 维度 | `StateFlow` | `SharedFlow` | `Channel` + `receiveAsFlow()` |
|------|-------------|--------------|-------------------------------|
| 语义 | 「当前是什么」状态 | 热流广播 | 点对点消息队列 |
| 初始值 | **必须** | 无 | 无 |
| 新订阅者补发 | 永远补发最新 1 个 | `replay` 可配（默认 0） | 不补发（已被消费） |
| 无订阅者时 emit | 保留当前值 | `replay=0` 时**直接丢** | **进 buffer 等着** |
| 多订阅者 | 各自收到 | 各自收到 | **单消费者** |
| 合并/覆盖 | 始终 conflate（只保最新） | 受 buffer 策略控制 | 不合并，队列排队 |
| `distinctUntilChanged` | 内置（equals） | 无 | 无 |
| 是否可结束 | 否 | 否 | 可 `close()` |
| 典型用途 | UI State | 多处监听的热流 | 一次性 UI 事件 |

关键区别只有一句话：

- **StateFlow**：值是「事实」，丢了还可以从最新值恢复。
- **Channel**：值是「动作」，必须做一次、只能做一次。
- **SharedFlow**：介于两者之间，行为完全由 `replay / extraBufferCapacity / onBufferOverflow` 决定——用错参数就变成丢事件或重复弹窗。

---

## 2. 选型决策树

```
这个值描述的是「界面/数据现在长什么样」吗？
├─ 是 → StateFlow
│        （配置、开关、列表、用户信息、Loading…）
│
└─ 否，它表示「发生过一件事」（弹窗、Toast、跳转、刷新指令…）
         │
         这件事需要被多个独立订阅者各自消费吗？
         ├─ 是 → SharedFlow（并为「重复消费」设计协议，见 §5）
         │
         └─ 否（单页面消费）
                  │
                  需要在订阅前发出且不能丢吗？
                  ├─ 是 → Channel + receiveAsFlow()   ← 本项目默认
                  └─ 否（无所谓丢）→ SharedFlow(replay = 0) 也可，但没有额外收益
```

**记忆口诀**

| 你想要的 | 选谁 |
|----------|------|
| 当前值、可恢复、重复订阅安全 | `StateFlow` |
| 弹一次、不重弹、订阅晚了也不丢 | `Channel` |
| 两条以上监听线都要收到同一串数据 | `SharedFlow` |

---

## 3. 为什么不是 SharedFlow(replay = 1) 管事件？

`MutableSharedFlow(replay = 1)` 看起来能同时解决「不丢」和「简单」，但在
`repeatOnLifecycle(STARTED)` 模型下会 **重复触发**：

```
onCreate  → loadData() 发出「弹更新框」事件
onStart   → collect 开始，弹框                          ✓
onStop    → collect 取消
onStart   → 新 collector 拿到 replay 的同一个值，再弹框  ✗
```

弹窗、Toast、导航这类动作被重复执行是事故；而配置类数据被重复 apply 是幂等的。
所以：

- 动作 → **Channel**（消费一次就没了）
- 状态 → **StateFlow**（允许重复 apply）

`replay = 1` 的合理场景是「粘性状态」但又不想用 StateFlow 语义（例如
`HomeActionBarEvent.postSticky` 若迁 Flow，可考虑），**不要**用于弹窗。

---

## 4. 本项目约定（MainViewModel 样板）

统一使用 [FlowSources.kt](./FlowSources.kt) 的 `eventSource` / `stateSource`，
一行声明，无需 `_xxx` / `xxx` 成对字段。

### 4.1 一次性事件 → eventSource

```kotlin
val appVersionEvent = eventSource<Result<AppVersionModel>>()

fun update() {
    viewModelScope.launch {
        appVersionEvent.send(DevRepo.getAppVersion().map { it.toModel() })
    }
}
```

- 内部 `Channel.BUFFERED`：订阅前 `send` 进 buffer，覆盖 `loadData()` 在 `onCreate`、
  collect 要等 `onStart` 的窗口期。
- 每个值只消费一次，`repeatOnLifecycle` 重启不重放。
- `send` 约定只在 ViewModel 内调用；UI 只 collect。

**归类清单（MainActivity）**：`appVersionEvent`、`appVersionBetaEvent`、
`adEvent`、`readLaterEvent`。

### 4.2 可恢复状态 → stateSource

```kotlin
val homeConfigState = stateSource<Result<HomeConfigModel>?>(null)

fun getHomePageConfig() {
    viewModelScope.launch {
        homeConfigState.set(DevRepo.getHomePageConfig().map { it.toModel() })
    }
}
```

- 初始 `null` 表示「尚未加载」；收集端 `filterNotNull()` 跳过。
- 回前台重新 collect 时自动拿到当前值。
- 始终 conflate，只保留最新，符合配置语义。

**归类清单（MainActivity）**：`homeConfigState`、`grayConfigState`。

### 4.3 收集端统一走 collectResult

```kotlin
// 失败自定义
vm.appVersionEvent.collectResult(scope, onError = { error ->
    when (error) {
        is AppError.Business.NotLoggedIn -> openLogin()
        else -> startupCoordinator.onUpdateFailed()
    }
}) { data -> startupCoordinator.onUpdateSuccess(data) }

// 失败静默
vm.homeConfigState.filterNotNull().collectResult(scope) {
    getConfigSuccess(it)
}
```

---

## 5. SharedFlow 的正确用法（当且仅当）

只有下列情况才升级到 SharedFlow：

1. **多个独立订阅者**消费同一事件源（Channel 是单消费者的）。
2. **冷流转热流**（`shareIn(viewModelScope, ...)`）。
3. 需要 **可配置缓冲策略** 的高速流（进度、日志、坐标）。

### 参数速查

```kotlin
MutableSharedFlow<T>(
    replay = 0,                  // 新订阅者补发几个历史值
    extraBufferCapacity = 0,     // 额外缓冲
    onBufferOverflow = BufferOverflow.SUSPEND,
)
```

| 需求 | 配置 |
|------|------|
| 慢订阅者不能拖死生产者 | `extraBufferCapacity = 64` |
| 只要最新、旧的丢掉 | `onBufferOverflow = DROP_OLDEST` |
| 粘性最新值（慎用） | `replay = 1` |
| 事件广播且允许丢 | `replay = 0` |

**注意**：`replay = 0` 且无订阅者时，`emit` 的值会被丢弃——这是
「loadData 早于 onStart 丢事件」的根因。凡是事件流，要么用 Channel，
要么保证先订阅再发射。

### 多订阅者事件的消费协议

若同一事件要被两个页面/组件处理，而动作又必须「只做一次」，
用 SharedFlow + 事件 ID/序号去重，或让唯一 Owner 收集后再分发；
不要开两条 Channel（会各收一份）。

---

## 6. 反模式

| 反模式 | 后果 | 正确做法 |
|--------|------|----------|
| `StateFlow` 放弹窗/Toast 事件 | 回前台重复弹 | `Channel` |
| `SharedFlow(replay=0)` + 在 `onCreate` 发射 | 无订阅者时值被丢 | `Channel` 或先订阅后发射 |
| `Channel` 放「当前配置/用户信息」 | 新订阅者拿不到当前值 | `StateFlow` |
| `tryEmit` 发关键事件 | buffer 满时静默丢失 | `send` |
| 每个字段一个 `MutableSharedFlow` + `asSharedFlow` 样板爆炸 | 丑、易写错 | Event→Channel / State→StateFlow，对号入座 |
| 在 `mapCatching`/`runCatching` 里吞掉 `CancellationException` | 破坏结构化并发 | 先 `if (it is CancellationException) throw it` |

---

## 7. 快速对照表

| 业务对象 | 例子 | 选择 |
|----------|------|------|
| 按钮使能、Loading、列表数据 | `uiState` | `StateFlow` |
| 配置开关、主题、灰度 | `grayConfigState` | `StateFlow` |
| 最新用户信息 | `userInfoState` | `StateFlow` |
| 更新弹窗检查结果 | `appVersionEvent` | `Channel` |
| 广告弹窗 | `adEvent` | `Channel` |
| 跳转 / Toast 指令 | `navigationEvent` | `Channel` |
| 多 Fragment 同步的进度条 | `progress` | `SharedFlow`（多订阅） |
| 冷流转全局热流 | 搜索框、传感器 | `shareIn` → `SharedFlow` |

---

## 8. 一句话总结

> **StateFlow 回答「是什么」，Channel 回答「做什么」，SharedFlow 回答
> 「谁都要听」。分不清时问自己：这件事重复做第二次会出事吗？
> 会 → Channel；不会且要保留最新 → StateFlow。**

---

## 9. 澄清：官方是否「推荐 SharedFlow 优于 Channel」？

**否。** 这是对官方口径的常见误读。

| 官方实际废弃的 | 替代 | **并不**意味着 |
|----------------|------|----------------|
| `BroadcastChannel` / `ConflatedBroadcastChannel` | `SharedFlow` / `StateFlow` | `Channel` 被废弃 |

`Channel`（单播队列）一直有效。Kotlin 协程负责人 Roman Elizarov
在 *Shared flows, broadcast channels* 中同时给出两种模式：

```kotlin
// 广播（多订阅者）→ SharedFlow
class BroadcastEventBus {
    private val _events = MutableSharedFlow<Event>()
    val events = _events.asSharedFlow()
}

// 一次性动作（单消费者）→ Channel
class SingleShotEventBus {
    private val _events = Channel<Event>()
    val events = _events.receiveAsFlow()
    suspend fun postEvent(e: Event) = _events.send(e)  // 无订阅者时挂起，不丢
}
```

Android 官方架构指南中「一次性 UI 事件」的示例同样是 `Channel.receiveAsFlow()`。

**正确理解**

- 多订阅者广播 → SharedFlow（替代旧 BroadcastChannel）
- 单消费者一次性事件 → Channel 正解，不是过时方案
- 状态 → StateFlow

本项目 Event 走 Channel、State 走 StateFlow，与官方语义一致。

