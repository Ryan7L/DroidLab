package com.ryan.wanandroid.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


/**
 *      {
 *          "bannerList": [
 *            {
 *              "title": "",
 *              "url": "https://gitee.com/goweii/WanAndroidServer/raw/master/advert/banner.jpg",
 *              "route": "wana://www.wanandroid.com/mine/about_me?second_floor=true"
 *            }
 *          ],
 *          "articleFooter": {
 *            "title": "😊请我喝杯咖啡吧☕️",
 *            "url": "https://gitee.com/goweii/WanAndroidServer/raw/master/advert/banner.jpg",
 *            "route": "wana://www.wanandroid.com/mine/about_me?second_floor=true"
 *          }
 *      }
 *
 * @property banners
 * @property footer
 */

@Serializable
data class DeveloperBannerDto(
    @SerialName("bannerList")
    val banners: List<BannerDto>,
    @SerialName("articleFooter")
    val footer: BannerDto
) {
}

@Serializable
data class BannerDto(
    val title: String,
    @SerialName("url")
    val imgUrl: String,
    val route: String
)