package com.ryan.dev.data.remote.response

import com.ryan.dev.common.network.ApiResponse

/**
 * 各平台响应 → [WanResponse] 转换扩展
 *
 * 将不同 API 的响应格式统一转换为 [WanResponse]，以便上层代码只处理一种响应类型。
 *
 * 转换规则：成功码统一映射为 `code = 0`，失败时保留原始错误信息。
 */

// ── ApiResponse → WanResponse ─────────────────────────────────────────────

/**
 * [ApiResponse] → [WanResponse]
 *
 * 两者结构相似，直接映射：
 * - `code == 0` → 成功（`code = 0`）
 * - `data` / `message` 字段直接传递
 */
fun <T> ApiResponse<T>.toWanResponse(): WanResponse<T> = WanResponse(
    data = data,
    code = if (isSuccess) 0 else code,
    message = message ?: ""
)

// ── TrendingResponse → WanResponse ────────────────────────────────────────

/**
 * [TrendingResponse] → [WanResponse]
 *
 * 热点新闻 API 成功码为 `status == "200"`，转换为 `code = 0`。
 * data 始终为 `List<T>`（空列表表示无数据）。
 */
fun <T> TrendingResponse<T>.toWanResponse(): WanResponse<List<T>> = WanResponse(
    data = data,
    code = if (status == "200") 0 else -1,
    message = msg
)

// ── PoetryResponse → WanResponse ──────────────────────────────────────────

/**
 * [PoetryResponse] → [WanResponse]
 *
 * 诗词 API 成功码为 `status == "success"`，转换为 `code = 0`。
 * 响应体无 message 字段，失败时以 status 作为错误信息。
 */
fun <T> PoetryResponse<T>.toWanResponse(): WanResponse<T> = WanResponse(
    data = data,
    code = if (isSuccess) 0 else -1,
    message = if (isSuccess) "" else status
)

// ── WebsiteMetaResponse → WanResponse ─────────────────────────────────────

/**
 * [WebsiteMetaResponse] → [WanResponse]
 *
 * 网站元信息 API 成功码为 `status == "200"`，转换为 `code = 0`。
 */
fun <T> WebsiteMetaResponse<T>.toWanResponse(): WanResponse<T> = WanResponse(
    data = data,
    code = if (status == "200") 0 else -1,
    message = msg
)

fun<T> DevResponse<T>.toWanResponse(): WanResponse<T> = WanResponse(
    data = data,
    code = code,
    message = msg
)
