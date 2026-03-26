package com.crayon.ryan.net

/**
 * 有些api 请求初始页码为 x 返回的页码却为 x+1
 * @property requestPageStart Int 请求的初始页码，在本项目中，有些为0，有些为1
 * @property responsePageStart Int 返回的初始页码，在本项目中，有些为 requestStartPage ，有些为requestStartPage+1
 * @property currPage Int 当前页面的页码
 * @property isRequestFirstPage Boolean  是否是第一次请求
 * @constructor
 */
data class PageInfo(val requestPageStart: Int = 0, val responsePageStart: Int = 0) {

    var currPage: Int = requestPageStart

    fun reset() {
        currPage = requestPageStart
    }

    val isRequestFirstPage = currPage == requestPageStart
    fun nextPage() {
        currPage++
    }

    /**
     * 更新页码 在请求页码和返回页码不对应是使用(直接将返回的页码赋予 currPage，避免出错)
     * @param page Int
     */
    fun updatePage(page: Int) {
        currPage = page
    }
}