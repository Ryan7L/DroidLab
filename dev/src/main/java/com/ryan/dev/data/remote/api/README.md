# data/remote/api — Retrofit 接口定义

定义所有与服务端通信的 HTTP 接口。

## 文件说明

| 文件 | 职责 |
|------|------|
| `ApiManager.kt` | API 实例管理器，统一获取各 ApiService 实例 |
| `WanApi.kt` | WanAndroid 开放 API 全量接口（首页、体系、项目、用户、收藏等） |
| `TrendingApi.kt` | 第三方热门趋势 API |

## 使用规范

- 所有接口继承 `ApiService` 标记接口
- 返回值统一使用 `WanResponse<T>`（WanAndroid）或 `ApiResponse<T>`（其他）
- 分页接口需在注释中标注 `PageStart.ZERO` 或 `PageStart.ONE`
- 新增接口按业务模块归类，必要时拆分独立的 Api 文件
