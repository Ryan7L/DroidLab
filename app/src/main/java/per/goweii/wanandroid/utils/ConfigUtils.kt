package per.goweii.wanandroid.utils

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import per.goweii.wanandroid.core.util.SPUtils
import per.goweii.wanandroid.feature.main.model.ConfigBean

/**
 * 远程外观与灰化配置持久化工具（基于 `kotlinx.serialization`，替代旧 Gson `ConfigUtils.java`）。
 */
class ConfigUtils private constructor() {

    private val spUtils = SPUtils.newInstance(SP_NAME)
    private var configBean: ConfigBean? = null

    val config: ConfigBean
        get() {
            configBean?.let { return it }
            val json = spUtils.get(KEY_CONFIG, "")
            val restored = if (json.isNotBlank()) {
                runCatching { CODEC.decodeFromString<ConfigSnapshot>(json).toConfigBean() }.getOrNull()
            } else {
                null
            }
            if (restored != null) {
                configBean = restored
                return restored
            }
            setConfig(null)
            return configBean!!
        }

    fun setConfig(bean: ConfigBean?) {
        val normalized = bean ?: ConfigBean()
        configBean = normalized
        spUtils.save(KEY_CONFIG, CODEC.encodeToString(ConfigSnapshot.from(normalized)))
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

    @Serializable
    private data class ConfigSnapshot(
        val enableAtDate: List<String>? = null,
        val grayFilter: Boolean = false,
        val theme: String? = null,
        val homeTitle: String? = null,
        val actionBarBgColor: String? = null,
        val actionBarBgImageUrl: String? = null,
        val secondFloorBgImageUrl: String? = null,
        val secondFloorBgImageBlurPercent: Float = 0f,
    ) {
        fun toConfigBean(): ConfigBean = ConfigBean().apply {
            this.enableAtDate = this@ConfigSnapshot.enableAtDate
            this.isGrayFilter = this@ConfigSnapshot.grayFilter
            this.theme = this@ConfigSnapshot.theme
            this.homeTitle = this@ConfigSnapshot.homeTitle
            this.actionBarBgColor = this@ConfigSnapshot.actionBarBgColor
            this.actionBarBgImageUrl = this@ConfigSnapshot.actionBarBgImageUrl
            this.secondFloorBgImageUrl = this@ConfigSnapshot.secondFloorBgImageUrl
            this.secondFloorBgImageBlurPercent = this@ConfigSnapshot.secondFloorBgImageBlurPercent
        }

        companion object {
            fun from(bean: ConfigBean): ConfigSnapshot = ConfigSnapshot(
                enableAtDate = bean.enableAtDate,
                grayFilter = bean.isGrayFilter,
                theme = bean.theme,
                homeTitle = bean.homeTitle,
                actionBarBgColor = bean.actionBarBgColor,
                actionBarBgImageUrl = bean.actionBarBgImageUrl,
                secondFloorBgImageUrl = bean.secondFloorBgImageUrl,
                secondFloorBgImageBlurPercent = bean.secondFloorBgImageBlurPercent,
            )
        }
    }

    companion object {
        private const val SP_NAME = "config"
        private const val KEY_CONFIG = "KEY_CONFIG"
        private val CODEC = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        private val INSTANCE = ConfigUtils()

        @JvmStatic
        fun getInstance(): ConfigUtils = INSTANCE
    }
}
