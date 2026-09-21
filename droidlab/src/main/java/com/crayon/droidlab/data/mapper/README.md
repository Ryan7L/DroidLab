# data/mapper — 数据映射层

负责 `data/remote/dto/` 与 `domain/model/` 之间的双向转换。

## 职责

- `toDomain()`：DTO → Domain Model（网络/本地数据 → 业务模型）
- `toDto()`：Domain Model → DTO（业务模型 → 网络请求参数）

## 命名规范

- 文件命名：`XxxMapper.kt`（如 `ArticleMapper.kt`）
- 扩展函数命名：`ArticleDto.toDomain()` / `Article.toDto()`

## 使用规范

- Mapper 是纯函数，不持有状态，不访问网络/数据库
- 只做字段映射和格式转换，不包含业务逻辑
- 当前尚未实现，预留目录
