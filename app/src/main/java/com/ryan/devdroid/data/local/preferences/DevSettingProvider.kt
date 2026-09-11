package com.ryan.devdroid.data.local.preferences

import android.content.Context
import com.ryan.devdroid.data.local.room.entity.HostRuleType
import com.ryan.devdroid.data.repository.DevHostRuleRepository
import com.ryan.devdroid.data.repository.SettingsRepository
import com.ryan.devdroid.domain.HostRuleModel
import com.ryan.wanandroid.common.utils.ThemeMode
import kotlinx.coroutines.flow.Flow

/**
 * DevDroid 统一设置入口（门面）。
 *
 * 自身不持有任何存储逻辑，全部委托给：
 *   - [SettingsRepository] —— 简单设置项（DataStore）
 *   - [DevHostRuleRepository] —— Host 拦截规则（Room）
 *
 * 对外只暴露 [HostRuleModel]（host + type），
 * Room 内部字段不泄漏给调用方。
 *
 * 使用方式：
 *   - 设置页面修改：IdevSettingProvider.setShowQA(ctx, true)
 *   - 其他地方读取：IdevSettingProvider.showQAFlow(ctx)
 *   - 监听变化：collect 对应的 Flow
 *   - Host 规则：IdevSettingProvider.observeWhiteRules() / addRule() / deleteRule()
 */
object DevSettingProvider {

    // ========================================================================
    // 简单设置 —— 委托 SettingsRepository
    // ========================================================================

    // -------- Flow Getters --------

    fun themeModeFlow(context: Context): Flow<ThemeMode> =
        SettingsRepository.themeModeFlow(context)

    fun showReadLaterNotificationFlow(context: Context): Flow<Boolean> =
        SettingsRepository.showReadLaterNotificationFlow(context)

    fun showQAFlow(context: Context): Flow<Boolean> =
        SettingsRepository.showQAFlow(context)

    fun showTopFlow(context: Context): Flow<Boolean> =
        SettingsRepository.showTopFlow(context)

    fun showBannerFlow(context: Context): Flow<Boolean> =
        SettingsRepository.showBannerFlow(context)

    fun urlInterceptTypeFlow(context: Context): Flow<Int> =
        SettingsRepository.urlInterceptTypeFlow(context)

    fun searchHistoryMaxCountFlow(context: Context): Flow<Int> =
        SettingsRepository.searchHistoryMaxCountFlow(context)

    fun updateIgnoreDurationFlow(context: Context): Flow<Long> =
        SettingsRepository.updateIgnoreDurationFlow(context)

    // -------- Suspend Setters --------

    suspend fun setThemeMode(context: Context, mode: ThemeMode) =
        SettingsRepository.setThemeMode(context, mode)

    suspend fun setShowReadLaterNotification(context: Context, value: Boolean) =
        SettingsRepository.setShowReadLaterNotification(context, value)

    suspend fun setShowQA(context: Context, value: Boolean) =
        SettingsRepository.setShowQA(context, value)

    suspend fun setShowTop(context: Context, value: Boolean) =
        SettingsRepository.setShowTop(context, value)

    suspend fun setShowBanner(context: Context, value: Boolean) =
        SettingsRepository.setShowBanner(context, value)

    suspend fun setUrlInterceptType(context: Context, type: Int) =
        SettingsRepository.setUrlInterceptType(context, type)

    suspend fun setSearchHistoryMaxCount(context: Context, count: Int) =
        SettingsRepository.setSearchHistoryMaxCount(context, count)

    suspend fun setUpdateIgnoreDuration(context: Context, duration: Long) =
        SettingsRepository.setUpdateIgnoreDuration(context, duration)

    // ========================================================================
    // Host 拦截规则 —— 委托 HostRuleRepository（对外返回 HostRuleModel）
    // ========================================================================

    // -------- 观察（Flow）--------

    fun observeAllRules(): Flow<List<HostRuleModel>> =
        DevHostRuleRepository.observeAll()

    fun observeWhiteRules(): Flow<List<HostRuleModel>> =
        DevHostRuleRepository.observeWhiteRules()

    fun observeBlackRules(): Flow<List<HostRuleModel>> =
        DevHostRuleRepository.observeBlackRules()

    fun observeEnabledRules(): Flow<List<HostRuleModel>> =
        DevHostRuleRepository.observeEnabledRules()

    fun observeRule(host: String): Flow<HostRuleModel?> =
        DevHostRuleRepository.observeByHost(host)

    // -------- 一次性读取（suspend）--------

    suspend fun getAllRules(): List<HostRuleModel> =
        DevHostRuleRepository.getAll()

    suspend fun getWhiteRules(): List<HostRuleModel> =
        DevHostRuleRepository.getWhiteRules()

    suspend fun getBlackRules(): List<HostRuleModel> =
        DevHostRuleRepository.getBlackRules()

    suspend fun getEnabledWhiteRules(): List<HostRuleModel> =
        DevHostRuleRepository.getEnabledRules(HostRuleType.WHITE)

    suspend fun getEnabledBlackRules(): List<HostRuleModel> =
        DevHostRuleRepository.getEnabledRules(HostRuleType.BLACK)

    suspend fun getRule(host: String): HostRuleModel? =
        DevHostRuleRepository.getByHost(host)

    // -------- 修改（suspend）--------

    suspend fun addRule(host: String, type: HostRuleType, enabled: Boolean = true) =
        DevHostRuleRepository.addRule(host, type, enabled)

    suspend fun updateRuleEnabled(host: String, enabled: Boolean) =
        DevHostRuleRepository.updateEnabled(host, enabled)

    suspend fun updateRuleType(host: String, type: HostRuleType) =
        DevHostRuleRepository.updateType(host, type)

    suspend fun updateRule(host: String, type: HostRuleType, enabled: Boolean) =
        DevHostRuleRepository.updateRule(host, type, enabled)

    suspend fun deleteRule(host: String) =
        DevHostRuleRepository.deleteRule(host)
}
