package per.goweii.wanandroid.data.remote.dto.developer

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 全局灰度/哀悼置灰外观配置（`config/appearance.json`）。
 *
 * @property enable `true` 时对全局界面应用置灰滤镜（对应 JSON `grayFilter`）
 */
@Serializable
data class GrayConfigDto(
    @SerialName("grayFilter") val enable: Boolean = false,
)
