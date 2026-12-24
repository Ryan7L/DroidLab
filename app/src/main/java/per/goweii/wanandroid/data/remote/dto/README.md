# data/remote/dto — 数据传输对象

定义服务端 JSON 响应到 Kotlin 对象的映射结构，按服务来源划分为 4 个子包：

- `wan/` — WanAndroid 开放 API DTO
- `poetry/` — 今日诗词 API DTO
- `trending/` — 每日热点第三方 API DTO
- `developer/` — 开发者远程配置 DTO

## 命名与编写规范

- 统一使用 `XxxDto` 后缀与 `@Serializable`（kotlinx.serialization）注解
- 服务端字段名与 Kotlin 不一致时使用 `@SerialName` 映射
- 可空或可能缺失的字段提供默认值，避免服务端字段变更导致反序列化失败

## 核心复用模型（`wan/`）

- `ArticleDto` — 复用于文章列表、置顶、搜索、项目、问答、广场、公众号等接口
- `ChapterDto` — 复用于体系、项目分类、公众号列表、教程、鸿蒙专栏
- `PageDto<T>` — 所有分页列表的通用包装
