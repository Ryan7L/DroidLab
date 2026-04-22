package com.ryan.wanandroid.oldModel.bean

/**
 *      {
 *          "url": "https://wanandroid.com/blogimgs/336d7db9-88b1-45e0-a18f-0531a61690ca.apk",
 *          "url_backup": "https://github.com/goweii/WanAndroid/releases/download/2.3.6/com.cuizhen.wanandroid-2.3.6-92-release.apk",
 *          "version_name": "2.3.6",
 *          "version_code": 92,
 *          "last_force_version_name": "2.3.6",
 *          "last_force_version_code": 92,
 *          "force": false,
 *          "desc": "1. 修复部分网页无法加载问题",
 *          "time": "2026-04-18"
 *   }
 *
 */
data class UpdateBean(
    val url: String,
    val url_backup: String,
    val version_name: String,
    val version_code: Int,
    val last_force_version_name: String,
    val last_force_version_code: Int,
    val force: Boolean,
    val desc: String,
    val time: String
) {
}