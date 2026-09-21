# common/ui — 全局通用自定义 View

放置所有功能模块都可能复用的自定义 View，平铺存放，按文件名区分。

## 文件说明

| 文件 | 职责 |
|------|------|
| `RevealLayout.kt` | 揭示动画布局 |
| `NestedScrollableHost.kt` | ViewPager2 嵌套滚动宿主 |

> View 相关的扩展函数（MultiStateViewExt、SmartRefreshLayoutExt）在 `common/ext/view/`。

## 放置规则

- ✅ 多个 feature 模块都会用到的自定义 View → 放这里
- ✅ 文件少，无需分子包，直接平铺
- ❌ 只有某个 feature 用的 Adapter/ViewHolder → 放对应 `feature/xxx/` 下
- ❌ 扩展函数 → 放 `common/ext/` 对应子包下
