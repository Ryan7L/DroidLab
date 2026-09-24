# data/local — 本地数据库

Room 数据库相关组件。当前尚未实现，预留目录。

## 规划结构

| 子包/文件 | 职责 |
|----------|------|
| `WanDb.kt` | RoomDatabase 单例（`@Database` 注解） |
| `entity/` | Entity 定义（对应数据库表） |
| `dao/` | DAO 接口（定义 CRUD 操作） |
| `converter/` | TypeConverter（复杂类型的序列化/反序列化） |

## 使用规范

- Entity 命名：`XxxEntity`（如 `ArticleEntity`、`UserEntity`）
- DAO 方法返回 `Flow<T>` 实现响应式查询
- 通过 `WanDb.db()` 获取数据库实例（DCL 单例）
