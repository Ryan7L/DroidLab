package com.ryan.wanandroid.common.utils

import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.domain.model.AppVersionModel
import java.util.Calendar

/**
 * App 版本更新工具类
 *
 * 职责：
 * 1. 判断远端版本是否比本地新（含 beta 版本比较）
 * 2. 判断是否需要提示更新 / 是否需要强制更新
 * 3. 记录用户"忽略更新"的版本与时间，用于冷却期控制
 *
 */
object AppUpdateManager {
    
    private const val SP_NAME = "update"
    
    private const val KEY_LAST_CHECK_TIME = "KEY_LAST_CHECK_TIME"
    private const val KEY_IGNORE_VERSION_CODE = "KEY_VERSION_CODE"
    private const val KEY_IGNORE_TIME = "KEY_TIME"
    private const val KEY_IGNORE_BETA_VERSION_CODE = "KEY_BETA_VERSION_CODE"
    private const val KEY_IGNORE_BETA_VERSION_NAME = "KEY_BETA_VERSION_NAME"
    
    private const val KEY_IGNORE_BETA_TIME = "KEY_BETA_TIME"
    
    private const val BETA_TAG = "beta"
    
    private val spUtils by lazy { SPUtils.newInstance(SP_NAME) }
    
    /** 是否开启应用内更新功能（由构建配置控制） */
    val isEnabled: Boolean
        get() = BuildConfig.ENABLE_IN_APP_UPDATE
    
    /**
     * 忽略正式版本更新：记录被忽略的版本号与忽略时间，
     * 在冷却期内（见 [SettingUtils.getUpdateIgnoreDuration]）不再提示该版本更新
     */
    fun ignore(versionCode: Int) {
        spUtils.save(KEY_IGNORE_VERSION_CODE, versionCode)
        spUtils.save(KEY_IGNORE_TIME, System.currentTimeMillis())
    }
    
    /** 忽略 beta 版本更新：记录被忽略的 beta 版本号/版本名与忽略时间 */
    fun ignoreBeta(versionName: String, versionCode: Int) {
        spUtils.save(KEY_IGNORE_BETA_VERSION_NAME, versionName)
        spUtils.save(KEY_IGNORE_BETA_VERSION_CODE, versionCode)
        spUtils.save(KEY_IGNORE_BETA_TIME, System.currentTimeMillis())
    }
    
    fun shouldUpdate(appVersionModel: AppVersionModel): Boolean {
        if (!isEnabled) return false
        return shouldUpdate(appVersionModel.versionCode, appVersionModel.versionName)
    }
    
    /**
     * 是否需要提示正式版本更新
     * 条件：功能开启 且 远端版本更新 且（用户未忽略该版本 或 忽略时间已超过冷却期）
     */
    fun shouldUpdate(versionCode: Int, versionName: String): Boolean {
        if (!isEnabled) return false
        if (!isNewest(versionCode, versionName)) return false
        
        val ignoredVersionCode = spUtils.get(KEY_IGNORE_VERSION_CODE, 0)
        if (versionCode > ignoredVersionCode) return true
        
        val ignoredTime = spUtils.get(KEY_IGNORE_TIME, 0L)
        val elapsed = System.currentTimeMillis() - ignoredTime
        return elapsed > SettingUtils.getInstance().updateIgnoreDuration
    }
    
    fun shouldForceUpdate(appVersionModel: AppVersionModel): Boolean {
        if (!isEnabled) return false
        return shouldForceUpdate(
            isForce = appVersionModel.force,
            remoteVersionCode = appVersionModel.versionCode,
            remoteVersionName = appVersionModel.versionName,
            lastForceVersionCode = appVersionModel.lastForceVersionCode,
            lastForceVersionName = appVersionModel.lastForceVersionName
        )
    }
    
    /**
     * 是否需要强制更新
     *
     * 规则：
     * 1. 若"上一次强制更新版本"比本地新 —— 说明本地已经落后于某个强制更新节点，必须强更
     * 2. 否则，若当前远端版本比本地新，是否强更由远端下发的 [isForce] 标记决定
     * 3. 若当前远端版本并不比本地新，则不需要强更
     */
    fun shouldForceUpdate(
        isForce: Boolean,
        remoteVersionCode: Int,
        remoteVersionName: String,
        lastForceVersionCode: Int,
        lastForceVersionName: String
    ): Boolean {
        if (!isEnabled) return false
        
        if (isNewest(lastForceVersionCode, lastForceVersionName)) return true
        if (isNewest(remoteVersionCode, remoteVersionName)) return isForce
        return false
    }
    
    fun shouldUpdateBeta(appVersionModel: AppVersionModel): Boolean {
        if (!isEnabled) return false
        return shouldUpdateBeta(appVersionModel.versionCode, appVersionModel.versionName)
    }
    
    /**
     * 是否需要提示 beta 版本更新
     * 条件：功能开启 且 远端版本更新 且（版本号更新 或 beta 序号更新 或 忽略时间已超过冷却期）
     */
    fun shouldUpdateBeta(versionCode: Int, versionName: String): Boolean {
        if (!isEnabled) return false
        if (!isNewest(versionCode, versionName)) return false
        
        val ignoredVersionCode = spUtils.get(KEY_IGNORE_BETA_VERSION_CODE, 0)
        if (versionCode > ignoredVersionCode) return true
        
        val ignoredVersionName = spUtils.get(KEY_IGNORE_BETA_VERSION_NAME, "")
        if (parseBetaSequence(versionName) > parseBetaSequence(ignoredVersionName)) return true
        
        val ignoredTime = spUtils.get(KEY_IGNORE_BETA_TIME, 0L)
        val elapsed = System.currentTimeMillis() - ignoredTime
        return elapsed > SettingUtils.getInstance().updateIgnoreDuration
    }
    
    fun isNewest(appVersionModel: AppVersionModel): Boolean {
        val localVersionCode = com.ryan.dev.common.utils.AppManager.versionCode.toInt()
        val localVersionName = com.ryan.dev.common.utils.AppManager.versionName
        return isNewest(
            localVersionCode,
            localVersionName,
            appVersionModel.versionCode,
            appVersionModel.versionName
        )
    }
    
    fun isNewest(remoteVersionCode: Int, remoteVersionName: String): Boolean {
        val localVersionCode = com.ryan.dev.common.utils.AppManager.versionCode.toInt()
        val localVersionName = com.ryan.dev.common.utils.AppManager.versionName
        return isNewest(localVersionCode, localVersionName, remoteVersionCode, remoteVersionName)
    }
    
    /**
     * 比较两个版本的新旧
     *
     * 规则：
     * 1. 版本号（versionCode）大的即为新版本
     * 2. 版本号相同时，若本地不是 beta 版，则认为本地已是最新（正式版视为不落后于任何同版本号的版本）
     * 3. 版本号相同且本地是 beta 版：远端非 beta 则视为更新；否则比较 beta 序号
     */
    fun isNewest(
        oldVersionCode: Int, oldVersionName: String, newVersionCode: Int, newVersionName: String
    ): Boolean {
        if (newVersionCode != oldVersionCode) return newVersionCode > oldVersionCode
        
        val isOldBeta = oldVersionName.contains(BETA_TAG)
        val isNewBeta = newVersionName.contains(BETA_TAG)
        if (!isOldBeta) return false
        if (!isNewBeta) return true
        
        return parseBetaSequence(newVersionName) > parseBetaSequence(oldVersionName)
    }
    
    /**
     * 从版本名中解析 beta 序号，例如 "1.2.3-beta2" -> 2。
     * 格式不匹配或解析失败时返回 0
     */
    private fun parseBetaSequence(versionName: String): Int {
        if (!versionName.contains(BETA_TAG)) return 0
        val parts = versionName.split(BETA_TAG)
        if (parts.size != 2) return 0
        return parts[1].toIntOrNull() ?: 0
    }
    
    /**
     * 判断"今天"是否已经检查过更新，并在调用后把"最近检查时间"刷新为当前时间。
     *
     * 注意：这是一个带副作用的查询方法——每次调用都会写入新的检查时间，
     * 调用即代表"本次已记为检查过"，不要用它做无副作用的重复判断。
     */
    fun hasCheckedTodayAndRefresh(): Boolean {
        val lastCheckTime = spUtils.get(KEY_LAST_CHECK_TIME, 0L)
        val now = System.currentTimeMillis()
        spUtils.save(KEY_LAST_CHECK_TIME, now)
        return isSameDay(lastCheckTime, now)
    }
    
    /**
     * 判断两个时间戳是否为同一天。
     * 原 Java 实现使用 Date.getDay()——该方法返回的是"星期几"(0-6)而非"几号"，
     * 是个隐藏 bug，这里改用 Calendar 按"年份 + 一年中的第几天"正确判断
     */
    private fun isSameDay(time1: Long, time2: Long): Boolean {
        val cal1 = Calendar.getInstance().apply { timeInMillis = time1 }
        val cal2 = Calendar.getInstance().apply { timeInMillis = time2 }
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) && cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(
            Calendar.DAY_OF_YEAR
        )
    }
}