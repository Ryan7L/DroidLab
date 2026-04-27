# BaseViewModel / UiState / UiEvent 使用指南

> 适用版本：`com.ryan.droidlab.core.base.mvvm.vm`  
> 阅读时间：约 25 分钟

---

## 目录

1. [架构概览](#1-架构概览)
2. [UiState — UI 持久状态](#2-uistate--ui-持久状态)
3. [UiEvent — 一次性事件](#3-uievent--一次性事件)
4. [UiEvent.Result — 操作结果回调](#4-uieventresult--操作结果回调)
5. [广播事件 SharedFlow](#5-广播事件-sharedflow)
6. [网络请求封装 — request 系列](#6-网络请求封装--request-系列)
7. [RxJava 生命周期管理](#7-rxjava-生命周期管理)
8. [完整使用示例](#8-完整使用示例)
9. [选型速查表](#9-选型速查表)
10. [注意事项与常见错误](#10-注意事项与常见错误)

---

## 1. 架构概览

```
┌──────────────────────────────────────────────────────────────────┐
│                         BaseViewModel                             │
│                                                                   │
│  createUiStateFlow()   →  StateFlow    →  UI 持久渲染状态         │
│  createEventChannel()  →  Channel      →  单消费者一次性 UI 事件  │
│  createBroadcastFlow() →  SharedFlow   →  多订阅者广播            │
│                                                                   │
│  requestAsState()          →  结果写入 StateFlow（持久展示）      │
│  requestWithLoading()      →  Loading 用 State，结果用 Channel    │
│  requestAsEvent()          →  纯 Channel 事件，无 Loading 遮罩    │
│  requestWithBroadcast()    →  Loading 用 State，结果用 SharedFlow │
│  requestAsBroadcast()      →  纯 SharedFlow 广播，无 Loading 遮罩 │
└──────────────────────────────────────────────────────────────────┘
```

三种载体职责一句话总结：

| 载体 | 问的问题 | 典型场景 |
|------|----------|----------|
| `StateFlow` | **页面现在是什么状态？** | Loading / 列表数据 / 错误页 |
| `Channel` | **刚才发生了什么事？（只有我需要知道）** | 导航、Toast、弹窗（单页面） |
| `SharedFlow` | **所有人都需要知道这件事** | 主题切换、全局登出、跨页面结果同步 |

---

## 2. UiState — UI 持久状态

### 2.1 状态流转

```
Idle → Loading → Success
                └→ Empty
                └→ Error
     ↑_____________________________|
```

### 2.2 在 ViewModel 中定义

```kotlin
class UserViewModel : BaseViewModel() {

    // 私有可写，外部只读
    private val _userState = createUiStateFlow<User>()
    val userState = _userState.asStateFlow()

    fun loadUser(id: String) {
        viewModelScope.launch {
            _userState.emitLoading()                   // → Loading(DIALOG)
            runCatching { repository.getUser(id) }
                .onSuccess { user ->
                    _userState.emitSuccessOrEmpty(      // 自动判空
                        data = user,
                        emptyMessage = "用户不存在"
                    )
                }
                .onFailure { e ->
                    _userState.emitError(               // → Error
                        message = e.message,
                        cause = e
                    )
                }
        }
    }
}
```

### 2.3 在 UI 层收集（Fragment / Activity）

```kotlin
// 推荐：repeatOnLifecycle 确保后台不处理 UI 操作
viewLifecycleOwner.lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.userState.collect { state ->
            when (state.exhaustive) {
                is UiState.Idle    -> Unit
                is UiState.Loading -> showLoadingDialog(state.type)
                is UiState.Success -> showUser(state.data)
                is UiState.Empty   -> showEmpty(state.message)
                is UiState.Error   -> showError(state.message)
            }
        }
    }
}
```

或使用链式扩展（适合只关心部分状态时）：

```kotlin
viewModel.userState.collect { state ->
    state.onLoading { showProgress() }
         .onSuccess { user -> bindUser(user) }
         .onError   { err  -> showToast(err.message) }
}
```

### 2.4 Loading 样式区分

```kotlin
// 全屏遮罩（首次加载）
_state.emitLoading(UiState.Loading.Type.DIALOG)

// 顶部进度条（下拉刷新）
_state.emitLoading(UiState.Loading.Type.BAR)

// UI 层根据 type 展示不同样式
is UiState.Loading -> when (state.type) {
    UiState.Loading.Type.DIALOG -> showFullScreenLoading()
    UiState.Loading.Type.BAR    -> swipeRefreshLayout.isRefreshing = true
}
```

### 2.5 emitSuccessOrEmpty 自定义空判断

```kotlin
// 默认规则：Collection/Array/Map 为空，String 为空白 → Empty
_listState.emitSuccessOrEmpty(items)

// 自定义规则：分页数据以 items 字段为准
_pageState.emitSuccessOrEmpty(
    data         = pageResult,
    emptyMessage = "没有更多了",
    emptyChecker = { it.items.isEmpty() }
)

// 对象类型默认永远视为非空，需要自己传 checker
_detailState.emitSuccessOrEmpty(
    data         = detail,
    emptyChecker = { it.id == null }
)
```

> ⚠️ **注意**：非集合/非字符串类型，默认 `emptyChecker` 永远返回 `false`（即永远发 Success）。
> 业务对象请务必传入自定义 `emptyChecker`，否则永远不会触发 Empty 状态。

---

## 3. UiEvent — 一次性事件

### 3.1 在 ViewModel 中定义

```kotlin
class LoginViewModel : BaseViewModel() {

    private val _eventChannel = createEventChannel()
    val events = _eventChannel.asEventFlow()   // 暴露只读 Flow 给 UI

    fun onLoginSuccess() {
        _eventChannel.sendEvent(
            UiEvent.Navigate(route = "home", popBackTo = "login", inclusive = true)
        )
    }

    fun onLoginFailed(message: String) {
        _eventChannel.sendEvent(UiEvent.Toast(message))
    }

    fun showConfirmDialog() {
        _eventChannel.sendEvent(
            UiEvent.Dialog(tag = "confirm_exit", args = mapOf("title" to "确认退出？"))
        )
    }
}
```

> ⚠️ **重要**：请使用 `sendEvent()` 而非框架原生的 `send()`，
> 原因见[注意事项第 1 条](#101-channelsend-扩展的递归问题)。

### 3.2 在 UI 层收集

```kotlin
viewLifecycleOwner.lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Navigate     -> handleNavigate(event)
                is UiEvent.NavigateBack -> findNavController().navigateUp()
                is UiEvent.Toast        -> showToast(event.message, event.duration)
                is UiEvent.Snackbar     -> showSnackbar(event)
                is UiEvent.Dialog       -> showDialog(event.tag, event.args)
                is UiEvent.Custom       -> handleCustom(event.tag, event.data)
                is UiEvent.Result<*>    -> { /* 见第 4 节 */ }
            }
        }
    }
}

private fun handleNavigate(event: UiEvent.Navigate) {
    val navOptions = navOptions {
        event.popBackTo?.let { popUpTo(it) { inclusive = event.inclusive } }
    }
    findNavController().navigate(event.route, navOptions)
}
```

### 3.3 各子类用途速查

| 子类 | 适用场景 | 关键字段 |
|------|----------|----------|
| `Navigate` | 页面跳转 | `route`, `popBackTo`, `inclusive` |
| `NavigateBack` | 返回上一页（可携带结果） | `result: Map` |
| `Toast` | 轻提示 | `message`, `duration` |
| `Snackbar` | 带操作按钮的提示 | `message`, `actionText`, `actionTag` |
| `Dialog` | 触发弹窗 | `tag`（UI 根据 tag 决定展示哪个弹窗） |
| `Custom` | 业务自定义兜底 | `tag`, `data: Any?` |

---

## 4. UiEvent.Result — 操作结果回调

适用于**表单提交、点赞、收藏**等操作型接口——操作完成后触发一次性 UI 响应。

### 4.1 在 ViewModel 中发送

```kotlin
class PostViewModel : BaseViewModel() {

    private val _eventChannel = createEventChannel()
    val events = _eventChannel.asEventFlow()

    fun submitComment(content: String) {
        viewModelScope.launch {
            runCatching { repository.submitComment(content) }
                .sendTo(
                    channel      = _eventChannel,
                    tag          = "submit_comment",
                    emptyMessage = "提交内容为空"
                )
            // sendTo 自动发送 Success / Empty / Failure
        }
    }

    // 也可手动发送
    fun likePost(postId: String) {
        viewModelScope.launch {
            try {
                val liked = repository.likePost(postId)
                _eventChannel.sendSuccess(data = liked, tag = "like")
            } catch (e: Exception) {
                _eventChannel.sendFailure(message = e.message, cause = e, tag = "like")
            }
        }
    }
}
```

### 4.2 在 UI 层处理

```kotlin
// 链式写法（推荐）
is UiEvent.Result<*> -> (event as UiEvent.Result<*>)
    .onSuccess { showToast("提交成功") }
    .onEmpty   { showToast(it.message ?: "内容为空") }
    .onFailure { showToast(it.message ?: "提交失败") }

// when 穷举写法（需要区分 tag 时推荐）
is UiEvent.Result<*> -> when (event.exhaustive) {
    is UiEvent.Result.Success -> {
        val result = event as UiEvent.Result.Success<*>
        when (result.tag) {
            "submit_comment" -> onCommentSuccess(result.data)
            "like"           -> onLikeSuccess(result.data)
        }
    }
    is UiEvent.Result.Empty   -> showEmptyHint(event.message)
    is UiEvent.Result.Failure -> showError(event.message)
}
```

### 4.3 UiState vs UiEvent.Result 如何选择

```
问：这个操作结束后，页面需要"持续渲染"新状态吗？
  ├─ 是（如列表刷新后展示新数据）→ 用 UiState
  └─ 否（如点赞后弹 Toast）       → 用 UiEvent.Result
```

---

## 5. 广播事件 SharedFlow

### 5.1 适用场景

多个页面需要**同时响应**同一事件，且 ViewModel 不确定有多少订阅者时使用。

```kotlin
class AppViewModel : BaseViewModel() {

    // 主题切换广播
    private val _themeFlow = createBroadcastFlow<Theme>(replay = 1)
    val themeFlow = _themeFlow.asSharedFlow()

    fun switchTheme(theme: Theme) {
        _themeFlow.broadcast(theme)
    }
}
```

### 5.2 replay 参数说明

| replay 值 | 行为 | 适用场景 |
|-----------|------|----------|
| `0`（默认） | 新订阅者不接收历史事件 | 点击事件、操作触发 |
| `1` | 新订阅者接收最近 1 条 | 主题/语言等配置类广播 |
| `N` | 新订阅者接收最近 N 条 | 消息通知列表 |

### 5.3 收集广播

```kotlin
// 在需要响应主题的 Activity / Fragment 中
viewLifecycleOwner.lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        appViewModel.themeFlow.collect { theme ->
            applyTheme(theme)
        }
    }
}
```

> ⚠️ **注意**：`createBroadcastFlow` 默认 `onBufferOverflow = DROP_OLDEST`，
> 缓冲满时会**静默丢弃最旧事件**。如果广播事件不允许丢失，
> 请将 `capacity` 调大，或改用 `Channel`。

---

## 6. 网络请求封装 — request 系列

框架提供五个 `ViewModel` 扩展函数，覆盖所有常见请求场景，免去重复书写
`emitLoading / runCatching / emitSuccess` 的模板代码。

### 6.1 五种模式一览

```
我要做这个请求时……
│
├─ 结果需要持久展示在页面上（列表、详情）
│   └─→  requestAsState()
│
├─ 需要 Loading 遮罩，结果是一次性的
│   ├─ 只有当前页面关心结果  →  requestWithLoading()   （Channel）
│   └─ 多个页面都关心结果    →  requestWithBroadcast()  （SharedFlow）
│
└─ 静默操作，无 Loading 遮罩
    ├─ 只有当前页面关心结果  →  requestAsEvent()        （Channel）
    └─ 多个页面都关心结果    →  requestAsBroadcast()    （SharedFlow）
```

| 方法 | Loading | 结果载体 | 消费者数量 | 典型场景 |
|------|---------|----------|------------|----------|
| `requestAsState` | `UiState.Loading` | `StateFlow`（持久） | 单页面 | 列表加载、详情拉取 |
| `requestWithLoading` | `UiState.Loading` | `Channel`（一次性） | **单一** | 表单提交、编辑保存 |
| `requestAsEvent` | 无 | `Channel`（一次性） | **单一** | 删除、点赞、收藏 |
| `requestWithBroadcast` | `UiState.Loading` | `SharedFlow`（广播） | **多个** | 编辑保存后同步多页面 |
| `requestAsBroadcast` | 无 | `SharedFlow`（广播） | **多个** | 关注/取关状态跨页同步 |

---

### 6.2 requestAsState — 纯状态模式

**状态流转**：`Idle → Loading → Success / Empty / Error`

结果写入 `StateFlow`，旋转屏幕后 UI 重订阅时会重放最新状态，适合需要持久展示结果的场景。

```kotlin
fun loadList() {
    requestAsState(
        state        = _listState,
        emptyMessage = "暂无数据",
        block        = { repository.fetchList() }
    )
}

// 下拉刷新：换 BAR 样式
fun refresh() {
    requestAsState(
        state       = _listState,
        loadingType = UiState.Loading.Type.BAR,
        block       = { repository.fetchList() }
    )
}

// 自定义空判断：分页数据以 items 字段为准
fun loadPage(page: Int) {
    requestAsState(
        state        = _pageState,
        emptyMessage = "没有更多了",
        emptyChecker = { it.items.isEmpty() },
        block        = { repository.fetchPage(page) }
    )
}

// 成功/失败副作用（埋点、日志）
fun loadDetail(id: String) {
    requestAsState(
        state     = _detailState,
        onSuccess = { detail -> analytics.track("detail_loaded", detail.id) },
        onError   = { e -> logger.report(e) },
        block     = { repository.getDetail(id) }
    )
}
```

**UI 层收集方式不变**，参考第 2 节。

---

### 6.3 requestWithLoading — 状态 + Channel 事件模式

**状态流转**：`Idle → Loading → Idle`（Loading 结束后自动重置，结果通过 `UiEvent.Result` 通知）

适合"有全屏遮罩、但完成后需要导航离开或弹 Toast"的操作型请求，且**只有当前页面关心结果**。

```kotlin
fun submitForm(form: Form) {
    requestWithLoading(
        state        = _loadingState,   // 专门用于控制 Loading 的 state，可复用
        eventChannel = _eventChannel,
        tag          = "submit",
        block        = { repository.submit(form) }
    )
}

fun saveEdit(data: EditData) {
    requestWithLoading(
        state        = _loadingState,
        eventChannel = _eventChannel,
        tag          = "save",
        loadingType  = UiState.Loading.Type.DIALOG,
        onError      = { e -> logger.report(e) },
        block        = { repository.save(data) }
    )
}
```

**UI 层**：`state` 收集 Loading，`eventChannel` 收集结果：

```kotlin
// Loading 状态收集
viewModel.loadingState.collect { state ->
    when (state) {
        is UiState.Loading -> showLoadingDialog()
        is UiState.Idle    -> hideLoadingDialog()
        else               -> Unit
    }
}

// 结果事件收集
viewModel.events.collect { event ->
    when (event) {
        is UiEvent.Result.Success<*> -> when (event.tag) {
            "submit" -> {
                showToast("提交成功")
                findNavController().navigateUp()
            }
            "save"   -> showToast("保存成功")
        }
        is UiEvent.Result.Failure -> showSnackbar(event.message ?: "操作失败")
        else -> Unit
    }
}
```

> ⚠️ **注意**：`requestWithLoading` 在请求完成后会自动调用 `state.emitIdle()`，
> 无需在 UI 层手动重置。旋转屏幕重订阅时不会重放旧的 Loading 状态。

---

### 6.4 requestAsEvent — 纯 Channel 事件模式

无 Loading 遮罩，结果直接以 `UiEvent.Result` 发送到 Channel。适合**只有当前页面关心结果**的静默操作。

```kotlin
fun deleteItem(id: String) {
    requestAsEvent(
        eventChannel = _eventChannel,
        tag          = "delete",
        block        = { repository.delete(id) }
    )
}

fun toggleLike(postId: String) {
    requestAsEvent(
        eventChannel = _eventChannel,
        tag          = "like",
        block        = { repository.toggleLike(postId) }
    )
}
```

**UI 层**：只需收集 `events`，无需关心 Loading：

```kotlin
viewModel.events.collect { event ->
    when (event) {
        is UiEvent.Result.Success<*> -> when (event.tag) {
            "delete" -> {
                adapter.removeItem(event.data as String)
                showToast("删除成功")
            }
            "like"   -> updateLikeButton(event.data as Boolean)
        }
        is UiEvent.Result.Failure -> showToast(event.message ?: "操作失败")
        else -> Unit
    }
}
```

---

### 6.5 requestWithBroadcast — 状态 + SharedFlow 广播模式

**状态流转**：`Idle → Loading → Idle`（Loading 结束后自动重置，结果广播至 SharedFlow）

适合"有全屏遮罩，且**多个页面需要同时响应**操作结果"的场景。

```kotlin
class EditProfileViewModel : BaseViewModel() {

    // 专用 Loading 状态
    private val _loadingState = createUiStateFlow<Unit>()
    val loadingState = _loadingState.asStateFlow()

    // 广播流：编辑完成后通知所有展示用户信息的页面刷新
    // capacity=1 对于低频操作足够，若担心丢失可适当调大
    private val _profileUpdateBroadcast = createBroadcastFlow<UiEvent>(capacity = 1)
    val profileUpdateBroadcast = _profileUpdateBroadcast.asSharedFlow()

    fun saveProfile(profile: Profile) {
        requestWithBroadcast(
            state          = _loadingState,
            broadcastFlow  = _profileUpdateBroadcast,
            tag            = "save_profile",
            onError        = { e -> logger.report(e) },
            block          = { repository.updateProfile(profile) }
        )
    }
}
```

**UI 层**：`loadingState` 控制遮罩，`profileUpdateBroadcast` 由多个订阅者各自处理：

```kotlin
// Fragment A（编辑页）：保存成功后关闭页面
viewLifecycleOwner.lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        launch {
            viewModel.loadingState.collect { state ->
                when (state) {
                    is UiState.Loading -> showLoadingDialog()
                    is UiState.Idle    -> hideLoadingDialog()
                    else               -> Unit
                }
            }
        }
        launch {
            viewModel.profileUpdateBroadcast.collect { event ->
                if (event is UiEvent.Result.Success<*> && event.tag == "save_profile") {
                    showToast("保存成功")
                    findNavController().navigateUp()
                }
            }
        }
    }
}

// Fragment B（个人主页）：感知更新后刷新展示
viewLifecycleOwner.lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.profileUpdateBroadcast.collect { event ->
            if (event is UiEvent.Result.Success<*> && event.tag == "save_profile") {
                refreshUserInfo(event.data as Profile)
            }
        }
    }
}
```

---

### 6.6 requestAsBroadcast — 纯 SharedFlow 广播模式

无 Loading 遮罩，结果直接广播至 SharedFlow。适合**多个页面需要同时感知**的静默操作。

```kotlin
class SocialViewModel : BaseViewModel() {

    // 关注状态广播：所有展示该用户的页面均需同步
    private val _followBroadcast = createBroadcastFlow<UiEvent>(capacity = 16)
    val followBroadcast = _followBroadcast.asSharedFlow()

    fun toggleFollow(userId: String) {
        requestAsBroadcast(
            broadcastFlow = _followBroadcast,
            tag           = "follow_$userId",
            block         = { repository.toggleFollow(userId) }
        )
    }

    // 也可以用 broadcastTo 扩展手动发送
    fun likePost(postId: String) {
        viewModelScope.launch {
            runCatching { repository.likePost(postId) }
                .broadcastTo(_followBroadcast, tag = "like_$postId") { false }
        }
    }
}
```

**UI 层**：各页面独立订阅，各自处理自身逻辑：

```kotlin
// 用户列表页：更新关注按钮状态
viewLifecycleOwner.lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.followBroadcast.collect { event ->
            when (event) {
                is UiEvent.Result.Success<*> -> {
                    val isFollowing = event.data as Boolean
                    // tag 格式：follow_{userId}，从中解析 userId
                    val userId = event.tag.removePrefix("follow_")
                    adapter.updateFollowState(userId, isFollowing)
                }
                is UiEvent.Result.Failure -> showToast(event.message ?: "操作失败")
                else -> Unit
            }
        }
    }
}

// 用户详情页：同步更新自身的关注按钮
viewLifecycleOwner.lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.followBroadcast.collect { event ->
            if (event is UiEvent.Result.Success<*> &&
                event.tag == "follow_${viewModel.currentUserId}") {
                updateFollowButton(event.data as Boolean)
            }
        }
    }
}
```

---

### 6.7 公共参数说明

所有五个方法共享以下参数，含义一致：

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| `emptyMessage` | `String?` | `null` | 触发 Empty 时的提示文案 |
| `emptyChecker` | `(T) -> Boolean` | 见下方 | 自定义空判断，返回 `true` 触发 Empty |
| `dispatcher` | `CoroutineDispatcher` | `Dispatchers.IO` | 请求执行的协程调度器 |
| `onSuccess` | `((T) -> Unit)?` | `null` | 成功副作用（埋点/日志），在结果写入前执行 |
| `onError` | `((Throwable) -> Unit)?` | `null` | 失败副作用（错误上报），在结果写入前执行 |
| `block` | `suspend () -> T` | 必填 | 实际的挂起请求函数 |

**默认 `emptyChecker` 规则**（与 `emitSuccessOrEmpty` 一致）：

| 类型 | 空条件 |
|------|--------|
| `Collection` / `Array` | `isEmpty()` |
| `Map` | `isEmpty()` |
| `String` | `isBlank()` |
| 其他类型 | 永远视为非空（需传自定义 checker） |

---

### 6.8 注意事项

**① 非集合类型务必传 emptyChecker**

```kotlin
// ❌ 错误：User 对象默认永远不会触发 Empty
requestAsState(state = _userState, block = { repository.getUser(id) })

// ✅ 正确：明确告知何为"空"
requestAsState(
    state        = _userState,
    emptyChecker = { it.id.isBlank() },
    emptyMessage = "用户不存在",
    block        = { repository.getUser(id) }
)
```

**② requestWithLoading / requestWithBroadcast 的 state 建议使用专用 loadingState**

不要复用列表/详情的业务 state，用独立的 `UiState<Unit>` 控制 Loading 遮罩，
旋转屏幕后不会重放旧的业务数据状态：

```kotlin
// ✅ 专用 Loading 状态，不携带业务数据
private val _loadingState = createUiStateFlow<Unit>()
val loadingState = _loadingState.asStateFlow()

fun submitForm(form: Form) {
    requestWithLoading(state = _loadingState, eventChannel = _eventChannel, ...)
}

fun saveAndNotify(data: EditData) {
    requestWithBroadcast(state = _loadingState, broadcastFlow = _resultBroadcast, ...)
}
```

**③ 并发请求需注意 state 的竞争**

同一个 `state` 被多个请求共享时，后发出的 Loading 可能被先完成的请求覆盖为 Idle：

```kotlin
// ❌ 危险：两个请求共享同一个 state，结果相互覆盖
fun loadA() { requestAsState(state = _sharedState, block = { ... }) }
fun loadB() { requestAsState(state = _sharedState, block = { ... }) }

// ✅ 正确：并发请求各自使用独立的 state
private val _stateA = createUiStateFlow<A>()
private val _stateB = createUiStateFlow<B>()
```

**④ requestWithBroadcast / requestAsBroadcast 的 SharedFlow 溢出策略**

广播流默认 `onBufferOverflow = DROP_OLDEST`，短时间内高频触发同一操作时，
旧的未消费结果会被**静默丢弃**。对于低频的用户操作（提交、保存、关注）这是可接受的；
若需要保证不丢失，请在 `createBroadcastFlow` 中调大 `capacity`：

```kotlin
// 高频广播（如实时点赞计数同步）：适当增大缓冲
private val _likeBroadcast = createBroadcastFlow<UiEvent>(capacity = 64)
```

**⑤ dispatcher 仅用于执行 block，回调在主线程**

`onSuccess`、`onError` 以及所有 `emitXxx` / 广播调用均在 `viewModelScope`（主线程）中执行，
`block` 内的挂起函数才在 `dispatcher`（默认 IO）上运行：

```kotlin
requestAsBroadcast(
    broadcastFlow = _resultBroadcast,
    onSuccess = { data ->
        // ✅ 此处在主线程，可以直接操作状态
        Log.d("TAG", "success on ${Thread.currentThread().name}")
    },
    block = {
        // ✅ 此处在 IO 线程
        repository.fetchData()
    }
)
```

**⑥ block 内抛出的异常会被自动捕获**

`runCatching` 包裹了整个 `block`，无需在 `block` 内部 try-catch，
直接 throw 或让异常自然传播即可：

```kotlin
// ✅ 异常会自动转为 UiEvent.Result.Failure 广播出去
requestAsBroadcast(
    broadcastFlow = _resultBroadcast,
    block = {
        val result = repository.fetch()
        if (result.code != 200) throw ApiException(result.message)
        result.data
    }
)
```

---

## 7. RxJava 生命周期管理

如果项目中仍有 RxJava 代码，通过 `rxLife` 统一管理订阅：

```kotlin
class LegacyViewModel : BaseViewModel() {

    fun loadData() {
        repository.getData()
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ data -> /* 处理数据 */ }, { e -> /* 处理错误 */ })
            .also { addToRxLife(it) }    // 注册到 rxLife，onCleared 时自动释放
    }
}
```

`onCleared()` 已在 `BaseViewModel` 中自动调用 `rxLife.destroy()`，无需手动清理。

> 💡 **建议**：新功能优先使用协程，`rxLife` 仅用于维护历史 RxJava 代码。
> 若项目完全迁移到协程后，可将 Rx 相关逻辑抽到独立的 `RxViewModel` 子类，
> 保持 `BaseViewModel` 纯净。

---

## 8. 完整使用示例

以"文章列表页"为例，展示五种模式的协同使用：

### 8.1 ViewModel

```kotlin
class ArticleViewModel : BaseViewModel() {

    // ① UI 持久状态：列表数据
    private val _listState = createUiStateFlow<List<Article>>()
    val listState = _listState.asStateFlow()

    // ② 专用 Loading 状态（用于 requestWithLoading / requestWithBroadcast）
    private val _loadingState = createUiStateFlow<Unit>()
    val loadingState = _loadingState.asStateFlow()

    // ③ 当前页面一次性事件：导航、Toast、操作结果（单消费者）
    private val _eventChannel = createEventChannel()
    val events = _eventChannel.asEventFlow()

    // ④ 跨页面广播（通知其他页面同步操作结果）
    private val _articleBroadcast = createBroadcastFlow<UiEvent>(capacity = 16)
    val articleBroadcast = _articleBroadcast.asSharedFlow()

    // 列表加载（纯状态模式）
    fun loadArticles(page: Int = 1) {
        requestAsState(
            state        = _listState,
            loadingType  = if (page == 1) UiState.Loading.Type.DIALOG
                           else UiState.Loading.Type.BAR,
            emptyMessage = "暂无文章",
            block        = { repository.getArticles(page) }
        )
    }

    // 提交评论（状态 + Channel 事件：有 Loading 遮罩，只有当前页需要响应结果）
    fun submitComment(content: String) {
        requestWithLoading(
            state        = _loadingState,
            eventChannel = _eventChannel,
            tag          = "submit_comment",
            onError      = { e -> logger.report(e) },
            block        = { repository.submitComment(content) }
        )
    }

    // 删除文章（纯 Channel 事件：当前页静默操作）
    fun deleteArticle(id: String) {
        requestAsEvent(
            eventChannel = _eventChannel,
            tag          = "delete",
            block        = { repository.delete(id) }
        )
    }

    // 置顶文章（状态 + SharedFlow 广播：有 Loading 遮罩，列表页和详情页都需要感知结果）
    fun pinArticle(id: String) {
        requestWithBroadcast(
            state         = _loadingState,
            broadcastFlow = _articleBroadcast,
            tag           = "pin",
            block         = { repository.pinArticle(id) }
        )
    }

    // 点赞（纯 SharedFlow 广播：无遮罩，多处展示同一文章需要同步点赞状态）
    fun likeArticle(id: String) {
        requestAsBroadcast(
            broadcastFlow = _articleBroadcast,
            tag           = "like_$id",
            block         = { repository.likeArticle(id) }
        )
    }

    // 手动导航（无需请求，直接发事件）
    fun onArticleClick(article: Article) {
        _eventChannel.sendEvent(
            UiEvent.Navigate(route = "article_detail/${article.id}")
        )
    }
}
```

### 8.2 Fragment

```kotlin
class ArticleFragment : Fragment() {

    private val viewModel: ArticleViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {

                // 收集列表状态
                launch {
                    viewModel.listState.collect { state ->
                        when (state.exhaustive) {
                            is UiState.Idle    -> Unit
                            is UiState.Loading -> handleLoading(state)
                            is UiState.Success -> adapter.submitList(state.data)
                            is UiState.Empty   -> showEmptyView(state.message)
                            is UiState.Error   -> showErrorView(state.message)
                        }
                    }
                }

                // 收集 Loading 状态（提交评论 / 置顶的遮罩）
                launch {
                    viewModel.loadingState.collect { state ->
                        when (state) {
                            is UiState.Loading -> showSubmitLoading()
                            is UiState.Idle    -> hideSubmitLoading()
                            else               -> Unit
                        }
                    }
                }

                // 收集当前页面一次性事件（Channel）
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is UiEvent.Navigate          -> navigate(event.route)
                            is UiEvent.Toast             -> showToast(event.message)
                            is UiEvent.Result.Success<*> -> when (event.tag) {
                                "submit_comment" -> {
                                    showToast("评论成功")
                                    commentInput.text.clear()
                                }
                                "delete" -> {
                                    adapter.removeItem(event.data as String)
                                    showToast("删除成功")
                                }
                            }
                            is UiEvent.Result.Failure ->
                                showSnackbar(event.message ?: "操作失败")
                            else -> Unit
                        }
                    }
                }

                // 收集跨页面广播（SharedFlow）
                launch {
                    viewModel.articleBroadcast.collect { event ->
                        when {
                            event is UiEvent.Result.Success<*> && event.tag == "pin" -> {
                                showToast("置顶成功")
                                viewModel.loadArticles() // 刷新列表
                            }
                            event is UiEvent.Result.Success<*>
                                && event.tag.startsWith("like_") -> {
                                val articleId = event.tag.removePrefix("like_")
                                adapter.updateLikeState(articleId, event.data as Boolean)
                            }
                            event is UiEvent.Result.Failure -> {
                                showSnackbar(event.message ?: "操作失败")
                            }
                        }
                    }
                }
            }
        }

        viewModel.loadArticles()
    }

    private fun handleLoading(state: UiState.Loading) = when (state.type) {
        UiState.Loading.Type.DIALOG -> progressDialog.show()
        UiState.Loading.Type.BAR    -> swipeRefresh.isRefreshing = true
    }
}
```

---

## 9. 选型速查表

```
我要做什么？
│
├─ 驱动页面渲染（列表、Loading 骨架屏）
│   └─→  UiState + StateFlow
│       └─ 请求封装 → requestAsState()
│
├─ 操作后触发一次性 UI 响应（只有当前页面关心）
│   ├─ 需要 Loading 遮罩 → requestWithLoading()        （Channel）
│   ├─ 不需要 Loading 遮罩 → requestAsEvent()          （Channel）
│   └─ 非请求触发（点击导航等）→ channel.sendEvent(UiEvent.xxx)
│
├─ 操作后触发多页面同步响应
│   ├─ 需要 Loading 遮罩 → requestWithBroadcast()      （SharedFlow）
│   ├─ 不需要 Loading 遮罩 → requestAsBroadcast()      （SharedFlow）
│   └─ 非请求触发（全局状态广播）→ broadcastFlow.broadcast(value)
│
└─ 多个页面需要同时响应（非请求触发）
    └─→  SharedFlow（createBroadcastFlow）
```

**Channel vs SharedFlow 事件对比**：

| 维度 | Channel（`requestWithLoading` / `requestAsEvent`） | SharedFlow（`requestWithBroadcast` / `requestAsBroadcast`） |
|------|----------------------------------------------------|-------------------------------------------------------------|
| 消费者数量 | 单一 | 多个 |
| 屏幕旋转后事件 | 缓冲保留，重新收集仍可收到 | `replay=0` 时不重放（默认）|
| 事件丢失风险 | 无（UNLIMITED 缓冲） | 缓冲满时 DROP_OLDEST |
| 典型场景 | 当前页导航、Toast、提交反馈 | 跨页数据同步、全局操作通知 |

---

## 10. 注意事项与常见错误

### 10.1 ⚠️ Channel.send 扩展的递归问题（重要）

**问题**：`BaseViewModel` 提供的 `Channel<UiEvent>.send()` 扩展，
在协程内部调用时会因为扩展函数优先级**递归调用自身**，导致栈溢出：

```kotlin
// ❌ 错误写法：在协程中调用 send()，实际调用的是扩展本身，无限递归
viewModelScope.launch {
    _eventChannel.send(UiEvent.Toast("hello"))  // ← 递归！
}
```

**解决方案**：统一使用 `sendEvent()` 代替 `send()`：

```kotlin
// ✅ 正确写法
_eventChannel.sendEvent(UiEvent.Toast("hello"))
```

建议在 `BaseViewModel` 中将扩展函数重命名为 `sendEvent`，从源头规避问题。

### 10.2 ⚠️ 必须在 repeatOnLifecycle 中收集

```kotlin
// ❌ 错误：App 进入后台时仍会处理 UI 事件，可能崩溃
lifecycleScope.launch {
    viewModel.events.collect { ... }
}

// ✅ 正确：STARTED 状态才收集，后台自动暂停
lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.events.collect { ... }
    }
}
```

> 此规则同样适用于收集 `articleBroadcast` 等 SharedFlow 广播流。

### 10.3 ⚠️ 非集合类型不要依赖默认 emptyChecker

```kotlin
// ❌ 错误：User 对象永远不会触发 Empty，哪怕 id 为 null
_userState.emitSuccessOrEmpty(user)

// ✅ 正确：业务对象必须传入自定义 emptyChecker
_userState.emitSuccessOrEmpty(user) { it.id == null }

// request 系列同理（包括 requestWithBroadcast / requestAsBroadcast）
requestAsBroadcast(
    broadcastFlow = _resultBroadcast,
    emptyChecker  = { it.id.isBlank() },
    block         = { repository.getUser(id) }
)
```

### 10.4 不要在 UI 层直接操作 MutableStateFlow / Channel / SharedFlow

```kotlin
// ❌ 错误：UI 层不应持有可写引用
viewModel._listState.value = UiState.Idle
viewModel._articleBroadcast.tryEmit(event)

// ✅ 正确：ViewModel 只暴露只读的 StateFlow 和 Flow
val listState: StateFlow<UiState<List<Article>>>   // ViewModel 暴露
val events: Flow<UiEvent>                          // ViewModel 暴露
val articleBroadcast: SharedFlow<UiEvent>          // ViewModel 暴露
```

### 10.5 SharedFlow 的 DROP_OLDEST 可能静默丢弃事件

`createBroadcastFlow` 的溢出策略是 `DROP_OLDEST`，
短时间内大量发送时**旧事件会被静默丢弃**，不会抛出异常：

```kotlin
// 如果这 20 条在极短时间内连续发送，默认 capacity=16 时会丢弃前 4 条
repeat(20) { _broadcastFlow.broadcast(event) }
```

解决方案：调大 `capacity`，或对于不允许丢失的事件改用 `Channel`。

### 10.6 requestWithBroadcast / requestAsBroadcast 的 broadcastFlow 类型

两个方法要求传入 `MutableSharedFlow<UiEvent>`，即通过 `createBroadcastFlow<UiEvent>()` 创建。
不要传入业务数据类型的 SharedFlow（如 `MutableSharedFlow<Profile>`），
以保持事件封装的一致性，便于在 UI 层统一分发处理：

```kotlin
// ❌ 不推荐：直接广播裸数据，无法携带 tag / 错误信息
private val _profileBroadcast = createBroadcastFlow<Profile>()

// ✅ 推荐：广播 UiEvent，统一 Success / Empty / Failure 语义
private val _profileBroadcast = createBroadcastFlow<UiEvent>()
```

### 10.7 Navigate 的 args 避免传入不可序列化对象

```kotlin
// ❌ 错误：复杂对象可能在进程恢复时崩溃
UiEvent.Navigate(route = "detail", args = mapOf("user" to userObject))

// ✅ 正确：只传基本类型或 ID，目标页面自行查询数据
UiEvent.Navigate(route = "detail/${user.id}")
```

### 10.8 requestWithLoading / requestWithBroadcast 的 state 避免与列表 state 混用

```kotlin
// ❌ 容易造成混乱：操作完成后列表 state 被重置为 Idle
fun saveAndBroadcast(data: EditData) {
    requestWithBroadcast(
        state         = _listState,        // ← 列表 state 不应用于控制提交 Loading
        broadcastFlow = _resultBroadcast,
        block         = { repository.save(data) }
    )
}

// ✅ 使用独立的 loadingState 控制遮罩
private val _loadingState = createUiStateFlow<Unit>()

fun saveAndBroadcast(data: EditData) {
    requestWithBroadcast(
        state         = _loadingState,
        broadcastFlow = _resultBroadcast,
        block         = { repository.save(data) }
    )
}
```

---

*最后更新：2026-04-27*
