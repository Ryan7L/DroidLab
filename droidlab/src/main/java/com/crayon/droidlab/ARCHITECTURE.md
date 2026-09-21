# DroidLab 模块架构

> 模块：`:droidlab`
> 架构：MVVM（Model-View-ViewModel）
> 技术栈：Retrofit 3 + OkHttp3 + Kotlin Coroutines/Flow + Room + Ktorx Serialization

## 分层结构

```
droidlab/
├── common/                    ← 全局共享（基类、网络、工具、通用 UI）
├── data/                      ← 数据层（网络请求、本地存储、仓库）
├── domain/                    ← 领域层（纯业务模型，无框架依赖）
└── feature/                   ← 功能模块（各自独立的 UI + ViewModel）
```

## 数据流向

```
feature/ (Fragment + ViewModel)
    ↓ 调用
data/repository/ (Repository)
    ↓ 依赖
data/remote/ (Retrofit API)  ←→  data/local/ (Room DAO)
    ↓ 转换
data/mapper/ (Dto ↔ Domain Model)
    ↓ 返回
domain/model/ (纯业务模型)
```

## 包说明

| 包 | 职责 | 详见 |
|---|------|------|
| `common/base/` | MVVM 基类（Activity/Fragment/ViewModel） | [README](common/base/README.md) |
| `common/base/paging/` | 通用分页列表骨架（游标策略 + 状态机 + UI 接线） | [README](common/base/paging/README.md) |
| `common/network/` | Retrofit + OkHttp 网络基础设施 | [README](common/network/README.md) |
| `common/ext/` | 扩展函数（按被扩展对象分子包：flow/、view/） | [README](common/ext/README.md) |
| `common/ui/` | 全局通用自定义 View（RevealLayout、NestedScrollableHost） | [README](common/ui/README.md) |
| `common/utils/` | 工具类（日志、Activity 栈等） | [README](common/utils/README.md) |
| `data/remote/api/` | Retrofit 接口定义 | [README](data/remote/api/README.md) |
| `data/remote/dto/` | 数据传输对象（服务端 JSON ↔ Kotlin） | [README](data/remote/dto/README.md) |
| `data/remote/response/` | 统一响应包装（WanResponse、ApiResponse） | [README](data/remote/response/README.md) |
| `data/local/` | Room 数据库（Entity、DAO、Database） | [README](data/local/README.md) |
| `data/mapper/` | Dto ↔ Domain Model 双向映射 | [README](data/mapper/README.md) |
| `data/repository/` | 仓库实现（协调远程 + 本地数据源） | [README](data/repository/README.md) |
| `domain/model/` | 纯业务模型（无注解、无框架依赖） | [README](domain/model/README.md) |
| `feature/xxx/` | 功能模块（Fragment + ViewModel + Adapter） | [README](feature/README.md) |

## 依赖规则

```
feature  →  data/repository  →  data/remote + data/local
feature  →  domain/model
feature  →  common/base
data     →  common/network
common   →  无内部模块间反向依赖
```

- **feature** 可依赖 common、data、domain
- **data** 可依赖 common/network，不可依赖 feature 或 domain（domain 由 mapper 桥接）
- **domain** 不依赖任何其他包
- **common** 不依赖 data、domain、feature
