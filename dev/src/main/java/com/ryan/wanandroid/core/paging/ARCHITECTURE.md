# 分页模块架构文档

> 位置：`com.ryan.wanandroid.common.core.pagin`
> 最后更新：2026-09-08

## 1. 概述

分页模块提供通用的分页列表 ViewModel 骨架，覆盖：

- **分页状态机**：刷新/加载更多互斥保护，isRefreshing/isLoadingMore 状态管理
- **游标策略**：offset 模式、页码模式，可扩展新协议
- **UI 组件接线**：MultiStateView + SmartRefreshLayout + RecyclerView + BRVAH4 的通用行为封装
- **可选操作能力**：删除（PagingDeletable）、修改（PagingUpdatable），按需组合

设计原则：**组合优于继承**。删除/修改不是基类方法，业务 ViewModel 按需创建持有。

---

## 2. 文件结构

```
pagin/
├── PagingCursor.kt            ← 分页游标策略接口 + offset/页码两种实现
├── PagingUiState.kt           ← 通用 UI 状态 + LastAction 反馈机制
├── PagingListViewModel.kt     ← ViewModel 骨架（刷新/加载更多状态机）
├── PagingListController.kt    ← UI 组件接线（MultiStateView + SmartRefreshLayout + RecyclerView）
├── PagingDeletable.kt         ← 可选：删除单条/全部
└── PagingUpdatable.kt         ← 可选：修改某一项（含乐观更新）
```

---

## 3. 核心类职责

### 3.1 PagingCursor — 游标策略

把"如何请求下一页"从 ViewModel 中剥离，不同分页协议只需新增实现。

```kotlin
interface PagingCursor<T> {
    suspend fun loadFirstPage(): Result<List<T>>
    suspend fun loadNextPage(currentData: List<T>): Result<List<T>>
    fun hasMore(lastPageData: List<T>): Boolean
}
```

| 实现 | 适用场景 | 游标来源 | hasMore 判断 |
|------|----------|----------|-------------|
| `OffsetPagingCursor` | offset/limit 分页 | `currentData.size`（无状态） | `lastPageData.size >= pageSize` |
| `PageNumberPagingCursor` | 页码分页 | 独立维护 `currentPage` | `currentPage < totalPages` |

**为什么页码模式不能从 data.size 反推页码：**
某一页数据不满、或请求失败重试时，`data.size / pageSize` 算出的页码会和服务端实际进度产生偏差。页码必须独立维护，且只在请求成功后才推进（失败时保持不变，保证重试的是同一页）。

### 3.2 PagingUiState — UI 状态

```kotlin
data class PagingUiState<T>(
    val data: List<T> = emptyList(),
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val lastAction: LastAction? = null   // 操作结果反馈，消费后需清空
)
```

**LastAction 机制：**
- `RefreshResult(success)` — 下拉刷新结果
- `LoadMoreResult(success, hasMore)` — 加载更多结果
- `Custom` — 业务专属反馈的逃生舱（开放接口，业务层自行实现）

**为什么要清空 lastAction：**
`lastAction` 存在 StateFlow 中，Activity 重建后重新订阅会拿到"陈旧"值，不清空会导致动画反馈被重放。UI 层处理完后立即调用 `consumeLastAction()`。

### 3.3 PagingListViewModel — ViewModel 骨架

```kotlin
abstract class PagingListViewModel<T : Any>(
    private val cursor: PagingCursor<T>
) : BaseViewModel() {
    val uiState: StateFlow<PagingUiState<T>>
    fun refresh()           // 下拉刷新
    fun loadMore()          // 上拉加载更多
    fun consumeLastAction() // 清空 lastAction
}
```

**refresh() 的增量刷新钩子：**
默认 `refresh = 重新拉取第一页并整体替换`。子类可覆写 `loadIncremental()` 返回增量数据追加到头部（适合收藏列表等"只在头部新增"的场景）。

**并发保护：**
- 刷新中忽略重复触发
- 加载更多进行中跳过刷新（但给一个成功反馈结束转圈动画）
- 使用 `StateFlow.update {}` 原子 CAS，避免手动读-改-写竞态

### 3.4 PagingListController — UI 组件接线

封装 `MultiStateView + SmartRefreshLayout + RecyclerView + BRVAH4` 的通用行为。

```kotlin
class PagingListController<T : Any>(msv, refreshLayout, rv) {
    fun setup(adapter, onRefresh, onLoadMore, onRetryClick)
    fun bindState(state: PagingUiState<T>, submitList: (List<T>, () -> Unit) -> Unit): LastAction?
}
```

**关键设计：**
- **自动探测嵌套层级**：运行时判断 MultiStateView 和 SmartRefreshLayout 谁在外层，决定错误态是否允许下拉
- **submitList 时序控制**：必须等 `commitCallback` 完成后才切 `toContent()`，避免先以旧数据布局再 diff 的闪烁
- **引用比较去重**：`data === lastSubmittedData` 跳过无意义的重复提交
- **手势互斥**：加载更多期间禁用下拉刷新，避免两者并发

### 3.5 PagingDeletable / PagingUpdatable — 可选操作

独立于 ViewModel 的组合类，业务 ViewModel 按需持有。

```kotlin
// 删除
private val deleteAble = PagingDeletable(_uiState) { item, key -> item.url == key }
fun deleteByUrl(url: String) {
    deleteAble.removeItem(url, { repo.delete(url) }, viewModelScope)
}

// 修改（含乐观更新）
private val updatable = PagingUpdatable(_uiState) { item, key -> item.id == key }
fun markAsRead(id: String) {
    updatable.updateItemOptimistic(
        key = id,
        transform = { it.copy(isRead = true) },
        commit = { repo.markRead(id) },
        scope = viewModelScope
    )
}
```

**PagingUpdatable 的乐观更新回滚保护：**
回滚前检查"当前值是否还是本次乐观写入的值"，如果期间被刷新覆盖则放弃回滚，避免用过时数据覆盖最新数据。

---

## 4. 完整使用示例

### 4.1 ViewModel

```kotlin
class RecordViewModel(
    private val repo: ReadingRecordRepository
) : PagingListViewModel<RecordModel>(
    cursor = OffsetPagingCursor(pageSize = 20) { offset, count ->
        repo.getPageList(offset, count)
    }
) {
    // 可选：收藏列表的增量刷新
    override suspend fun loadIncremental(currentData: List<RecordModel>) =
        repo.getNewerThan(currentData.first().time)

    // 可选：删除能力
    private val deleteAble = PagingDeletable(_uiState) { item, key -> item.url == key }
    fun deleteByUrl(url: String) {
        deleteAble.removeItem(url, { repo.delete(url) }, viewModelScope)
    }
}
```

### 4.2 Activity

```kotlin
class RecordActivity : BaseMvvmActivity<...>() {
    private lateinit var pagingController: PagingListController<RecordModel>

    override fun initViews() {
        pagingController = PagingListController(vb.msv, vb.refreshLayout, vb.rv)
        pagingController.setup(
            adapter = adapter,
            onRefresh = { vm.refresh() },
            onLoadMore = { vm.loadMore() },
            onRetryClick = { vm.refresh() }
        )
    }

    override fun loadData() {
        if (vm.uiState.value.data.isEmpty()) {
            vb.msv.toLoading()
            vm.refresh()
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        vm.uiState.collectIn(scope) { state ->
            val lastAction = pagingController.bindState(state) { data, onCommit ->
                adapter.submitList(data, onCommit)
            }
            // 处理业务专属反馈
            when (lastAction) {
                DeleteAction.Failure -> ToastMaker.show("删除失败")
                else -> Unit
            }
            // 清空 lastAction，防止重建后重放
            if (state.lastAction != null) vm.consumeLastAction()
        }
    }
}
```

---

## 5. 状态流转图

```
                    refresh()
  ┌──────────────────────────────────────┐
  │                                      ▼
  │  ┌──────┐    ┌───────────┐    ┌───────────┐
  │  │ 空态 │───▶│ isRefreshing│───▶│ 成功/失败 │
  │  └──────┘    └───────────┘    └───────────┘
  │                    │                │
  │           互斥：跳过 loadMore    成功：data 替换
  │                                 失败：保留旧 data
  │                                      │
  │                    ┌─────────────────┘
  │                    ▼
  │              loadMore()
  │  ┌───────────┐    ┌──────────────────┐
  │  │isLoadingMore│──▶│ 成功(hasMore)/失败 │
  │  └───────────┘    └──────────────────┘
  │                         │
  │                    成功：data 追加
  │                    失败：保留旧 data, hasMore=true 兜底
  └──────────────────────────────────────┘
```

---

## 6. 依赖关系

| 依赖 | 用途 |
|------|------|
| BRVAH4 (`BaseQuickAdapter`) | RecyclerView Adapter + TrailingLoadStateAdapter |
| SmartRefreshLayout | 下拉刷新 / 上拉加载更多 |
| MultiStateView | loading/content/empty/error 四态切换 |
| Kotlin Coroutines + StateFlow | 异步操作 + 状态管理 |
| `BaseViewModel` (app 层) | ViewModel 基类 |

**已知问题：** `PagingListViewModel` 依赖了 app 层的 `BaseViewModel`，common 层不应反向依赖 app 层。应将 `BaseViewModel` 提升到 common 或 domain 层。

---

## 7. 扩展指南

### 新增分页协议

实现 `PagingCursor<T>` 接口即可，不需要改 ViewModel：

```kotlin
class CursorTokenPagingCursor<T>(
    private val fetch: suspend (token: String?) -> Result<TokenPagedResult<T>>
) : PagingCursor<T> {
    private var nextToken: String? = null

    override suspend fun loadFirstPage() = fetch(null).map { nextToken = it.nextToken; it.items }
    override suspend fun loadNextPage(currentData: List<T>) = fetch(nextToken).map { ... }
    override fun hasMore(lastPageData: List<T>) = nextToken != null
}
```

### 新增可选操作

参考 `PagingDeletable` / `PagingUpdatable` 的模式：
1. 独立类，构造时接收 `MutableStateFlow<PagingUiState<T>>`
2. 操作结果通过 `LastAction.Custom` 子类型上报
3. 业务 ViewModel 按需创建持有
