package per.goweii.refactory.data.repository

import per.goweii.refactory.result.AppResult
import per.goweii.refactory.network.error.ApiException
import per.goweii.refactory.network.error.runNetworkCall
import per.goweii.refactory.data.remote.ApiManager
import per.goweii.refactory.data.remote.api.WanApi
import per.goweii.refactory.data.remote.dto.wan.UserInfoDto
import per.goweii.refactory.auth.AuthManager

/**
 * 个人中心数据仓库：负责刷新服务端个人资料与未读站内消息数。
 */
class MineRepository(
    private val authManager: AuthManager = AuthManager.getInstance(),
    private val wanApi: WanApi = ApiManager.wanApi,
) {

    /**
     * 刷新服务端用户资料、积分与收藏统计，并同步更新本地会话快照。
     */
    suspend fun refreshUserInfo(): AppResult<UserInfoDto> = authManager.refreshUserInfo()

    /**
     * 获取当前登录账号的未读消息数量。
     *
     * 若服务端返回 `-1001`，同步通知 [AuthManager] 清理失效登录态。
     */
    suspend fun getUnreadMessageCount(): AppResult<Int> = runNetworkCall {
        val response = wanApi.getUnreadMessageCount()
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.requireData()
    }
}
