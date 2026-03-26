package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable

/**
 *      {
 *       "name": "csdn",
 *       "host": "csdn.net",
 *       "regex": "https://.*blog.csdn.net/.*article/details/.*"
 *     }
 *
 */
@Serializable
data class WebUrlRegexDto(
    val name: String, val host: String, val regex: String
) {}