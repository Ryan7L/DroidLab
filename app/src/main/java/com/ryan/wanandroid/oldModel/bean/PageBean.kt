package com.ryan.wanandroid.oldModel.bean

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
data class PageBean<T>(
    val curPage: Int,
    val datas: List<T>,
    val offset: Int,
    val over: Boolean,
    val pageCount: Int,
    val size: Int,
    val total: Int
)
