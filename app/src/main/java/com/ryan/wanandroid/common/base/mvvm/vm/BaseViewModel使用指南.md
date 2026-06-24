# BaseViewModel / UiState / UiEvent 使用指南

> 适用版本：`com.ryan.wanandroid.common.base.mvvm.vm`  
> 阅读时间：约 20 分钟

---

## 目录

1. [架构概览](#1-架构概览)
2. [UiState — UI 持久状态](#2-uistate--ui-持久状态)
3. [UiEvent — 请求结果事件](#3-uievent--请求结果事件)
4. [网络请求封装 — request 系列](#4-网络请求封装--request-系列)
5. [广播事件 SharedFlow](#5-广播事件-sharedflow)
6. [RxJava 生命周期管理](#6-rxjava-生命周期管理)
7. [完整使用示例](#7-完整使用示例)
8. [选型速查表](#8-选型速查表)
9. [注意事项与常见错误](#9-注意事项与常见错误)

---

## 1. 架构概览

```
┌──────────────────────────────────────────────────────────────────┐
│                         BaseViewModel                             │
│                                                                   │
│  createUiStateFlow()   →  StateFlow<UiState<T>>                  │
│                            页面持久状态（Loading/数据/错误）        │
│                                                                   │
│  createEventChannel()  →  Channel<UiEvent<T>>                    │
│                            单消费者一次性结果事件                   │
│                                                                   │
│  createBroadcastFlow() →  SharedFlow<T>                          │
│                            多消费者广播（请求结果或任意事件）        │
│                                                                   │
│  requestAsState()          →  结果写入 StateFlow                  │
│  requestWithLoading()      →  Loading 用 State，结果用 Channel    │
│  requestAsEvent()          →  纯 Channel，无 Loading 遮罩          │
│  requestWithBroadcast()    →  Loading 用 State，结果用 SharedFlow │
│  requestAsBroadcast()      →  纯 SharedFlow，无 Loading 遮罩      │
└──────────────────────────────────────────────────────────────────┘
```

### 核心设计原则

| 载体 | 语义 | 典型场景 |
|------|------|----------|
| `StateFlow<UiState<T>>` | 页面**现在**处于什么状态 | Loading / 列表数据 / 错误页 |
| `Channel<UiEvent<T>>` | 这次操作的结果（单消费者） | 表单提交结果、删除回调 |
| `SharedFlow<UiEvent<T>>` | 这次操作的结果（多消费者） | 跨页数据同步、全局状态通知 |

### UiEvent 的设计定位

`UiEvent` 是**纯粹的请求结果载体**，只有两个子类：`Success / Failure`。

导航、Toast、Dialog 等 UI 指令**不通过 UiEvent 传递**，由业务层在收到结果后自行决策：

```kotlin
// ViewModel 只负责告知结果
eventChannel.sendSuccess(data = result, tag = "submit")

// UI 层根据结果决定做什么
event.onSuccess {
    showToast("提交成功")
    findNavController().navigateUp()   // 导航是 UI 层的决策，不是 ViewModel 的职责
}
```

---

## 2. UiState — UI 持久状态

### 2.1 状态流转

```
Idle → Loading → Success(data != null)  →  onData  { 渲染数据 }
                └→ Success(data == null) →  onEmpty { 渲染空态 }
                └→ Error                →  onError { 渲染错误 }
     ↑___________________________|  （可选，请求完成后重置）
```

"数据为空"不是一个独立的状态子类，而是 `Success(data = null)`。**"是否为空"由 ViewModel 在发送前决定**，UI 通过 `onEmpty` 扩展响应。

### 2.2 在 ViewModel 中定义

```kotlin
class UserViewModel : BaseViewModel() {

    private val _userState = createUiStateFlow<User>()
    val userState = _userState.asStateFlow()   // 只暴露只读引用

    fun loadUser(id: String) {
        requestAsState(
            state       = _userState,
            // 用 transformer 决定"空"：id 为空则传 null，UI 侧 onEmpty 触发
            transformer = { user -> user.takeIf { it.id.isNotBlank() } },
            onSuccess   = { user -> analytics.track(user.id) },
            block       = { repository.getUser(id) }
        )
    }
}
```

### 2.3 在 UI 层收集

```kotlin
viewLifecycleOwner.lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.userState.collect { state ->
            when (state.exhaustive) {
                is UiState.Idle    -> Unit
                is UiState.Loading -> showLoadingDialog(state.type)
                is UiState.Success -> state
                    .onData  { user -> showUser(user) }   // data != null
                    .onEmpty { showEmpty() }              // data == null
                is UiState.Error   -> showError(state.message)
            }
        }
    }
}

// 或链式写法（只关心部分状态时）
viewModel.userState.collect { state ->
    state.onLoading { showProgress() }
         .onData    { user -> bindUser(user) }
         .onEmpty   { showEmptyView() }
         .onError   { err  -> showToast(err.message) }
}
```

### 2.4 Loading 样式区分

```kotlin
// 首次加载：全屏遮罩
_state.emitLoading(UiState.Loading.Type.DIALOG)

// 下拉刷新：顶部进度条
_state.emitLoading(UiState.Loading.Type.BAR)

// UI 层区分处理
is UiState.Loading -> when (state.type) {
    UiState.Loading.Type.DIALOG -> showFullscreenLoading()
    UiState.Loading.Type.BAR    -> swipeRefreshLayout.isRefreshing = true
}
```

### 2.5 发送空数据的正确姿势

"数据是否为空"是业务逻辑，统一在 ViewModel 侧用 `takeIf` 决定，向 `emitSuccess` 传 `null`：

```kotlin
// ✅ 集合：isEmpty 时传 null
_listState.emitSuccess(items.takeIf { it.isNotEmpty() })

// ✅ 在 requestAsState 中用 transformer 参数
requestAsState(
    state       = _listState,
    transformer = { list -> list.takeIf { it.isNotEmpty() } },
    block       = { repository.fetchList() }
)

// ✅ 对象：自定义条件
requestAsState(
    state       = _detailState,
    transformer = { detail -> detail.takeIf { it.id.isNotBlank() } },
    block       = { repository.getDetail(id) }
)

// ✅ 无返回值操作（如 DELETE 接口）：Unit 永远非空，直接透传默认 transformer
requestAsEvent(
    eventChannel = _channel,
    block        = { repository.delete(id) }
)
```

---

## 3. UiEvent — 请求结果事件

`UiEvent<T>` 是一个泛型密封类，承载"一次请求的两种结果"：

```
UiEvent<T>
  ├─ Success<T>(data: T?, tag: String)   // data == null 表示业务上的"空"
  └─ Failure(message: String?, code: Int?, tag: String, cause: Throwable?)
```

### 3.1 四种解包扩展

| 扩展函数 | 触发条件 |
|----------|----------|
| `onSuccess` | 请求成功（不区分 data 是否为空） |
| `onData` | 请求成功 且 data **!= null** |
| `onEmpty` | 请求成功 且 data **== null** |
| `onFailure` | 请求失败或发生异常 |

```kotlin
event.onSuccess { dismissDialog() }          // 成功后统一关闭 loading，不管有没有数据
     .onData    { result -> showData(result) } // 有数据：it 类型编译器保证非 null
     .onEmpty   { showEmptyView() }           // 无数据：ViewModel 侧传了 null
     .onFailure { showError(it.message) }
```

### 3.2 Channel（单消费者）

只有当前页面需要消费结果时使用：

```kotlin
class FormViewModel : BaseViewModel() {

    private val _submitChannel = createEventChannel<SubmitResult>()
    val submitEvents = _submitChannel.asEventFlow()

    fun submit(data: FormData) {
        requestWithLoading(
            state        = _loadingState,
            eventChannel = _submitChannel,
            tag          = "submit",
            // transformer 返回 null → UI 侧 onEmpty 触发
            transformer  = { result -> result.takeIf { it.isValid() } },
            block        = { repository.submit(data) }
        )
    }
}
```

UI 层收集：

```kotlin
viewModel.submitEvents.collect { event ->
    event.onSuccess { dismissDialog() }
         .onData    { result -> showToast("提交成功：${result.id}"); navigateUp() }
         .onEmpty   { showToast("提交内容无效") }
         .onFailure { showSnackbar(it.message ?: "提交失败") }
}
```

### 3.3 SharedFlow（多消费者）

多个页面需要同时感知结果时使用：

```kotlin
class PostViewModel : BaseViewModel() {

    // SharedFlow 广播：列表页 + 详情页都需要感知点赞结果
    private val _likeFlow = createBroadcastFlow<UiEvent<Boolean>>()
    val likeEvents = _likeFlow.asSharedFlow()

    fun likePost(postId: String) {
        requestAsBroadcast(
            broadcastFlow = _likeFlow,
            tag           = "like_$postId",
            block         = { repository.like(postId) }
        )
    }
}
```

### 3.3.1 Channel 还是 SharedFlow？

除消费者数量外，两者还有以下关键区别：

- **Channel 绝不丢事件**——`UNLIMITED` 缓冲，UI 在后台时事件排队等待，回到前台按序消费。
- **SharedFlow 可能丢事件**——缓冲满（默认 16 条）时 `DROP_OLDEST`，极端情况下会静默丢弃旧事件。
- **Channel 是管道**——每条事件只被一个消费者取走一次；SharedFlow 是广播，每个订阅者各自独立收到同一条事件。
- **SharedFlow 支持 replay**——新订阅者可立即收到历史 N 条（如 `replay=1` 用于主题、网络状态）；Channel 不支持。

**一句话原则**：结果只有一个地方处理 → Channel；结果需要多个地方同时感知 → SharedFlow。
当结果绝对不能丢失且消费者超过 1 个时，优先考虑加大 SharedFlow 的 `capacity`，或拆分为多个 Channel。

### 3.4 tag 的使用

同一个 Channel / SharedFlow 中有多种请求时，用 `tag` 区分来源：

```kotlin
// ViewModel：同一个 Channel 发送不同操作的结果
fun deleteItem(id: String) {
    requestAsEvent(eventChannel = _eventChannel, tag = "delete_$id") { ... }
}
fun archiveItem(id: String) {
    requestAsEvent(eventChannel = _eventChannel, tag = "archive_$id") { ... }
}

// UI 层：根据 tag 分发
viewModel.events.collect { event ->
    val id = event.tag.substringAfterLast("_")
    when {
        event.tag.startsWith("delete_")  && event is UiEvent.Success -> removeItem(id)
        event.tag.startsWith("archive_") && event is UiEvent.Success -> archiveItem(id)
        event is UiEvent.Failure -> showError(event.message)
    }
}
```

---

## 4. 网络请求封装 — request 系列

### 4.1 五种模式一览

```
我要做这个请求……
│
├─ 结果需要持久展示在页面上（列表加载、详情拉取）
│   └─→  requestAsState()
│
├─ 需要 Loading 遮罩，结果一次性消费
│   ├─ 只有当前页面关心结果   →  requestWithLoading()   （Channel）
│   └─ 多个页面需同时感知结果 →  requestWithBroadcast()  （SharedFlow）
│
└─ 不需要 Loading 遮罩，结果一次性消费
    ├─ 只有当前页面关心结果   →  requestAsEvent()        （Channel）
    └─ 多个页面需同时感知结果 →  requestAsBroadcast()    （SharedFlow）
```

| 方法 | Loading | 结果载体 | 消费者 | 典型场景 |
|------|---------|----------|--------|----------|
| `requestAsState` | `UiState` | `StateFlow` 持久 | 多个 | 列表加载、详情 |
| `requestWithLoading` | `UiState` | `Channel` 一次性 | 单个 | 表单提交、编辑保存 |
| `requestAsEvent` | 无 | `Channel` 一次性 | 单个 | 删除、点赞、收藏 |
| `requestWithBroadcast` | `UiState` | `SharedFlow` 广播 | 多个 | 编辑后多页同步 |
| `requestAsBroadcast` | 无 | `SharedFlow` 广播 | 多个 | 关注后全局同步 |

---

### 4.2 requestAsState — 纯状态模式

```kotlin
// 基础用法：集合类型，空列表时 UI 侧 onEmpty 触发
fun loadList() {
    requestAsState(
        state       = _listState,
        transformer = { list -> list.takeIf { it.isNotEmpty() } },
        block       = { repository.fetchList() }
    )
}

// 下拉刷新：BAR 样式
fun refresh() {
    requestAsState(
        state       = _listState,
        loadingType = UiState.Loading.Type.BAR,
        block       = { repository.fetchList() }
    )
}

// 对象类型：用 transformer 自定义"空"条件
fun loadDetail(id: String) {
    requestAsState(
        state       = _detailState,
        transformer = { detail -> detail.takeIf { it.id.isNotBlank() } },
        onSuccess   = { detail -> analytics.track(detail.id) },
        block       = { repository.getDetail(id) }
    )
}
```

---

### 4.3 requestWithLoading — 状态 + Channel 事件模式

```kotlin
class EditViewModel : BaseViewModel() {

    // 专用 Loading state，语义清晰，避免与列表 state 混用
    private val _loadingState = createUiStateFlow<Unit>()
    val loadingState = _loadingState.asStateFlow()

    private val _saveChannel = createEventChannel<Unit>()
    val saveEvents = _saveChannel.asEventFlow()

    fun save(data: EditData) {
        requestWithLoading(
            state        = _loadingState,
            eventChannel = _saveChannel,
            tag          = "save",
            onError      = { e -> logger.report(e) },
            block        = { repository.save(data) }
        )
    }
}

// UI 层
viewModel.loadingState.collect { state ->
    when (state) {
        is UiState.Loading -> showSaveLoading()
        is UiState.Idle    -> hideSaveLoading()   // requestWithLoading 会自动重置为 Idle
        else               -> Unit
    }
}

viewModel.saveEvents.collect { event ->
    event.onSuccess { showToast("保存成功"); navigateUp() }
         .onFailure { showSnackbar(it.message ?: "保存失败") }
}
```

---

### 4.4 requestAsEvent — 纯 Channel 事件模式

```kotlin
fun deleteItem(id: String) {
    requestAsEvent(
        eventChannel = _eventChannel,
        tag          = "delete_$id",
        block        = { repository.delete(id) }
    )
}

fun toggleLike(postId: String) {
    requestAsEvent(
        eventChannel = _eventChannel,
        tag          = "like_$postId",
        block        = { repository.toggleLike(postId) }   // 返回 Boolean
    )
}

// UI 层
viewModel.events.collect { event ->
    when {
        event.tag.startsWith("delete_") && event is UiEvent.Success<*> -> {
            adapter.removeItem(event.tag.removePrefix("delete_"))
            showToast("删除成功")
        }
        event.tag.startsWith("like_") && event is UiEvent.Success<*> ->
            updateLikeButton(event.data as Boolean)
        event is UiEvent.Failure ->
            showSnackbar(event.message ?: "操作失败")
    }
}
```

---

### 4.5 requestWithBroadcast — 状态 + SharedFlow 广播模式

```kotlin
class ArticleEditViewModel : BaseViewModel() {

    private val _loadingState = createUiStateFlow<Unit>()
    val loadingState = _loadingState.asStateFlow()

    // 广播：列表页、详情页均需感知保存结果
    private val _saveFlow = createBroadcastFlow<UiEvent<Article>>()
    val saveEvents = _saveFlow.asSharedFlow()

    fun saveArticle(article: Article) {
        requestWithBroadcast(
            state         = _loadingState,
            broadcastFlow = _saveFlow,
            tag           = "save",
            block         = { repository.save(article) }
        )
    }
}

// 列表页、详情页都订阅相同的 saveEvents，各自响应
viewModel.saveEvents.collect { event ->
    event.onSuccess { refreshData() }
         .onFailure { showSnackbar(it.message) }
}
```

---

### 4.6 requestAsBroadcast — 纯 SharedFlow 广播模式

```kotlin
fun followUser(userId: String) {
    requestAsBroadcast(
        broadcastFlow = _followFlow,
        tag           = "follow_$userId",
        block         = { repository.follow(userId) }
    )
}
```

---

### 4.7 公共参数说明

所有五个方法共享以下参数：

| 参数 | 默认值 | 说明 |
|------|--------|------|
| `transformer` | `{ it }` | 发送前转换成功数据；返回 `null` 则 UI 侧 `onEmpty` / `onData` 触发空态 |
| `dispatcher` | `Dispatchers.IO` | `block` 执行的协程调度器 |
| `onSuccess` | `null` | 成功副作用（埋点），在结果写入前执行，主线程 |
| `onError` | `null` | 失败副作用（日志），在结果写入前执行，主线程 |
| `block` | 必填 | 实际挂起请求，在 `dispatcher` 上执行 |

`requestAsState` 额外有：

| 参数 | 默认值 | 说明 |
|------|--------|------|
| `showLoading` | `true` | 是否展示 Loading |
| `loadingType` | `DIALOG` | Loading 样式 |

`requestWithLoading` / `requestWithBroadcast` 额外有：

| 参数 | 默认值 | 说明 |
|------|--------|------|
| `loadingType` | `DIALOG` | Loading 样式；请求结束后 state 自动重置为 `Idle` |

---

## 5. 广播事件 SharedFlow

除了用于请求结果的 `createBroadcastFlow<UiEvent<T>>()`，
`createBroadcastFlow` 也可直接广播任意类型的非请求事件：

```kotlin
class AppViewModel : BaseViewModel() {

    // 主题切换：新订阅者需立即收到当前主题，replay = 1
    private val _themeFlow = createBroadcastFlow<Theme>(replay = 1)
    val themeEvents = _themeFlow.asSharedFlow()

    fun switchTheme(theme: Theme) {
        _themeFlow.broadcast(theme)
    }
}

// UI 层
viewLifecycleOwner.lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        appViewModel.themeEvents.collect { theme -> applyTheme(theme) }
    }
}
```

### replay / capacity 参数说明

| 场景 | replay | capacity |
|------|--------|----------|
| 操作结果跨页同步 | 0 | 16（默认） |
| 全局登录失效 | 0 | 1 |
| 主题 / 语言切换 | 1 | 1 |
| 网络状态变化 | 1 | 1 |
| 埋点 / 日志批量上报 | 0 | 64+ |

> `replay > 0` 时屏幕旋转后重订阅会重放历史事件，需自行做幂等处理。

---

## 6. RxJava 生命周期管理

```kotlin
class LegacyViewModel : BaseViewModel() {

    fun loadData() {
        repository.getData()
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ data -> /* 处理 */ }, { e -> /* 错误 */ })
            .also { addToRxLife(it) }   // onCleared 时自动取消
    }
}
```

> 💡 新功能优先使用协程 + request 系列方法，`rxLife` 仅用于维护历史 RxJava 代码。

---

## 7. 完整使用示例

### 7.1 ViewModel

```kotlin
class ArticleViewModel : BaseViewModel() {

    // 列表持久状态
    private val _listState = createUiStateFlow<List<Article>>()
    val listState = _listState.asStateFlow()

    // 提交评论专用 Loading
    private val _loadingState = createUiStateFlow<Unit>()
    val loadingState = _loadingState.asStateFlow()

    // 当前页面一次性结果（删除、提交评论）
    private val _eventChannel = createEventChannel<Any>()
    val events = _eventChannel.asEventFlow()

    // 跨页面广播（点赞状态，列表页+详情页同步）
    private val _likeFlow = createBroadcastFlow<UiEvent<Boolean>>()
    val likeEvents = _likeFlow.asSharedFlow()

    // 模式一：纯状态，列表加载
    fun loadArticles(page: Int = 1) {
        requestAsState(
            state       = _listState,
            loadingType = if (page == 1) UiState.Loading.Type.DIALOG
                          else UiState.Loading.Type.BAR,
            transformer = { list -> list.takeIf { it.isNotEmpty() } },
            block       = { repository.getArticles(page) }
        )
    }

    // 模式二：状态 + Channel，提交评论有 Loading 遮罩
    fun submitComment(content: String) {
        requestWithLoading(
            state        = _loadingState,
            eventChannel = _eventChannel,
            tag          = "submit_comment",
            onError      = { e -> logger.report(e) },
            block        = { repository.submitComment(content) }
        )
    }

    // 模式三：纯 Channel，删除无 Loading 遮罩
    fun deleteArticle(id: String) {
        requestAsEvent(
            eventChannel = _eventChannel,
            tag          = "delete_$id",
            block        = { repository.delete(id) }
        )
    }

    // 模式五：纯广播，点赞通知所有页面同步
    fun toggleLike(articleId: String) {
        requestAsBroadcast(
            broadcastFlow = _likeFlow,
            tag           = "like_$articleId",
            block         = { repository.toggleLike(articleId) }
        )
    }
}
```

### 7.2 Fragment

```kotlin
class ArticleFragment : Fragment() {

    private val viewModel: ArticleViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {

                // 列表状态
                launch {
                    viewModel.listState.collect { state ->
                        when (state.exhaustive) {
                            is UiState.Idle    -> Unit
                            is UiState.Loading -> handleLoading(state)
                            is UiState.Success -> state
                                .onData  { adapter.submitList(it) }
                                .onEmpty { showEmptyView() }
                            is UiState.Error   -> showErrorView(state.message)
                        }
                    }
                }

                // 评论提交 Loading
                launch {
                    viewModel.loadingState.collect { state ->
                        when (state) {
                            is UiState.Loading -> showSubmitLoading()
                            is UiState.Idle    -> hideSubmitLoading()
                            else               -> Unit
                        }
                    }
                }

                // 当前页面一次性结果
                launch {
                    viewModel.events.collect { event ->
                        when {
                            event.tag == "submit_comment" && event is UiEvent.Success<*> -> {
                                showToast("评论成功")
                                commentInput.text.clear()
                            }
                            event.tag.startsWith("delete_") && event is UiEvent.Success<*> -> {
                                val id = event.tag.removePrefix("delete_")
                                adapter.removeItem(id)
                                showToast("删除成功")
                            }
                            event is UiEvent.Failure ->
                                showSnackbar(event.message ?: "操作失败")
                        }
                    }
                }

                // 跨页面广播
                launch {
                    viewModel.likeEvents.collect { event ->
                        event.onData { liked ->
                            val articleId = event.tag.removePrefix("like_")
                            adapter.updateLikeState(articleId, liked)
                        }.onFailure {
                            showSnackbar(it.message ?: "点赞失败")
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

## 8. 选型速查表

```
我要做这个请求……
│
├─ 结果需要持久展示在页面上
│   └─→  requestAsState()
│
├─ 需要 Loading 遮罩，结果一次性消费
│   ├─ 只有当前页面关心   →  requestWithLoading()   Channel
│   └─ 多页面需同时感知   →  requestWithBroadcast()  SharedFlow
│
└─ 不需要 Loading 遮罩，结果一次性消费
    ├─ 只有当前页面关心   →  requestAsEvent()        Channel
    └─ 多页面需同时感知   →  requestAsBroadcast()    SharedFlow

非请求触发的事件：
  单页面 → channel.send(event) / sendSuccess() / sendFailure()
  多页面 → broadcastFlow.broadcast(value)
```

**Channel vs SharedFlow 全面对比**：

| 维度 | Channel (`createEventChannel`) | SharedFlow (`createBroadcastFlow`) |
|------|-------------------------------|-------------------------------------|
| **消费者数量** | 单一——同一条事件只会被一个收集者取走 | 多个——每个订阅者都独立收到同一条事件 |
| **消费语义** | 管道：事件被取走后从队列移除，不可重复消费 | 广播：事件发出后所有当前订阅者均收到，互不影响 |
| **缓冲策略** | `UNLIMITED`——无上限队列，发送方永不挂起、永不丢弃 | `DROP_OLDEST`，默认容量 16——缓冲满时静默丢弃最旧事件 |
| **无订阅者时发送** | 事件进入无限队列，等待订阅者上线后按序消费 | 事件进入有限缓冲，缓冲满后新事件会覆盖最旧的 |
| **屏幕旋转 / 后台** | 订阅断开期间事件全部排队，回到前台后按序消费，**零丢失** | `replay=0` 时订阅断开期间的事件不重放；`replay=1` 时仅能收到最后一条 |
| **事件丢失风险** | 无 | 有（短时间内高频发送超过 capacity 时） |
| **是否可以重放** | 不支持 | 支持（`replay` 参数），新订阅者可立即收到历史 N 条 |
| **事件有序性** | 严格 FIFO，不丢不重 | 有序，但可能因 DROP_OLDEST 丢弃 |

---

**选型决策树**：

```
这个事件……
│
├─ 只有一个地方消费（当前页面）？
│   └─→  Channel
│         原因：UNLIMITED 缓冲保证零丢失，后台时自动排队
│
├─ 多个地方同时消费（多 Fragment / 跨 Activity）？
│   │
│   ├─ 事件不能丢失（如用户操作反馈，每条都必须处理）？
│   │   └─→  SharedFlow + 调大 capacity（或考虑改 Channel 架构）
│   │
│   └─ 可以接受极低概率丢失（如全局状态同步）？
│       └─→  SharedFlow（默认 capacity=16）
│
└─ 新订阅者需要立即收到"当前值"（主题、网络状态）？
    └─→  SharedFlow(replay=1)
         注意：屏幕旋转后会重放，需做幂等处理
```

---

**常用场景速查**：

| 场景 | 推荐载体 | 原因 |
|------|----------|------|
| 表单提交结果（成功跳页 / 失败提示） | Channel | 只有当前页消费；后台提交完成后回到前台再处理，不丢失 |
| 删除 / 收藏 / 点赞（仅当前列表响应） | Channel | 单消费者，操作结果精确对应当前页 |
| 登录成功后关闭多层页面 | Channel | 只需最终目标页消费一次，不需要广播 |
| 编辑文章后通知列表页 + 详情页同步刷新 | SharedFlow | 两个页面同时在栈上，均需响应 |
| 点赞后列表页与详情页同步点赞状态 | SharedFlow | 多个消费者，结果需同步到所有页面 |
| 主题 / 语言切换全局生效 | SharedFlow(replay=1) | 多消费者；新页面打开时需立即收到当前主题 |
| 网络状态变化通知 | SharedFlow(replay=1) | 多消费者；新订阅者需知道当前网络是否可用 |
| 全局登录失效跳转 | SharedFlow(capacity=1) | 极低频，只需触达一次；BaseViewModel 内置实现 |
| 购物车数量角标更新（多 Tab 共享） | SharedFlow | 多个 Tab Fragment 同时响应同一个数量变化 |

---

## 9. 注意事项与常见错误

### 9.1 ⚠️ createEventChannel 需指定泛型类型

`createEventChannel<T>()` 是泛型方法，创建时需明确指定 `T`：

```kotlin
// ❌ 错误：无法推断类型
private val _channel = createEventChannel()

// ✅ 正确：明确指定结果数据类型
private val _submitChannel = createEventChannel<SubmitResult>()
private val _deleteChannel = createEventChannel<String>()  // 返回被删除项的 id

// ✅ 若请求无返回值（如 DELETE 接口），使用 Unit
private val _deleteChannel = createEventChannel<Unit>()
```

### 9.2 ⚠️ 协程内不要直接调用 Channel.send 扩展

`BaseViewModel` 提供的 `Channel.send()` 扩展会在协程外启动新协程发送事件。
在协程内调用时，扩展优先级高于 Channel 原生 `send`，会**递归调用自身导致栈溢出**：

```kotlin
// ❌ 错误：协程内调用扩展，无限递归
viewModelScope.launch {
    _channel.send(UiEvent.Success(data))   // ← 递归！
}

// ✅ 正确：协程内使用具体的发送扩展
viewModelScope.launch {
    _channel.sendSuccess(data, tag = "submit")
    _channel.sendFailure(message = "error")
}

// ✅ 也可：协程外调用扩展（非 suspend 上下文）
fun doSomething() {
    _channel.send(UiEvent.Success(data))   // ← 协程外，正常启动新协程
}
```

### 9.3 ⚠️ 必须在 repeatOnLifecycle 中收集

```kotlin
// ❌ 错误：后台仍处理事件，导航等操作可能崩溃
lifecycleScope.launch {
    viewModel.events.collect { ... }
}

// ✅ 正确：STARTED 才收集，后台自动暂停，Channel 中的事件会缓冲等待
lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.events.collect { ... }
    }
}
```

> 此规则同样适用于收集 SharedFlow 广播流。

### 9.4 ⚠️ 对象类型不要忘记传 transformer

集合、String 可直接用 `takeIf { isNotEmpty() }` 判空；
对象类型**没有通用的空判断**，必须在 `transformer` 中明确指定：

```kotlin
// ❌ 错误：User 对象 data 永远不为 null，UI 侧 onEmpty 永远不触发
requestAsState(state = _userState, block = { repository.getUser(id) })

// ✅ 正确：通过 transformer 告知何为"空"
requestAsState(
    state       = _userState,
    transformer = { user -> user.takeIf { it.id.isNotBlank() } },
    block       = { repository.getUser(id) }
)

// ✅ 无返回值操作（Unit 类型）：无需判空，使用默认 transformer 透传即可
requestAsEvent(
    eventChannel = _channel,
    block        = { repository.delete(id) }
)
```

### 9.5 ⚠️ requestWithLoading 的 state 不要与列表 state 混用

```kotlin
// ❌ 错误：提交完成后列表 state 被重置为 Idle，与预期不符
fun submit(data: FormData) {
    requestWithLoading(
        state        = _listState,    // ← 列表 state 不应控制提交 Loading
        eventChannel = _eventChannel,
        block        = { repository.submit(data) }
    )
}

// ✅ 正确：为操作型请求定义专用的 loadingState
private val _loadingState = createUiStateFlow<Unit>()

fun submit(data: FormData) {
    requestWithLoading(
        state        = _loadingState,
        eventChannel = _eventChannel,
        block        = { repository.submit(data) }
    )
}
```

### 9.6 ⚠️ SharedFlow 的 DROP_OLDEST 可能静默丢弃事件

```kotlin
// 默认 capacity=16，超过时丢弃最旧事件，不抛出异常
repeat(20) { _broadcastFlow.broadcast(event) }   // 前 4 条被丢弃

// 解决方案：调大 capacity 或改用 Channel
private val _broadcastFlow = createBroadcastFlow<UiEvent<T>>(capacity = 64)
```

### 9.7 ⚠️ 不要在 UI 层持有可写引用

```kotlin
// ❌ 错误：UI 层不应操作内部可写对象
viewModel._listState.value = UiState.Idle
viewModel._eventChannel.trySend(event)

// ✅ 正确：ViewModel 只暴露只读引用
val listState: StateFlow<UiState<List<Article>>>
val events: Flow<UiEvent<Any>>
val likeEvents: SharedFlow<UiEvent<Boolean>>
```

---

*最后更新：2026-04-28*
