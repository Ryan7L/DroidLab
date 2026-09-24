package com.ryan.wanandroid.domain.model

data class AppVersionModel(
    /** 新版本 APK 主下载地址 */
    val url: String,
    
    /** 主地址下载失败时使用的备用下载地址（通常是 GitHub Release） */
    val urlBackup: String,
    
    /** 新版本的版本名，如 "2.3.6"，用于界面展示 */
    val versionName: String,
    
    /** 新版本的版本号，用于和本地 versionCode 比较判断是否需要更新 */
    val versionCode: Int,
    
    /**
     * 强更策略的版本名下限：如果本地版本名低于此版本，即使 [force] 为 false，
     * 也应视为需要强制更新。具体判断逻辑参见 UpdateUtils.shouldForceUpdate。
     */
    val lastForceVersionName: String,
    
    /**
     * 强更策略的版本号下限：如果本地 versionCode 低于此版本号，
     * 即使 [force] 为 false，也应视为需要强制更新。
     */
    val lastForceVersionCode: Int,
    
    /** 本次更新是否强制更新（true 时用户无法跳过/忽略更新弹窗） */
    val force: Boolean,
    
    /** 更新说明文案，展示在更新弹窗里，通常是多行更新日志 */
    val desc: String,
    
    /** 版本发布时间，格式 "yyyy-MM-dd"，仅用于展示 */
    val time: String
)
