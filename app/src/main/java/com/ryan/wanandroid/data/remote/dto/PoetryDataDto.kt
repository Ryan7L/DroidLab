package com.ryan.wanandroid.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * 新诗词接口 data 字段对应的结构：
 * {
 *   "source": "https://api.apishuju.com",
 *   "quotes": "好读书，不求甚解；每有会意，便欣然忘食。",
 *   "title": "五柳先生传",
 *   "content": null,
 *   "dynasty": "晋",
 *   "author": "陶渊明",
 *   "updateTime": null,
 *   "createTime": null
 * }
 */
@Serializable
data class PoetryDataDto(
    val source: String,
    val quotes: String,
    val title: String,
    val content: String? = null,
    val dynasty: String,
    val author: String,
    val updateTime: String? = null,
    val createTime: String? = null
)