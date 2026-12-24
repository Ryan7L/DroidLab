package per.goweii.wanandroid.data.remote.response

/**
 * 各平台响应 → [WanResponse] 转换扩展。
 *
 * 将不同 API 的响应格式统一转换为 [WanResponse]，以便上层代码只处理一种响应类型。
 * 转换规则：成功码统一映射为 `code = 0`，失败时保留原始错误信息。
 */

/** 将热点列表响应映射为 [WanResponse]：`"200"` 转为 `0`，其余统一映射为 `-1`。 */
fun <T> TrendingResponse<T>.toWanResponse(): WanResponse<List<T>> = WanResponse(
    data = data,
    code = if (isSuccess) WanResponse.SUCCESS_CODE else WanResponse.UNKNOWN_ERROR_CODE,
    message = msg,
)

/** 将今日诗词响应映射为 [WanResponse]：因原响应无独立 `msg` 字段，失败时回退透传 `status`。 */
fun <T> PoetryResponse<T>.toWanResponse(): WanResponse<T> = WanResponse(
    data = data,
    code = if (isSuccess) WanResponse.SUCCESS_CODE else WanResponse.UNKNOWN_ERROR_CODE,
    message = if (isSuccess) "" else status,
)

/** 将网页元数据响应映射为 [WanResponse]：`"200"` 转为 `0`，其余统一映射为 `-1`。 */
fun <T> WebsiteMetaResponse<T>.toWanResponse(): WanResponse<T> = WanResponse(
    data = data,
    code = if (isSuccess) WanResponse.SUCCESS_CODE else WanResponse.UNKNOWN_ERROR_CODE,
    message = msg,
)

/** 将开发者静态配置响应映射为 [WanResponse]，直接保留原始 [DevResponse.code] 与 [DevResponse.msg]。 */
fun <T> DevResponse<T>.toWanResponse(): WanResponse<T> = WanResponse(
    data = data,
    code = code,
    message = msg,
)
