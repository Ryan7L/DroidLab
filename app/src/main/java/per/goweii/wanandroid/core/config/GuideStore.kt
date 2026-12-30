package per.goweii.wanandroid.core.config

import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.storage.SharedPrefsStore

/**
 * 引导页展示状态存储（原 `GuideStore.java` 的 Kotlin 化）。
 * 以布尔属性暴露读接口，兼容 Kotlin 属性访问与 Java isXxx() 调用。
 */
class GuideStore private constructor() {

    private val prefs = SharedPrefsStore(AppManager.app, SP_NAME)

    private var webGuideShown = false
    private var articleGuideShown = false
    private var privacyPolicyShown = false

    val isWebGuideShown: Boolean
        get() {
            if (webGuideShown) return true
            webGuideShown = prefs.getBoolean(KEY_WEB_GUIDE, false)
            return webGuideShown
        }

    fun setWebGuideShown() {
        webGuideShown = true
        prefs.putBoolean(KEY_WEB_GUIDE, true)
    }

    val isArticleGuideShown: Boolean
        get() {
            if (articleGuideShown) return true
            articleGuideShown = prefs.getBoolean(KEY_ARTICLE_GUIDE, false)
            return articleGuideShown
        }

    fun setArticleGuideShown() {
        articleGuideShown = true
        prefs.putBoolean(KEY_ARTICLE_GUIDE, true)
    }

    val isPrivacyPolicyShown: Boolean
        get() {
            if (privacyPolicyShown) return true
            privacyPolicyShown = prefs.getBoolean(KEY_PRIVACY_POLICY, false)
            return privacyPolicyShown
        }

    fun setPrivacyPolicyShown() {
        privacyPolicyShown = true
        prefs.putBoolean(KEY_PRIVACY_POLICY, true)
    }

    companion object {
        private const val SP_NAME = "guide"
        private const val KEY_WEB_GUIDE = "KEY_WEB_GUIDE"
        private const val KEY_ARTICLE_GUIDE = "KEY_ARTICLE_GUIDE"
        private const val KEY_PRIVACY_POLICY = "KEY_PRIVACY_POLICY"

        private val INSTANCE = GuideStore()

        @JvmStatic
        fun getInstance(): GuideStore = INSTANCE
    }
}
