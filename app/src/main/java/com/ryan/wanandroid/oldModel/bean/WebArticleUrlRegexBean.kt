package com.ryan.wanandroid.oldModel.bean

/**
 *      {
 *             "name": "csdn",
 *             "host": "csdn.net",
 *             "regex": "https://.*blog.csdn.net/.*article/details/.*",
 *              "_host": "mp.weixin.qq.com",
 *             "_regex": "https://mp.weixin.qq.com/s/.*"
 *         }
 *
 */
data class WebArticleUrlRegexBean(
    val name: String,
    val host: String,
    val regex: String,
    val _host: String,
    val _regex: String
) {
}