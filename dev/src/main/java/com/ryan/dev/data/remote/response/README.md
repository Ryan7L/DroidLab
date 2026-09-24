# data/remote/response — 统一响应包装

定义服务端响应的统一外层结构。

## 文件说明

| 文件 | 适用场景 |
|------|---------|
| `WanResponse.kt` | WanAndroid API（errorCode/errorMsg/data） |
| `TrendingResponse.kt` | 第三方热门趋势 API（status/msg/data） |

## WanResponse 结构

```json
{
    "data": ...,
    "errorCode": 0,     // 0=成功, -1=失败, -1001=登录失效
    "errorMsg": ""
}
```

## 使用规范

- Retrofit 接口返回值统一用 `WanResponse<T>` 包装
- 解包时判断 `errorCode == 0` 再取 `data`
- 其他服务的响应格式在此目录下新增对应的 Response 类
