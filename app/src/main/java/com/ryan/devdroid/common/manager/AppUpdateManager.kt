package com.ryan.devdroid.common.manager//package com.crayon.devdroid.commom.manager
//
//import com.ryan.droidlab.utils.AppInfoUtils
//import com.ryan.droidlab.utils.SPUtils
//import com.ryan.wanandroid.BuildConfig
//import com.ryan.wanandroid.model.model.AppUpdateModel
//import java.util.Calendar
//
///**
// * 应用更新工具类
// *
// * 负责管理正式版与 Beta 版的更新检测逻辑，包括：
// * - 是否需要更新 / 强制更新的判断
// * - 忽略某个版本的记录与读取
// * - Beta 版本号的解析
// * - 今日是否已检查过更新的记录
// */
//object AppUpdateManager {
//    private const val SP_NAME = "update"
//
//    /** 上次检查更新的时间戳 key */
//    private const val KEY_LAST_CHECK_TIME = "KEY_LAST_CHECK_TIME"
//
//    /** 正式版：用户选择忽略的版本号 key */
//    private const val KEY_VERSION_CODE = "KEY_VERSION_CODE"
//
//    /** 正式版：用户选择忽略时的时间戳 key */
//    private const val KEY_TIME = "KEY_TIME"
//
//    /** Beta 版：用户选择忽略的版本号 key */
//    private const val KEY_BETA_VERSION_CODE = "KEY_BETA_VERSION_CODE"
//
//    /** Beta 版：用户选择忽略的版本名 key */
//    private const val KEY_BETA_VERSION_NAME = "KEY_BETA_VERSION_NAME"
//
//    /**
//     * Beta 版：用户选择忽略时的时间戳 key。
//     * 注意：SP 中实际存储的 key 字符串为 "KEY_TEST_TIME"，
//     * 为保持与已有数据兼容，不修改该字符串值。
//     */
//    private const val KEY_BETA_TIME = "KEY_TEST_TIME"
//
//    /** Beta 版本名称中的标识字符串，例如 "1.0.0beta2" */
//    private const val BETA = "beta"
//
//    /** SharedPreferences 工具，用于持久化忽略记录和检查时间 */
//    private val spUtils = SPUtils.newInstance(SP_NAME)
//
//    // ─────────────────────────────────────────────────────────────────────────
//    // 功能开关
//    // ─────────────────────────────────────────────────────────────────────────
//
//    /**
//     * 应用内更新功能是否已启用。
//     * 由 BuildConfig 控制，便于不同渠道包差异化配置。
//     */
//    fun isEnabled(): Boolean = BuildConfig.ENABLE_IN_APP_UPDATE
//
//    // ─────────────────────────────────────────────────────────────────────────
//    // 正式版更新
//    // ─────────────────────────────────────────────────────────────────────────
//
//    /**
//     * 记录用户忽略了指定正式版本。
//     * 同时保存忽略时的时间戳，用于计算忽略时长是否已到期。
//     *
//     * @param versionCode 被忽略的版本号
//     */
//    fun ignore(versionCode: Int) {
//        spUtils.save(KEY_VERSION_CODE, versionCode)
//        spUtils.save(KEY_TIME, System.currentTimeMillis())
//    }
//
//    /**
//     * 根据 [AppUpdateDto] 判断是否需要弹出正式版更新提示。
//     *
//     * @param model 服务端返回的更新信息
//     * @return true 表示需要提示更新
//     */
//    fun shouldUpdate(model: AppUpdateModel): Boolean {
//        if (!isEnabled()) return false
//        return shouldUpdate(model.versionCode, model.versionName)
//    }
//
//    /**
//     * 根据版本号和版本名判断是否需要弹出正式版更新提示。
//     *
//     * 判断逻辑：
//     * 1. 功能未启用 → 不更新
//     * 2. 服务端版本不比本地新 → 不更新
//     * 3. 服务端版本号大于用户忽略的版本号 → 需要更新（新版本不应被旧的忽略记录屏蔽）
//     * 4. 版本号相同但忽略时长已超过设置的间隔 → 需要更新（定期重新提醒）
//     *
//     * @param versionCode 服务端版本号
//     * @param versionName 服务端版本名
//     * @return true 表示需要提示更新
//     */
//    fun shouldUpdate(versionCode: Int, versionName: String): Boolean {
//        if (!isEnabled()) return false
//        if (!isNewest(versionCode, versionName)) return false
//        val ignoredVersionCode = spUtils.get(KEY_VERSION_CODE, 0)
//        if (versionCode > ignoredVersionCode) return true
//        val currTime = System.currentTimeMillis()
//        val ignoreTime = spUtils.get(KEY_TIME, 0L)
//        val duration = SettingUtils.getInstance().updateIgnoreDuration
//        return currTime - ignoreTime > duration
//    }
//
//    /**
//     * 根据 [AppUpdateDto] 判断是否需要强制更新。
//     *
//     * @param model 服务端返回的更新信息
//     * @return true 表示需要强制更新，用户无法跳过
//     */
//    fun shouldForceUpdate(model: AppUpdateModel): Boolean {
//        if (!isEnabled()) return false
//        return shouldForceUpdate(
//            isForce = model.isForceUpdate,
//            remoteVersionCode = model.versionCode,
//            remoteVersionName = model.versionName,
//            lastForceVersionCode = model.minForceVersionCode,
//            lastForceVersionName = model.minForceVersionName
//        )
//    }
//
//    /**
//     * 根据具体参数判断是否需要强制更新。
//     *
//     * 判断逻辑（优先级从高到低）：
//     * 1. 上一个标记为强制的版本比本地新 → 无论当前版本是否强制，都必须强制更新
//     * 2. 当前版本比本地新，且当前版本标记为强制 → 强制更新
//     * 3. 其他情况 → 不强制
//     *
//     * @param isForce 当前服务端版本是否标记为强制更新
//     * @param remoteVersionCode 当前服务端版本号
//     * @param remoteVersionName 当前服务端版本名
//     * @param lastForceVersionCode 最后一个被标记为强制更新的版本号
//     * @param lastForceVersionName 最后一个被标记为强制更新的版本名
//     * @return true 表示需要强制更新
//     */
//    fun shouldForceUpdate(
//        isForce: Boolean,
//        remoteVersionCode: Int,
//        remoteVersionName: String,
//        lastForceVersionCode: Int,
//        lastForceVersionName: String,
//    ): Boolean {
//        if (!isEnabled()) return false
//        // 上一个强制版本仍比本地新，说明用户跳过了强制版本，必须强制
//        if (isNewest(lastForceVersionCode, lastForceVersionName)) return true
//        // 当前版本比本地新，且当前版本本身标记为强制
//        if (isNewest(remoteVersionCode, remoteVersionName)) return isForce
//        return false
//    }
//
//    // ─────────────────────────────────────────────────────────────────────────
//    // Beta 版更新
//    // ─────────────────────────────────────────────────────────────────────────
//
//    /**
//     * 记录用户忽略了指定 Beta 版本。
//     * Beta 版忽略需同时保存版本名，用于比较 beta 序号。
//     *
//     * @param versionName 被忽略的版本名（如 "1.0.0beta2"）
//     * @param versionCode 被忽略的版本号
//     */
//    fun ignoreBeta(versionName: String, versionCode: Int) {
//        spUtils.save(KEY_BETA_VERSION_NAME, versionName)
//        spUtils.save(KEY_BETA_VERSION_CODE, versionCode)
//        spUtils.save(KEY_BETA_TIME, System.currentTimeMillis())
//    }
//
//    /**
//     * 根据 [AppUpdateDto] 判断是否需要弹出 Beta 版更新提示。
//     *
//     * @param model 服务端返回的更新信息
//     * @return true 表示需要提示 Beta 更新
//     */
//    fun shouldUpdateBeta(model: AppUpdateModel): Boolean {
//        if (!isEnabled()) return false
//        return shouldUpdateBeta(model.versionCode, model.versionName)
//    }
//
//    /**
//     * 根据版本号和版本名判断是否需要弹出 Beta 版更新提示。
//     *
//     * 判断逻辑：
//     * 1. 功能未启用 → 不更新
//     * 2. 服务端版本不比本地新 → 不更新
//     * 3. 服务端版本号大于忽略的版本号 → 需要更新
//     * 4. 版本号相同，但服务端 beta 序号大于忽略的 beta 序号 → 需要更新
//     * 5. beta 序号相同，但忽略时长已超过设置的间隔 → 需要更新
//     *
//     * @param versionCode 服务端版本号
//     * @param versionName 服务端版本名（如 "1.0.0beta2"）
//     * @return true 表示需要提示 Beta 更新
//     */
//    fun shouldUpdateBeta(versionCode: Int, versionName: String): Boolean {
//        if (!isEnabled()) return false
//        if (!isNewest(versionCode, versionName)) return false
//        val ignoredVersionCode = spUtils.get(KEY_BETA_VERSION_CODE, 0)
//        if (versionCode > ignoredVersionCode) return true
//        val ignoredVersionName = spUtils.get(KEY_BETA_VERSION_NAME, "")
//        val ignoredBetaCode = getBetaCode(ignoredVersionName)
//        val remoteBetaCode = getBetaCode(versionName)
//        if (remoteBetaCode > ignoredBetaCode) return true
//        val currTime = System.currentTimeMillis()
//        val ignoreTime = spUtils.get(KEY_BETA_TIME, 0L)
//        val duration = SettingUtils.getInstance().updateIgnoreDuration
//        return currTime - ignoreTime > duration
//    }
//
//    // ─────────────────────────────────────────────────────────────────────────
//    // 版本比较
//    // ─────────────────────────────────────────────────────────────────────────
//
//    /**
//     * 判断 [AppUpdateDto] 中的版本是否比当前本地版本更新。
//     *
//     * @param model 服务端返回的更新信息
//     * @return true 表示服务端版本更新
//     */
//    fun isNewest(model: AppUpdateModel): Boolean {
//        val localCode = AppInfoUtils.getVersionCode()
//        val localName = AppInfoUtils.getVersionName()
//        return isNewest(localCode, localName, model.versionCode, model.versionName)
//    }
//
//    /**
//     * 判断给定版本是否比当前本地版本更新。
//     *
//     * @param remoteCode 待比较的版本号
//     * @param remoteName 待比较的版本名
//     * @return true 表示给定版本更新
//     */
//    fun isNewest(remoteCode: Int, remoteName: String): Boolean {
//        val localCode = AppInfoUtils.getVersionCode()
//        val localName = AppInfoUtils.getVersionName()
//        return isNewest(localCode, localName, remoteCode, remoteName)
//    }
//
//    /**
//     * 比较两个版本，判断 remote 是否比 local 更新。
//     *
//     * 比较规则（优先级从高到低）：
//     * 1. 版本号（versionCode）更大 → 更新
//     * 2. 版本号更小 → 不更新
//     * 3. 版本号相同时，比较是否为 beta：
//     *    - 本地非 beta，无论 remote 是否 beta → 不更新（正式版不降级为 beta）
//     *    - 本地是 beta，remote 是正式版 → 更新（beta 升正式）
//     *    - 本地和 remote 都是 beta → 比较 beta 序号，序号更大则更新
//     *
//     * @param localCode  本地版本号
//     * @param localName  本地版本名
//     * @param remoteCode 服务端版本号
//     * @param remoteName 服务端版本名
//     * @return true 表示服务端版本比本地更新
//     */
//    fun isNewest(localCode: Int, localName: String, remoteCode: Int, remoteName: String): Boolean {
//        if (remoteCode > localCode) return true
//        if (remoteCode < localCode) return false
//        // 版本号相同，进一步比较 beta 信息
//        val isLocalBeta = localName.contains(BETA)
//        val isRemoteBeta = remoteName.contains(BETA)
//        if (!isLocalBeta) return false           // 本地是正式版，不降级
//        if (!isRemoteBeta) return true           // 本地是 beta，remote 是正式版，可升级
//        // 两者都是 beta，比较 beta 序号
//        val localBetaCode = getBetaCode(localName)
//        val remoteBetaCode = getBetaCode(remoteName)
//        return remoteBetaCode > localBetaCode
//    }
//
//    // ─────────────────────────────────────────────────────────────────────────
//    // 工具方法
//    // ─────────────────────────────────────────────────────────────────────────
//
//    /**
//     * 从版本名中解析 beta 序号。
//     *
//     * 规则：版本名格式为 "x.x.xbetaN"，取 "beta" 后的数字部分。
//     * 解析失败时返回 0。
//     *
//     * 示例：
//     * - "1.0.0beta2" → 2
//     * - "1.0.0beta"  → 0（无序号）
//     * - "1.0.0"      → 0（非 beta）
//     *
//     * @param versionName 版本名字符串
//     * @return beta 序号，非 beta 或解析失败时返回 0
//     */
//    private fun getBetaCode(versionName: String): Int {
//        if (!versionName.contains(BETA)) return 0
//        val parts = versionName.split(BETA)
//        if (parts.size != 2) return 0
//        return parts[1].toIntOrNull() ?: 0
//    }
//
//    /**
//     * 判断今天是否已经检查过更新，并同时记录本次检查时间。
//     *
//     * 注意：此方法有副作用，每次调用都会将当前时间写入 SP，
//     * 请避免在不需要记录的场景下调用。
//     *
//     * @return true 表示今天已经检查过（上次检查时间与当前时间是同一天）
//     */
//    /**
//     * 判断今天是否已经检查过更新，并同时记录本次检查时间。
//     *
//     * 注意：此方法有副作用，每次调用都会将当前时间写入 SP，
//     * 请避免在不需要记录的场景下调用。
//     *
//     * @return true 表示今天已经检查过（上次检查时间与当前时间是同一天）
//     */
//    fun isTodayChecked(): Boolean {
//        val last = spUtils.get(KEY_LAST_CHECK_TIME, 0L)
//        val curr = System.currentTimeMillis()
//        spUtils.save(KEY_LAST_CHECK_TIME, curr)
//
//        val lastCal = Calendar.getInstance().apply { timeInMillis = last }
//        val currCal = Calendar.getInstance().apply { timeInMillis = curr }
//
//        return lastCal.get(Calendar.YEAR) == currCal.get(Calendar.YEAR) && lastCal.get(Calendar.DAY_OF_YEAR) == currCal.get(
//            Calendar.DAY_OF_YEAR
//        )
//    }
//}