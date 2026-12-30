package per.goweii.wanandroid.data.remote.dto.developer

import kotlinx.serialization.Serializable

/**
 * 开发者个人资料与社区/赞赏入口配置（`config/developer.json`）。
 *
 * @property qqGroupKey QQ 一键加群组件所需的官方 Auth Key
 */
@Serializable
data class DeveloperInfoDto(
    val avatar: String = "",
    val name: String = "",
    val desc: String = "",
    val githubUrl: String = "",
    val jianshuUrl: String = "",
    val qq: String = "",
    val qqGroup: String = "",
    val qqGroupKey: String = "",
    val qqQrUrl: String = "",
    val wechatQrUrl: String = "",
    val alipayQrUrl: String = "",
    val email: String = "",
)
