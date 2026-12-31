package per.goweii.wanandroid.core.config

import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.web.policy.InterceptHost
import per.goweii.wanandroid.core.ai.DeepSeek
import per.goweii.wanandroid.core.storage.SharedPrefsStore
import per.goweii.wanandroid.core.web.policy.HostInterceptPolicy
import per.goweii.wanandroid.core.web.policy.HostRule

/**
 * 应用设置存储（原 `SettingStore.java` 的 Kotlin 化）。
 * 以 Kotlin 属性暴露读写接口（自定义 setter 持久化到 SP），兼容 Kotlin 属性访问与 Java getXxx/setXxx 调用。
 */
class SettingStore private constructor() {
    
    enum class ThemeMode(@JvmField val value: Int) {
        FOLLOW_SYSTEM(0), LIGHT(1), DARK(2),
        ;
        
        companion object {
            @JvmStatic
            fun fromValue(value: Int): ThemeMode =
                entries.firstOrNull { it.value == value } ?: FOLLOW_SYSTEM
        }
    }
    
    private val prefs = SharedPrefsStore(AppManager.app, SP_NAME)
    
    private var mThemeMode = ThemeMode.FOLLOW_SYSTEM
    private var mSkinKey = ""
    private var mUseDynamicColor = false
    private var mShowReadLaterNotification = true
    private var mShowQA = false
    private var mShowTop = true
    private var mShowBanner = true
    private var mUrlInterceptType = HostInterceptPolicy.TYPE_NOTHING
    private val mHostWhite = mutableListOf<InterceptHost>()
    private val mHostBlack = mutableListOf<InterceptHost>()
    private var mSearchHistoryMaxCount = 100
    private var mUpdateIgnoreDuration = 24 * 60 * 60 * 1000L
    private var mDailyNewsPlatform = DailyNewsPlatform.JUEJIN
    private var mEnabledDailyNewsPlatforms: List<DailyNewsPlatform> = DailyNewsPlatform.entries
    private var mAiEnabled = false
    private var mAiProvider = DeepSeek.id
    private var mAiModel = DeepSeek.models[0].id
    private var mAiApiKey = ""
    
    var themeMode: ThemeMode
        get() = mThemeMode
        set(value) {
            mThemeMode = value
            prefs.putInt(KEY_THEME_MODE, value.value)
        }
    
    var skinKey: String
        get() = mSkinKey
        set(value) {
            mSkinKey = value
            prefs.putString(KEY_SKIN, value)
        }
    
    var isUseDynamicColor: Boolean
        get() = mUseDynamicColor
        set(value) {
            mUseDynamicColor = value
            prefs.putBoolean(KEY_USE_DYNAMIC_COLOR, value)
        }
    
    var isShowReadLaterNotification: Boolean
        get() = mShowReadLaterNotification
        set(value) {
            mShowReadLaterNotification = value
            prefs.putBoolean(KEY_SHOW_READ_LATER_NOTIFICATION, value)
        }
    
    var isShowTop: Boolean
        get() = mShowTop
        set(value) {
            mShowTop = value
            prefs.putBoolean(KEY_SHOW_TOP, value)
        }
    
    var isShowQA: Boolean
        get() = mShowQA
        set(value) {
            mShowQA = value
            prefs.putBoolean(KEY_SHOW_QA, value)
        }
    
    var isShowBanner: Boolean
        get() = mShowBanner
        set(value) {
            mShowBanner = value
            prefs.putBoolean(KEY_SHOW_BANNER, value)
        }
    
    var urlInterceptType: Int
        get() = mUrlInterceptType
        set(value) {
            mUrlInterceptType = value
            prefs.putInt(KEY_URL_INTERCEPT_TYPE, value)
            HostInterceptPolicy.setInterceptType(value)
        }
    
    var hostWhiteIntercept: List<InterceptHost>
        get() = mHostWhite
        set(value) {
            mHostWhite.clear()
            mHostWhite.addAll(value)
            prefs.putString(KEY_HOST_WHITE, InterceptHostCodec.encode(mHostWhite))
            syncHostInterceptRules()
        }
    
    var hostBlackIntercept: List<InterceptHost>
        get() = mHostBlack
        set(value) {
            mHostBlack.clear()
            mHostBlack.addAll(value)
            prefs.putString(KEY_HOST_BLACK, InterceptHostCodec.encode(mHostBlack))
            syncHostInterceptRules()
        }
    
    var searchHistoryMaxCount: Int
        get() = mSearchHistoryMaxCount
        set(value) {
            mSearchHistoryMaxCount = value
            prefs.putInt(KEY_SEARCH_HISTORY_MAX_COUNT, value)
        }
    
    var updateIgnoreDuration: Long
        get() = mUpdateIgnoreDuration
        set(value) {
            mUpdateIgnoreDuration = value
            prefs.putLong(KEY_UPDATE_IGNORE_DURATION, value)
        }
    
    var dailyNewsPlatform: DailyNewsPlatform
        get() = mDailyNewsPlatform
        set(value) {
            mDailyNewsPlatform = value
            prefs.putString(KEY_DAILY_NEWS_PLATFORM, value.platformCode)
        }
    
    var enabledDailyNewsPlatforms: List<DailyNewsPlatform>
        get() = mEnabledDailyNewsPlatforms
        set(value) {
            val normalized = DailyNewsPlatform.normalizeSelection(value)
            mEnabledDailyNewsPlatforms = normalized
            prefs.putString(
                KEY_ENABLED_DAILY_NEWS_PLATFORMS,
                DailyNewsPlatform.encodeCodeList(normalized)
            )
        }
    
    var isAiEnabled: Boolean
        get() = mAiEnabled
        set(value) {
            mAiEnabled = value
            prefs.putBoolean(KEY_AI_ENABLED, value)
        }
    
    var aiProvider: String
        get() = mAiProvider
        set(value) {
            mAiProvider = value
            prefs.putString(KEY_AI_PROVIDER, value)
        }
    
    var aiModel: String
        get() = mAiModel
        set(value) {
            mAiModel = value
            prefs.putString(KEY_AI_MODEL, value)
        }
    
    var aiApiKey: String
        get() = mAiApiKey
        set(value) {
            mAiApiKey = value
            prefs.putString(KEY_AI_API_KEY, value)
        }
    
    init {
        mThemeMode = if (prefs.contains(KEY_THEME_MODE)) {
            ThemeMode.fromValue(prefs.getInt(KEY_THEME_MODE, mThemeMode.value))
        } else {
            when {
                prefs.getBoolean(KEY_SYSTEM_THEME, false) -> ThemeMode.FOLLOW_SYSTEM
                prefs.getBoolean(KEY_DARK_THEME, false) -> ThemeMode.DARK
                else -> ThemeMode.LIGHT
            }
        }
        mSkinKey = prefs.getString(KEY_SKIN, mSkinKey)
        mUseDynamicColor = prefs.getBoolean(KEY_USE_DYNAMIC_COLOR, mUseDynamicColor)
        mShowReadLaterNotification =
            prefs.getBoolean(KEY_SHOW_READ_LATER_NOTIFICATION, mShowReadLaterNotification)
        mShowQA = prefs.getBoolean(KEY_SHOW_QA, mShowQA)
        mShowTop = prefs.getBoolean(KEY_SHOW_TOP, mShowTop)
        mShowBanner = prefs.getBoolean(KEY_SHOW_BANNER, mShowBanner)
        mUrlInterceptType = prefs.getInt(KEY_URL_INTERCEPT_TYPE, mUrlInterceptType)
        mSearchHistoryMaxCount = prefs.getInt(KEY_SEARCH_HISTORY_MAX_COUNT, mSearchHistoryMaxCount)
        mUpdateIgnoreDuration = prefs.getLong(KEY_UPDATE_IGNORE_DURATION, mUpdateIgnoreDuration)
        mEnabledDailyNewsPlatforms = DailyNewsPlatform.parseCodeList(
            prefs.getString(KEY_ENABLED_DAILY_NEWS_PLATFORMS, ""),
        )
        val savedPlatform = DailyNewsPlatform.fromCode(
            prefs.getString(KEY_DAILY_NEWS_PLATFORM, mDailyNewsPlatform.platformCode),
        )
        mDailyNewsPlatform = if (savedPlatform in mEnabledDailyNewsPlatforms) {
            savedPlatform
        } else {
            mEnabledDailyNewsPlatforms.first()
        }
        mAiEnabled = prefs.getBoolean(KEY_AI_ENABLED, mAiEnabled)
        mAiProvider = prefs.getString(KEY_AI_PROVIDER, mAiProvider)
        mAiModel = prefs.getString(KEY_AI_MODEL, mAiModel)
        mAiApiKey = prefs.getString(KEY_AI_API_KEY, mAiApiKey)
        val jsonWhite = prefs.getString(KEY_HOST_WHITE, "")
        val whiteList = InterceptHostCodec.decode(jsonWhite)
        if (whiteList != null) {
            mHostWhite.addAll(whiteList)
        } else {
            for (host in HostInterceptPolicy.WHITE_HOST) {
                mHostWhite.add(InterceptHost(host, false))
            }
            prefs.putString(KEY_HOST_WHITE, InterceptHostCodec.encode(mHostWhite))
        }
        val jsonBlack = prefs.getString(KEY_HOST_BLACK, "")
        val blackList = InterceptHostCodec.decode(jsonBlack)
        if (blackList != null) {
            mHostBlack.addAll(blackList)
        } else {
            for (host in HostInterceptPolicy.BLACK_HOST) {
                mHostBlack.add(InterceptHost(host, false))
            }
            prefs.putString(KEY_HOST_BLACK, InterceptHostCodec.encode(mHostBlack))
        }
        syncHostInterceptRules()
    }
    
    private fun syncHostInterceptRules() {
        HostInterceptPolicy.setInterceptType(mUrlInterceptType)
        val whiteRules = ArrayList<HostRule>(mHostWhite.size)
        for (entity in mHostWhite) {
            whiteRules.add(HostRule(entity.host, entity.enable))
        }
        val blackRules = ArrayList<HostRule>(mHostBlack.size)
        for (entity in mHostBlack) {
            blackRules.add(HostRule(entity.host, entity.enable))
        }
        HostInterceptPolicy.updateRules(whiteRules, blackRules)
    }
    
    companion object {
        private const val SP_NAME = "setting"
        private const val KEY_THEME_MODE = "KEY_THEME_MODE"
        private const val KEY_SKIN = "KEY_SKIN"
        private const val KEY_USE_DYNAMIC_COLOR = "KEY_USE_DYNAMIC_COLOR"
        private const val KEY_SYSTEM_THEME = "KEY_SYSTEM_THEME"
        private const val KEY_DARK_THEME = "KEY_DARK_THEME"
        private const val KEY_SHOW_READ_LATER_NOTIFICATION = "KEY_SHOW_READ_LATER_NOTIFICATION"
        private const val KEY_SHOW_QA = "KEY_SHOW_QA"
        private const val KEY_SHOW_TOP = "KEY_SHOW_TOP"
        private const val KEY_SHOW_BANNER = "KEY_SHOW_BANNER"
        private const val KEY_URL_INTERCEPT_TYPE = "KEY_URL_INTERCEPT_TYPE"
        private const val KEY_HOST_WHITE = "KEY_HOST_WHITE"
        private const val KEY_HOST_BLACK = "KEY_HOST_BLACK"
        private const val KEY_SEARCH_HISTORY_MAX_COUNT = "KEY_SEARCH_HISTORY_MAX_COUNT"
        private const val KEY_UPDATE_IGNORE_DURATION = "KEY_UPDATE_IGNORE_DURATION"
        private const val KEY_DAILY_NEWS_PLATFORM = "KEY_DAILY_NEWS_PLATFORM"
        private const val KEY_ENABLED_DAILY_NEWS_PLATFORMS = "KEY_ENABLED_DAILY_NEWS_PLATFORMS"
        private const val KEY_AI_ENABLED = "KEY_AI_ENABLED"
        private const val KEY_AI_PROVIDER = "KEY_AI_PROVIDER"
        private const val KEY_AI_MODEL = "KEY_AI_MODEL"
        private const val KEY_AI_API_KEY = "KEY_AI_API_KEY"
        
        private val INSTANCE = SettingStore()
        
        @JvmStatic
        fun getInstance(): SettingStore = INSTANCE
    }
}
