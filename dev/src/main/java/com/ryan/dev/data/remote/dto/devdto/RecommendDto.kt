package com.ryan.dev.data.remote.dto.devdto

import kotlinx.serialization.Serializable

/**
 *      {
 *
 * 		"banners": [
 * 			{
 * 				"title": "",
 * 				"imageUrl": "https://cdn.jsdelivr.net/gh/Ryan7L/DroidLabServer@main/img/banner.jpg",
 * 				"route": "wana://www.wanandroid.com/mine/about_me?second_floor=true"
 * 			}
 * 		],
 * 		"articleFooter": {
 * 			"title": "😊请我喝杯咖啡吧☕️",
 * 			"imageUrl": "https://cdn.jsdelivr.net/gh/Ryan7L/DroidLabServer@main/img/banner.jpg",
 * 			"route": "wana://www.wanandroid.com/mine/about_me?second_floor=true"
 * 		}
 *
 * 	}
 *
 */
@Serializable
data class RecommendDto(
    val banners: List<RecommendBannerDto>, val articleFooter: RecommendBannerDto
)

/**
 *      {
 *
 *   				"title": "",
 *   				"imageUrl": "https://cdn.jsdelivr.net/gh/Ryan7L/DroidLabServer@main/img/banner.jpg",
 *   				"route": "wana://www.wanandroid.com/mine/about_me?second_floor=true"
 *
 *   			}
 *
 */
@Serializable
data class RecommendBannerDto(
    val title: String, val imageUrl: String, val route: String
)
