package per.goweii.wanandroid.domain.model.developer

import kotlinx.serialization.Serializable
import per.goweii.wanandroid.domain.model.common.DateRange

/**
 * 远程外观、节日主题与灰度配置（直接持久化至 SP，字段名兼容旧版 JSON 缓存）。
 */
@Serializable
data class AppAppearanceConfig(
    val enableAtDate: List<String>? = null,
    val grayFilter: Boolean = false,
    val theme: String? = null,
    val homeTitle: String? = null,
    val actionBarBgColor: String? = null,
    val actionBarBgImageUrl: String? = null,
    val secondFloorBgImageUrl: String? = null,
    val secondFloorBgImageBlurPercent: Float = 0f,
) {
    val isEnableAtNow: Boolean
        get() {
            val list = DateRange.parse(enableAtDate) ?: return true
            return list.any { it.containsNow() }
        }
}
