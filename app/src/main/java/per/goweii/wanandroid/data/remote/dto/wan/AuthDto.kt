package per.goweii.wanandroid.data.remote.dto.wan

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 登录 / 注册响应数据传输对象。
 *
 * 接口：
 * - `user/login` (POST)
 * - `user/register` (POST)
 * - 嵌套在 `user/lg/userinfo/json` 的 `userInfo` 字段中
 *
 * 登录成功后服务端通过 Set-Cookie 返回 `loginUserName`、`token_pass` 等会话凭证，
 * 客户端需持久化 Cookie 以维持登录态（响应体中的 [password] 与 [token] 通常为空字符串）。
 *
 * @property chapterTops 服务端保留字段，元素结构不固定，使用 [JsonElement] 兼容防反序列化失败
 * @property collectIds 当前账号已收藏的站内原文章 ID 集合
 */
@Serializable
data class AuthDto(
    val admin: Boolean = false,
    val chapterTops: List<JsonElement> = emptyList(),
    val coinCount: Int = 0,
    val collectIds: List<Int> = emptyList(),
    val email: String = "",
    val icon: String = "",
    val id: Int = 0,
    val nickname: String = "",
    val password: String = "",
    val publicName: String = "",
    val token: String = "",
    val type: Int = 0,
    val username: String = "",
) {
    /** 优先展示昵称，其次公开名，最后回退到用户名。 */
    val displayName: String
        get() = nickname.ifBlank { publicName.ifBlank { username } }
}
