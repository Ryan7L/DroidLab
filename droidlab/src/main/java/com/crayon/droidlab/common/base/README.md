# common/base — MVVM 基类

本包提供所有功能模块共用的 MVVM 基类。

## 文件说明

| 文件 | 职责 |
|------|------|
| `BaseActivity.kt` | Activity 基类，封装 ViewBinding 初始化、生命周期模板 |
| `BaseFragment.kt` | Fragment 基类，封装 ViewBinding、懒加载、协程作用域 |
| `BaseViewModel.kt` | ViewModel 基类，提供通用状态管理 |

## 子包

| 子包 | 职责 |
|------|------|
| `paging/` | 通用分页列表骨架（详见 [paging/README](paging/README.md)） |

## 使用规范

- 所有 Fragment 继承 `BaseFragment`
- 所有 ViewModel 继承 `BaseViewModel`
- 需要分页列表的 ViewModel 使用 `PagingListViewModel` 骨架
