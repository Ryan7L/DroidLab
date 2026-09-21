# data — 数据层

负责所有数据的获取、存储和转换。

## 子包说明

| 子包 | 职责 | 详见 |
|------|------|------|
| `remote/api/` | Retrofit 接口定义 | [README](remote/api/README.md) |
| `remote/dto/` | 数据传输对象（服务端 JSON ↔ Kotlin） | [README](remote/dto/README.md) |
| `remote/response/` | 统一响应包装 | [README](remote/response/README.md) |
| `local/` | Room 本地数据库 | [README](local/README.md) |
| `mapper/` | DTO ↔ Domain Model 映射 | [README](mapper/README.md) |
| `repository/` | 仓库实现 | [README](repository/README.md) |

## 数据流向

```
ViewModel → Repository → Remote API / Local DB
                          ↓ 转换
                      Mapper (Dto ↔ Domain)
                          ↓ 返回
                      Domain Model → ViewModel
```
