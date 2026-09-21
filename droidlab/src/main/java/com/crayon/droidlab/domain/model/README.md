# domain/model — 领域模型

纯业务模型，不依赖任何框架（无 `@Serializable`、无 `@Entity`、无 `@SerializedName`）。

## 命名规范

- 直接命名，无后缀（如 `Article`、`User`、`Chapter`）
- 使用 `data class`，字段为 Kotlin 原生类型

## 使用规范

- Domain Model 是 ViewModel 和 UI 层消费的数据格式
- 由 `data/mapper/` 负责 DTO ↔ Domain Model 的转换
- 不在此包中引入 Room、Retrofit、Serialization 等任何注解
- 当前尚未实现，预留目录
