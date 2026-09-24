# common/network — 网络基础设施

封装 Retrofit + OkHttp3 的完整网络栈，提供类型安全的 API 服务获取接口。

## 文件说明

| 文件 | 职责 |
|------|------|
| `ApiService.kt` | API 服务标记接口，所有 Retrofit 接口需继承此接口 |
| `ApiResponse.kt` | 统一响应包装（code/message/data）+ `unwrap()` 解包扩展 |
| `ApiException.kt` | 业务异常，由 `unwrap()` 在 errorCode ≠ 0 时抛出 |
| `NetworkConfig.kt` | 全局网络配置（BaseUrl、超时、日志级别、拦截器等） |
| `RetrofitClient.kt` | Retrofit/OkHttpClient 实例管理（单例 + 缓存） |
| `TrustAllCerts.kt` | 开发环境 SSL 证书信任（仅 Debug 生效） |

## 子包

| 子包 | 职责 |
|------|------|
| `event/` | OkHttp 性能监控（DNS/TCP/TLS/响应各阶段耗时） |
| `interceptor/` | 业务拦截器（无网络时自动降级使用缓存） |
| `mock/` | Mock 拦截器（Debug 环境返回模拟数据，不发真实请求） |

## 使用规范

- 新增 API 接口：创建 `data/remote/api/XxxApi.kt`，继承 `ApiService`
- 响应包装：WanAndroid 接口用 `WanResponse<T>`，其他服务用 `ApiResponse<T>`
- 不要直接创建 Retrofit 实例，统一通过 `RetrofitClient.getService()` 获取
