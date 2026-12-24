package per.goweii.wanandroid.core.config

import per.goweii.wanandroid.core.ai.DeepSeek
import per.goweii.wanandroid.core.storage.SPUtils
import per.goweii.wanandroid.feature.explore.DailyNewsPlatform
import per.goweii.wanandroid.feature.mine.model.InterceptHost
import per.goweii.wanandroid.core.web.policy.HostInterceptUtils
import per.goweii.wanandroid.core.web.policy.HostRule

/**
 * 应用设置存储（原 `SettingUtils.java` 的 Kotlin 化）。
 * 以 Kotlin 属性暴露读写接口（自定义 setter 持久化到 SP），兼容 Kotlin 属性访问与 Java getXxx/setXxx 调用。
 */
class SettingUtils private constructor() {

    enum class ThemeMode(@JvmField val value: Int) {
        FOLLOW_SYSTEM(0), LIGHT(1), DARK(2),
        ;

        companion object {
            @JvmStatic
            fun fromValue(value: Int): ThemeMode = entries.firstOrNull { it.value == value } ?: FOLLOW_SYSTEM
        }
    }

    private val spUtils = SPUtils.newInstance(SP_NAME)

    private var mThemeMode = ThemeMode.FOLLOW_SYSTEM
    private var mSkinKey = ""
    private var mShowReadLaterNotification = true
    private var mShowQA = false
    private var mShowTop = true
    private var mShowBanner = true
    private var mUrlInterceptType = HostInterceptUtils.TYPE_NOTHING
    private val mHostWhite = mutableListOf<InterceptHost>()
    private val mHostBlack = mutableListOf<InterceptHost>()
    private var mSearchHistoryMaxCount = 100
    private var mUpdateIgnoreDuration = 24 * 60 * 60 * 1000L
    private var mDailyNewsPlatform = DailyNewsPlatform.JUEJIN
    private var mAiEnabled = false
    private var mAiProvider = DeepSeek.id
    private var mAiModel = DeepSeek.models[0].id
    private var mAiApiKey = ""

    var themeMode: ThemeMode
        get() = mThemeMode
        set(value) {
            mThemeMode = value
            spUtils.save(KEY_THEME_MODE, value.value)
        }

    var skinKey: String
        get() = mSkinKey
        set(value) {
            mSkinKey = value
            spUtils.save(KEY_SKIN, value)
        }

    var isShowReadLaterNotification: Boolean
        get() = mShowReadLaterNotification
        set(value) {
            mShowReadLaterNotification = value
            spUtils.save(KEY_SHOW_READ_LATER_NOTIFICATION, value)
        }

    var isShowTop: Boolean
        get() = mShowTop
        set(value) {
            mShowTop = value
            spUtils.save(KEY_SHOW_TOP, value)
        }

    var isShowQA: Boolean
        get() = mShowQA
        set(value) {
            mShowQA = value
            spUtils.save(KEY_SHOW_QA, value)
        }

    var isShowBanner: Boolean
        get() = mShowBanner
        set(value) {
            mShowBanner = value
            spUtils.save(KEY_SHOW_BANNER, value)
        }

    var urlInterceptType: Int
        get() = mUrlInterceptType
        set(value) {
            mUrlInterceptType = value
            spUtils.save(KEY_URL_INTERCEPT_TYPE, value)
            HostInterceptUtils.setInterceptType(value)
        }

    var hostWhiteIntercept: List<InterceptHost>
        get() = mHostWhite
        set(value) {
            mHostWhite.clear()
            mHostWhite.addAll(value)
            spUtils.save(KEY_HOST_WHITE, InterceptHostCodec.encode(mHostWhite))
            syncHostInterceptRules()
        }

    var hostBlackIntercept: List<InterceptHost>
        get() = mHostBlack
        set(value) {
            mHostBlack.clear()
            mHostBlack.addAll(value)
            spUtils.save(KEY_HOST_BLACK, InterceptHostCodec.encode(mHostBlack))
            syncHostInterceptRules()
        }

    var searchHistoryMaxCount: Int
        get() = mSearchHistoryMaxCount
        set(value) {
            mSearchHistoryMaxCount = value
            spUtils.save(KEY_SEARCH_HISTORY_MAX_COUNT, value)
        }

    var updateIgnoreDuration: Long
        get() = mUpdateIgnoreDuration
        set(value) {
            mUpdateIgnoreDuration = value
            spUtils.save(KEY_UPDATE_IGNORE_DURATION, value)
        }

    var dailyNewsPlatform: DailyNewsPlatform
        get() = mDailyNewsPlatform
        set(value) {
            mDailyNewsPlatform = value
            spUtils.save(KEY_DAILY_NEWS_PLATFORM, value.platformCode)
        }

    var isAiEnabled: Boolean
        get() = mAiEnabled
        set(value) {
            mAiEnabled = value
            spUtils.save(KEY_AI_ENABLED, value)
        }

    var aiProvider: String
        get() = mAiProvider
        set(value) {
            mAiProvider = value
            spUtils.save(KEY_AI_PROVIDER, value)
        }

    var aiModel: String
        get() = mAiModel
        set(value) {
            mAiModel = value
            spUtils.save(KEY_AI_MODEL, value)
        }

    var aiApiKey: String
        get() = mAiApiKey
        set(value) {
            mAiApiKey = value
            spUtils.save(KEY_AI_API_KEY, value)
        }

    init {
        if (spUtils.has(KEY_THEME_MODE)) {
            mThemeMode = ThemeMode.fromValue(spUtils.get(KEY_THEME_MODE, mThemeMode.value))
        } else {
            mThemeMode = when {
                spUtils.get(KEY_SYSTEM_THEME, false) -> ThemeMode.FOLLOW_SYSTEM
                spUtils.get(KEY_DARK_THEME, false) -> ThemeMode.DARK
                else -> ThemeMode.LIGHT
            }
        }
        mSkinKey = spUtils.get(KEY_SKIN, mSkinKey)
        mShowReadLaterNotification = spUtils.get(KEY_SHOW_READ_LATER_NOTIFICATION, mShowReadLaterNotification)
        mShowQA = spUtils.get(KEY_SHOW_QA, mShowQA)
        mShowTop = spUtils.get(KEY_SHOW_TOP, mShowTop)
        mShowBanner = spUtils.get(KEY_SHOW_BANNER, mShowBanner)
        mUrlInterceptType = spUtils.get(KEY_URL_INTERCEPT_TYPE, mUrlInterceptType)
        mSearchHistoryMaxCount = spUtils.get(KEY_SEARCH_HISTORY_MAX_COUNT, mSearchHistoryMaxCount)
        mUpdateIgnoreDuration = spUtils.get(KEY_UPDATE_IGNORE_DURATION, mUpdateIgnoreDuration)
        mDailyNewsPlatform = DailyNewsPlatform.fromCode(spUtils.get(KEY_DAILY_NEWS_PLATFORM, mDailyNewsPlatform.platformCode))
        mAiEnabled = spUtils.get(KEY_AI_ENABLED, mAiEnabled)
        mAiProvider = spUtils.get(KEY_AI_PROVIDER, mAiProvider)
        mAiModel = spUtils.get(KEY_AI_MODEL, mAiModel)
        mAiApiKey = spUtils.get(KEY_AI_API_KEY, mAiApiKey)
        val jsonWhite = spUtils.get(KEY_HOST_WHITE, "")
        val whiteList = InterceptHostCodec.decode(jsonWhite)
        if (whiteList != null) {
            mHostWhite.addAll(whiteList)
        } else {
            for (host in HostInterceptUtils.WHITE_HOST) {
                mHostWhite.add(InterceptHost(host, false))
            }
            spUtils.save(KEY_HOST_WHITE, InterceptHostCodec.encode(mHostWhite))
        }
        val jsonBlack = spUtils.get(KEY_HOST_BLACK, "")
        val blackList = InterceptHostCodec.decode(jsonBlack)
        if (blackList != null) {
            mHostBlack.addAll(blackList)
        } else {
            for (host in HostInterceptUtils.BLACK_HOST) {
                mHostBlack.add(InterceptHost(host, false))
            }
            spUtils.save(KEY_HOST_BLACK, InterceptHostCodec.encode(mHostBlack))
        }
        syncHostInterceptRules()
    }

    private fun syncHostInterceptRules() {
        HostInterceptUtils.setInterceptType(mUrlInterceptType)
        val whiteRules = ArrayList<HostRule>(mHostWhite.size)
        for (entity in mHostWhite) {
            whiteRules.add(HostRule(entity.host, entity.enable))
        }
        val blackRules = ArrayList<HostRule>(mHostBlack.size)
        for (entity in mHostBlack) {
            blackRules.add(HostRule(entity.host, entity.enable))
        }
        HostInterceptUtils.updateRules(whiteRules, blackRules)
    }

    companion object {
        private const val SP_NAME = "setting"
        private const val KEY_THEME_MODE = "KEY_THEME_MODE"
        private const val KEY_SKIN = "KEY_SKIN"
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
        private const val KEY_AI_ENABLED = "KEY_AI_ENABLED"
        private const val KEY_AI_PROVIDER = "KEY_AI_PROVIDER"
        private const val KEY_AI_MODEL = "KEY_AI_MODEL"
        private const val KEY_AI_API_KEY = "KEY_AI_API_KEY"

        private val INSTANCE = SettingUtils()

        @JvmStatic
        fun getInstance(): SettingUtils = INSTANCE
    }
}
