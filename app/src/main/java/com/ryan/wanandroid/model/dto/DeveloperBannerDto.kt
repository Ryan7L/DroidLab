package com.ryan.wanandroid.model.dto

/**
 *      {
 *          "bannerList": [
 *              {
 *                  "title":"",
 *                  "url":"https://gitee.com/goweii/WanAndroidServer/raw/master/advert/banner.jpg",
 *                  "route":"wana://www.wanandroid.com/mine/about_me?second_floor=true"
 *              }
 *          ],
 *          "articleFooter": {
 *              "title":"😊请我喝杯咖啡吧☕️",
 *              "url":"https://gitee.com/goweii/WanAndroidServer/raw/master/advert/banner.jpg",
 *              "route":"wana://www.wanandroid.com/mine/about_me?second_floor=true"
 *     }
 *
 *
 */
data class DeveloperBannerDto(
    val bannerList: List<BannerDto>, val articleFooter: BannerDto
) {
    data class BannerDto(
        val title: String, val url: String, val route: String
    )
}