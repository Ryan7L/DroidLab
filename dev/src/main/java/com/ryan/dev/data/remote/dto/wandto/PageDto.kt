package com.ryan.dev.data.remote.dto.wandto

import kotlinx.serialization.Serializable

/**
 *      {
 *          "curPage": 1,
 *          "datas": [...],
 *          "offset": 0,
 *          "over": false,
 *          "pageCount": 840,
 *          "size": 20,
 *          "total": 16791
 *      }
 */
@Serializable
data class PageDto<T>(
    val curPage: Int,
    val datas: List<T>,
    val offset: Int,
    val over: Boolean,
    val pageCount: Int,
    val size: Int,
    val total: Int
)
