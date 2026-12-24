package per.goweii.wanandroid.data.remote.dto.developer

import kotlinx.serialization.Serializable

/**
 * 内测白名单用户条目（`config/beta_users.json`）。
 */
@Serializable
data class BetaUserDto(
    val userId: Long = 0L,
    val username: String = "",
)
