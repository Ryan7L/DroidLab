package com.ryan.wanandroid.data.remote.dto

import kotlinx.serialization.SerialName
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
 *      }
 *
 */
@Serializable
data class AppVersionDto(
    /** 新版本 APK 主下载地址 */
    val url: String,
    
    /** 主地址下载失败时使用的备用下载地址（通常是 GitHub Release） */
    @SerialName("url_backup")
    val urlBackup: String,
    
    /** 新版本的版本名，如 "2.3.6"，用于界面展示 */
    @SerialName("version_name")
    val versionName: String,
    
    /** 新版本的版本号，用于和本地 versionCode 比较判断是否需要更新 */
    @SerialName("version_code")
    val versionCode: Int,
    
    /**
     * 强更策略的版本名下限：如果本地版本名低于此版本，即使 [force] 为 false，
     * 也应视为需要强制更新。具体判断逻辑参见 UpdateUtils.shouldForceUpdate。
     */
    @SerialName("last_force_version_name")
    val lastForceVersionName: String,
    
    /**
     * 强更策略的版本号下限：如果本地 versionCode 低于此版本号，
     * 即使 [force] 为 false，也应视为需要强制更新。
     */
    @SerialName("last_force_version_code")
    val lastForceVersionCode: Int,
    
    /** 本次更新是否强制更新（true 时用户无法跳过/忽略更新弹窗） */
    val force: Boolean,
    
    /** 更新说明文案，展示在更新弹窗里，通常是多行更新日志 */
    val desc: String,
    
    /** 版本发布时间，格式 "yyyy-MM-dd"，仅用于展示 */
    val time: String
)
