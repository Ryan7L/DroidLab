package com.crayon.droidlab.data.remote.dto

import kotlinx.serialization.Serializable

/**
 *      {
 *          "name": "项目",
 *          "url": "/project/list/1?cid=294"
 *      }
 */
@Serializable
data class TagDto(
    val name: String,
    val url: String
)
