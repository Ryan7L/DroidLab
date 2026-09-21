# data/remote/dto — 数据传输对象

定义服务端 JSON 响应到 Kotlin 对象的映射结构。

## 命名规范

- 统一使用 `xxxDto` 后缀
- 使用 `@Serializable`（kotlinx.serialization）注解
- 服务端字段名与 Kotlin 不一致时用 `@SerialName` 映射
- 可空字段提供默认值，避免服务端下发 null 时崩溃

## 复用原则

WanAndroid 多个接口共享同一数据结构时，只定义一个 DTO：
- `ArticleDto` — 复用于文章列表、置顶、搜索、项目、问答、公众号等
- `ChapterDto` — 复用于体系、项目分类、公众号列表、教程、鸿蒙专栏
- `PageDto<T>` — 所有分页列表的通用包装

## 文件清单

| 文件 | 被使用的接口 |
|------|------------|
| `ArticleDto.kt` | 文章/项目/搜索/问答/广场等10+接口 |
| `PageDto.kt` | 所有分页接口的响应 data |
| `BannerDto.kt` | `banner/json` |
| `ChapterDto.kt` | `tree/json`、`project/tree/json`、`wxarticle/chapters/json` 等 |
| `TagDto.kt` | ArticleDto 内嵌的标签 |
| `AuthDto.kt` | `user/login`、`user/register` |
| `UserInfoDto.kt` | `user/lg/userinfo/json` |
| `CoinInfoDto.kt` | 积分排行榜、个人积分 |
| `NaviDto.kt` | `navi/json` |
| `FriendLinkDto.kt` | `friend/json`、收藏网站列表 |
| `HotKeyDto.kt` | `hotkey/json` |
| `MessageDto.kt` | 站内消息列表 |
| `ToolDto.kt` | `tools/list/json` |
| `ShareArticlesDto.kt` | `user/{id}/share_articles/{page}/json` |
| `TrendingDto.kt` | 第三方热门趋势 API |
