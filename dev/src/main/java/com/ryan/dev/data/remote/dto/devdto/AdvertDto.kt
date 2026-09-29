package com.ryan.dev.data.remote.dto.devdto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *
 *     {
 *
 * 	            "displayMode": 2,
 * 	            "showDateRanges": ["202601290000-202603032359"],
 * 	            "durationMs": 10000,
 * 	            "route": "wana://www.wanandroid.com/mine/about_me",
 * 	            "imageUrl": "https://cdn.jsdelivr.net/gh/Ryan7L/DroidLabServer@main/img/buy_me_a_coffee.jpg"
 *
 * 	   }
 *
 */
@Serializable
data class AdvertDto(
    val displayMode: Int,
    val showDateRanges: List<String>,
    @SerialName("durationMs")
    val duration: Long,
    val route: String,
    val imageUrl: String
) {
}