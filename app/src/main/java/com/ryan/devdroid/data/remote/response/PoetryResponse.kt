package com.ryan.devdroid.data.remote.response

import com.ryan.devdroid.data.remote.dto.PoetryDataDto
import kotlinx.serialization.Serializable
/**
 * 新诗词接口的外层响应结构：
 * {
 *   "requestId": "...",
 *   "code": 200,
 *   "message": "正常响应",
 *   "data": { ... }
 * }
 */
@Serializable
data class PoetryResponse(
    val requestId: String,
    val code: Int,
    val message: String,
    val data: PoetryDataDto
)