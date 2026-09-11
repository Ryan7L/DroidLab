package com.ryan.devdroid.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ryan.wanandroid.common.core.web.wan.network.HostInterceptUtils
import com.ryan.wanandroid.common.utils.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "dev_settings")

/**
 * 简单设置项仓库。
 *
 * 基于 Preferences DataStore，管理主题、开关、数量等配置。
 *
 * 默认值在读取端处理（key 不存在时返回默认值），
 * 不会在初始化时预写入 DataStore。
 */
object SettingsRepository {

    object Keys {
        val THEME_MODE = intPreferencesKey("theme_mode")
        val SHOW_READ_LATER_NOTIFICATION = booleanPreferencesKey("show_read_later_notification")
        val SHOW_QA = booleanPreferencesKey("show_qa")
        val SHOW_TOP = booleanPreferencesKey("show_top")
        val SHOW_BANNER = booleanPreferencesKey("show_banner")
        val URL_INTERCEPT_TYPE = intPreferencesKey("url_intercept_type")
        val SEARCH_HISTORY_MAX_COUNT = intPreferencesKey("search_history_max_count")
        val UPDATE_IGNORE_DURATION = longPreferencesKey("update_ignore_duration")
    }

    // -------- Flow Getters --------

    fun themeModeFlow(context: Context): Flow<ThemeMode> =
        context.settingsDataStore.data.map { prefs ->
            ThemeMode.fromModeId(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.modeId)
        }

    fun showReadLaterNotificationFlow(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { prefs ->
            prefs[Keys.SHOW_READ_LATER_NOTIFICATION] ?: true
        }

    fun showQAFlow(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { prefs ->
            prefs[Keys.SHOW_QA] ?: false
        }

    fun showTopFlow(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { prefs ->
            prefs[Keys.SHOW_TOP] ?: true
        }

    fun showBannerFlow(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { prefs ->
            prefs[Keys.SHOW_BANNER] ?: true
        }

    fun urlInterceptTypeFlow(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { prefs ->
            prefs[Keys.URL_INTERCEPT_TYPE] ?: HostInterceptUtils.TYPE_NOTHING
        }

    fun searchHistoryMaxCountFlow(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { prefs ->
            prefs[Keys.SEARCH_HISTORY_MAX_COUNT] ?: 100
        }

    fun updateIgnoreDurationFlow(context: Context): Flow<Long> =
        context.settingsDataStore.data.map { prefs ->
            prefs[Keys.UPDATE_IGNORE_DURATION] ?: (24 * 60 * 60 * 1000L)
        }

    // -------- Suspend Setters --------

    suspend fun setThemeMode(context: Context, mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.modeId }
    }

    suspend fun setShowReadLaterNotification(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_READ_LATER_NOTIFICATION] = value }
    }

    suspend fun setShowQA(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_QA] = value }
    }

    suspend fun setShowTop(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_TOP] = value }
    }

    suspend fun setShowBanner(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_BANNER] = value }
    }

    suspend fun setUrlInterceptType(context: Context, type: Int) {
        context.settingsDataStore.edit { it[Keys.URL_INTERCEPT_TYPE] = type }
    }

    suspend fun setSearchHistoryMaxCount(context: Context, count: Int) {
        context.settingsDataStore.edit { it[Keys.SEARCH_HISTORY_MAX_COUNT] = count }
    }

    suspend fun setUpdateIgnoreDuration(context: Context, duration: Long) {
        context.settingsDataStore.edit { it[Keys.UPDATE_IGNORE_DURATION] = duration }
    }
}
