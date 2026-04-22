package com.ryan.wanandroid.model.dto

import com.google.gson.annotations.SerializedName

/**
 *      {
 *          "curPage": 1,
 *          "datas": [...],
 *          "offset": 0,
 *          "over": false,
 *          "pageCount": 4783,
 *          "size": 30,
 *          "total": 143476
 *      }
 *
 * @param T
 */
data class PageDto<T>(
    /**
     * 当前页数
     */
    val curPage: Int,
    /**
     * 数据
     */
    val datas: List<T>,
    /**
     * 偏移量(当前页数据在“整个列表”中的起始下标)
     */
    val offset: Int,
    /**
     * 是否结束(是否是最后一页)
     */
    val over: Boolean,
    /**
     * 总页数
     */
    val pageCount: Int,
    /**
     * 每页数量
     */
    val size: Int,
    /**
     * 总数据量
     */
    val total: Int
)