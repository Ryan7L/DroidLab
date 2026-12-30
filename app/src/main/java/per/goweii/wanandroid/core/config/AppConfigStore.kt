package per.goweii.wanandroid.core.config

import kotlinx.serialization.json.Json
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.storage.SharedPrefsStore
import per.goweii.wanandroid.domain.model.developer.AppAppearanceConfig
import per.goweii.wanandroid.core.theme.GrayFilterHelper

/**
 * 远程外观与灰化配置持久化工具（直接序列化 [AppAppearanceConfig]，兼容旧版 SP JSON 结构）。
 */
class AppConfigStore private constructor() {

    private val prefs = SharedPrefsStore(AppManager.app, SP_NAME)
    private var cachedConfig: AppAppearanceConfig? = null

    val config: AppAppearanceConfig
        get() {
            cachedConfig?.let { return it }
            val json = prefs.getString(KEY_CONFIG, "")
            val restored = if (json.isNotBlank()) {
                runCatching { CODEC.decodeFromString<AppAppearanceConfig>(json) }.getOrNull()
            } else {
                null
            }
            if (restored != null) {
                cachedConfig = restored
                return restored
            }
            setConfig(null)
            return cachedConfig!!
        }

    fun setConfig(config: AppAppearanceConfig?) {
        val normalized = config ?: AppAppearanceConfig()
        cachedConfig = normalized
        prefs.putString(KEY_CONFIG, CODEC.encodeToString(normalized))
        GrayFilterHelper.refresh()
    }

    val skinName: String?
        get() {
            val current = config
            return if (current.isEnableAtNow && !current.theme.isNullOrEmpty()) {
                current.theme
            } else {
                null
            }
        }

    companion object {
        private const val SP_NAME = "config"
        private const val KEY_CONFIG = "KEY_CONFIG"
        private val CODEC = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        private val INSTANCE = AppConfigStore()

        @JvmStatic
        fun getInstance(): AppConfigStore = INSTANCE
    }
}
