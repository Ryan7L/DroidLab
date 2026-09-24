# common/base/paging — 通用分页列表骨架

覆盖分页列表页的完整生命周期：游标策略 → 状态机 → UI 接线 → 可选操作。

## 架构分层

```
PagingCursor (取数策略)          ← 纯数据抽象，与 UI 无关
    ↕
PagingListViewModel (状态机)     ← 刷新/加载更多互斥保护、lastAction 反馈
    ↕
PagingListController (UI 接线)   ← MultiStateView + SmartRefreshLayout + BRVAH4
```

## 文件说明

### 数据抽象（无 UI 依赖）

| 文件 | 职责 |
|------|------|
| `PagingCursor.kt` | 分页游标策略接口 + `OffsetPagingCursor` / `PageNumberPagingCursor` 实现 |
| `PagingUiState.kt` | 通用 UI 状态（data + isRefreshing + isLoadingMore + lastAction） |
| `WanPagingCursor.kt` | WanAndroid 专用游标 + `PageStart` 枚举（处理 0/1 页码差异） |
| `PagingDeletable.kt` | 可选：删除单条/全部能力（组合持有，非继承） |
| `PagingUpdatable.kt` | 可选：修改某一项能力（含乐观更新 + CAS 回滚保护） |

### UI 接线（依赖组件库）

| 文件 | 职责 |
|------|------|
| `PagingListViewModel.kt` | ViewModel 骨架，管理 refresh/loadMore 状态机 |
| `PagingListController.kt` | UI 组件接线（自动探测 MultiStateView/SmartRefreshLayout 嵌套层级） |

> MultiStateViewExt 和 SmartRefreshLayoutExt 已移至 `common/ui/`，因为它们是通用 UI 扩展，不只服务于分页。

## 使用方式

```kotlin
// ViewModel
class ArticleViewModel(
    private val repo: ArticleRepository
) : PagingListViewModel<ArticleDto>(
    cursor = WanPagingCursor(firstPage = PageStart.ZERO.value) { page ->
        repo.getArticles(page)
    }
)

// Activity/Fragment
val controller = PagingListController(msv, refreshLayout, rv)
controller.setup(adapter, onRefresh = { vm.refresh() }, onLoadMore = { vm.loadMore() }, onRetryClick = { vm.refresh() })

vm.uiState.collectIn(scope) { state ->
    val action = controller.bindState(state) { data, onCommit -> adapter.submitList(data, onCommit) }
    if (state.lastAction != null) vm.consumeLastAction()
}
```

## 可选操作（组合持有，非继承）

```kotlin
// 删除
private val deleteAble = PagingDeletable(_uiState) { item, key -> item.url == key }
fun deleteByUrl(url: String) { deleteAble.removeItem(url, { repo.delete(url) }, viewModelScope) }

// 乐观更新
private val updatable = PagingUpdatable(_uiState) { item, key -> item.id == key }
fun markAsRead(id: Int) {
    updatable.updateItemOptimistic(id, { it.copy(isRead = true) }, { repo.markRead(id) }, viewModelScope)
}
```
