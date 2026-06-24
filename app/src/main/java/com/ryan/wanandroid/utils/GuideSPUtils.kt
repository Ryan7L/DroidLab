package com.ryan.wanandroid.utils

import com.ryan.wanandroid.utils.utils.SPUtils


object GuideSPUtils {

    private const val SP_NAME = "guide"

    private const val KEY_WEB_GUIDE = "KEY_WEB_GUIDE"
    private const val KEY_ARTICLE_GUIDE = "KEY_ARTICLE_GUIDE"
    private const val KEY_PRIVACY_POLICY = "KEY_PRIVACY_POLICY"

    private val sp by lazy { SPUtils.newInstance(SP_NAME) }

    // ===== 内存缓存（避免频繁读 SP）=====
    private var webGuideShownCache: Boolean? = null
    private var articleGuideShownCache: Boolean? = null
    private var privacyPolicyShownCache: Boolean? = null

    // ===== 通用方法 =====
    private fun get(key: String, cache: Boolean?): Boolean {
        return cache ?: sp.get(key, false)
    }

    private fun set(key: String, setter: (Boolean) -> Unit) {
        setter(true)
        sp.save(key, true)
    }

    // ===== API =====

    var isWebGuideShown: Boolean
        get() {
            val value = get(KEY_WEB_GUIDE, webGuideShownCache)
            webGuideShownCache = value
            return value
        }
        set(value) {
            if (value) set(KEY_WEB_GUIDE) { webGuideShownCache = it }
        }

    var isArticleGuideShown: Boolean
        get() {
            val value = get(KEY_ARTICLE_GUIDE, articleGuideShownCache)
            articleGuideShownCache = value
            return value
        }
        set(value) {
            if (value) set(KEY_ARTICLE_GUIDE) { articleGuideShownCache = it }
        }

    var isPrivacyPolicyShown: Boolean
        get() {
            val value = get(KEY_PRIVACY_POLICY, privacyPolicyShownCache)
            privacyPolicyShownCache = value
            return value
        }
        set(value) {
            if (value) set(KEY_PRIVACY_POLICY) { privacyPolicyShownCache = it }
        }
}