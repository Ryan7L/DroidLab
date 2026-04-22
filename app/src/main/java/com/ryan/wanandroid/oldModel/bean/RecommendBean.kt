package com.ryan.wanandroid.oldModel.bean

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
data class RecommendBean(
    val bannerList: List<BannerBean>, val articleFooter: BannerBean
) {
    data class BannerBean(
        val title: String, val url: String, val route: String
    )
}


