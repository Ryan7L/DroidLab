package com.ryan.wanandroid.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *      {
 *          "url": "https://www.wanandroid.com/blogimgs/27890c74-af7b-41b7-8b80-ad01459bb127.apk",
 *          "url_backup": "https://github.com/goweii/WanAndroid/releases/download/2.2.9/com.goweii.wanandroid-2.2.9-82-release.apk",
 *          "version_name": "2.2.9",
 *          "version_code": 82,
 *          "last_force_version_name": "2.2.8",
 *          "last_force_version_code": 81,
 *          "force": false,
 *          "desc": "1.【优化】优化使用体验",
 *          "time": "2025-01-12"
 *      }
 *
 */
@Serializable
data class AppVersionInfoDto(
    val url: String,
    @SerialName("url_backup") val urlBackup: String,
    @SerialName("version_name") val versionName: String,
    @SerialName("version_code") val versionCode: Int,
    @SerialName("last_force_version_name") val lastForceVersionName: String,
    @SerialName("last_force_version_code") val lastForceVersionCode: Int,
    val force: Boolean,
    val desc: String,
    val time: String
)