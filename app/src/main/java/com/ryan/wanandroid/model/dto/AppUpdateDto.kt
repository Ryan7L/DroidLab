package com.ryan.wanandroid.model.dto

import kotlinx.serialization.Serializable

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
@Serializable
data class AppUpdateDto(
    /**
     * 主下载地址（APK 下载链接）
     */
    val url: String,
    /**
     * 备用下载地址（当主地址不可用时使用）
     */
    val url_backup: String,
    /**
     * 最新版本名称（用于展示）
     * 示例：2.3.6
     */
    val version_name: String,
    /**
     * 最新版本号（用于版本比较）
     * 一般用于判断是否需要升级
     */
    val version_code: Int,
    /**
     * 最低强制更新版本名称
     * 如果当前版本低于该版本，则必须强制更新
     */
    val last_force_version_name: String,
    /**
     * 最低强制更新版本号
     * 用于与本地 versionCode 比较判断是否强更
     */
    val last_force_version_code: Int,
    /**
     * 是否强制更新
     *
     * true  -> 必须更新，否则无法继续使用
     * false -> 可选更新
     *
     *  一般结合 last_force_version_code 一起使用更严谨
     */
    val force: Boolean,
    /**
     * 更新说明（版本更新内容）
     * 示例：
     * 1. 修复部分网页无法加载问题
     */
    val desc: String,
    /**
     * 发布时间（字符串格式）
     * 示例：2026-04-18
     *
     *  如果后续需要排序或计算，建议改为时间戳
     */
    val time: String
)