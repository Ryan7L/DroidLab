package per.goweii.wanandroid.data.remote.dto.developer

import kotlinx.serialization.Serializable

/**
 * 应用版本更新配置（`config/stable_version.json`、`config/beta_version.json`）。
 *
 * @property backupUrl 主下载链接不可用时的备用下载地址
 * @property lastForcedCode 最低强制升级版本号：本地 `versionCode` 低于该值时即使 [forceUpdate] 为 `false` 也应强制更新
 */
@Serializable
data class AppVersionDto(
    val downloadUrl: String = "",
    val backupUrl: String = "",
    val versionName: String = "",
    val versionCode: Int = 0,
    val lastForcedName: String = "",
    val lastForcedCode: Int = 0,
    val forceUpdate: Boolean = false,
    val description: String = "",
    val releaseDate: String = "",
)
