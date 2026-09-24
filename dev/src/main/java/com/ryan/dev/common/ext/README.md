# common/ext — 扩展函数

按被扩展的对象类型分子包，集中管理所有 Kotlin 扩展函数。

## 子包

| 子包 | 扩展对象 | 内容 |
|------|---------|------|
| `flow/` | Kotlin Flow | collectIn 等生命周期安全收集 |
| `view/` | Android View 组件 | SmartRefreshLayout 扩展（MultiStateView 的方法已融入类本身） |

## 新增规范

- 按被扩展对象的归属选择子包（`flow/`、`view/`、`context/`、`string/` 等）
- 文件命名：`XxxExt.kt`（如 `ContextExt.kt`、`ViewExt.kt`）
- 如果被扩展对象属于某个具体业务，不放这里，放在对应 feature 包下
