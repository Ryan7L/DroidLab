package com.ryan.dev.data.remote.dto.devdto

import kotlinx.serialization.Serializable

/**
 *      {
 *
 * 			"platform": "csdn",
 * 			"domain": "csdn.net",
 * 			"urlRegex": "https://.*blog.csdn.net/.*article/details/.*"
 *
 * 		}
 *
 */
@Serializable
data class ReaderRuleDto(
    val platform: String,
    val domain: String,
    val urlRegex: String
)
