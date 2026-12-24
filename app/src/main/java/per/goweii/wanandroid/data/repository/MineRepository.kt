package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.UserInfoDto
import per.goweii.wanandroid.domain.model.wan.CoinRecordModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.domain.model.wan.UserCoinModel
import per.goweii.wanandroid.core.network.error.ApiException
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult

/**
 * 个人中心与积分数据仓库：负责刷新服务端个人资料、未读站内消息数、个人积分、积分明细与排行榜分页。
 */
class MineRepository(
    private val authManager: AuthManager = AuthManager.getInstance(),
    private val wanApi: WanApi = ApiManager.wanApi,
) {

    /** 刷新服务端用户资料、积分与收藏统计，并同步更新本地会话快照。 */
    suspend fun refreshUserInfo(): AppResult<UserInfoDto> = authManager.refreshUserInfo()

    /** 获取当前登录账号的未读消息数量（遇到 `-1001` 自动收敛登录态）。 */
    suspend fun getUnreadMessageCount(): AppResult<Int> = runNetworkCall {
        val response = wanApi.getUnreadMessageCount()
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.requireData()
    }

    /** 获取当前登录用户的积分概要（`lg/coin/userinfo/json`，遇到 `-1001` 自动收敛登录态）。 */
    suspend fun getMyCoinInfo(): AppResult<UserCoinModel> = runNetworkCall {
        val response = wanApi.getMyCoinInfo()
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.requireData().toDomain()
    }

    /** 获取当前登录用户的积分明细列表（1-based 分页，遇到 `-1001` 自动收敛登录态）。 */
    suspend fun getCoinRecords(page: Int): AppResult<PageModel<CoinRecordModel>> = runNetworkCall {
        val response = wanApi.getCoinList(page = page)
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.requireData().toDomain { it.toDomain() }
    }

    /** 获取全站积分排行榜（1-based 分页）。 */
    suspend fun getCoinRank(page: Int): AppResult<PageModel<UserCoinModel>> = runNetworkCall {
        wanApi.getCoinRank(page = page)
            .requireData()
            .toDomain { it.toDomain() }
    }
}
