package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable

/**
 * 积分明细条目 DTO（`lg/coin/list/{page}/json`，需登录）。
 *
 * @property coinCount 本次积分变动增量
 * @property date 积分变动时间戳，单位毫秒
 * @property type 积分变动类型编码（如签到、分享等）
 */
@Serializable
data class CoinRecordDto(
    val coinCount: Int = 0,
    val date: Long = 0L,
    val desc: String = "",
    val id: Int = 0,
    val reason: String = "",
    val type: Int = 0,
    val userId: Int = 0,
    val userName: String = "",
)
