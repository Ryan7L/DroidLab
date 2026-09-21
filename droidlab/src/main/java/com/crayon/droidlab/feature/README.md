# feature — 功能模块

每个功能模块独立一个子包，包含该模块专属的 Fragment、ViewModel、Adapter 等。

## 子模块

| 模块 | 职责 | 包含 |
|------|------|------|
| `main/` | 主页壳（ViewPager + 底部导航） | MainActivity、MainFragment |
| `home/` | 首页 | HomeFragment |
| `trending/` | 热门趋势 | TrendingFragment、TrendingAdapter |

## 结构规范

每个功能模块推荐包含以下内容（按需，非强制）：

```
feature/xxx/
├── XxxFragment.kt         ← UI 层（继承 BaseFragment）
├── XxxViewModel.kt        ← 状态管理（继承 BaseViewModel 或 PagingListViewModel）
├── XxxAdapter.kt          ← RecyclerView Adapter（仅该模块用的）
└── XxxModel.kt            ← 该模块专属的 UI 模型（如有需要）
```

## 依赖规则

- ✅ 可依赖 `common/base/`、`common/ui/`、`data/`、`domain/`
- ❌ 不同 feature 模块之间不可互相依赖
- ❌ 不可在 feature 中直接创建 Retrofit 实例，通过 Repository 访问数据
