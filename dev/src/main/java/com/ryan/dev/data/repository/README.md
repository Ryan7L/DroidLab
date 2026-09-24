# data/repository — 仓库层

协调远程（API）和本地（Room）数据源，对外暴露统一的数据访问接口。

## 职责

- 决定数据来源（网络优先 / 缓存优先 / 仅网络）
- 将 DTO 转换为 Domain Model 后返回给 ViewModel
- 封装错误处理（网络异常 → 业务异常）

## 命名规范

- 文件命名：`XxxRepository.kt`（如 `ArticleRepository.kt`、`UserRepository.kt`）
- 方法命名：`getArticles()`、`login()`、`collectArticle()`

## 使用规范

- Repository 方法为 `suspend` 函数，配合协程调用
- 返回 `Flow<T>` 或 `Result<T>`，不直接抛异常
- 当前尚未实现，预留目录
