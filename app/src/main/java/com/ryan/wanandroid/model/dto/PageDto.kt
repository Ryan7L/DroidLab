package com.ryan.wanandroid.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *      {
 *        "curPage": 2,
 *        "datas": [],
 *        "offset": 20,
 *        "over": false,
 *        "pageCount": 821,
 *        "size": 20,
 *        "total": 16406
 *      }
 */
@Serializable
data class PageDto<T>(
    @SerialName("curPage")
    val currPage: Int,
    @SerialName("datas") val data: List<T>,
    val offset: Int,
    val over: Boolean,
    val pageCount: Int,
    val size: Int,
    val total: Int
)