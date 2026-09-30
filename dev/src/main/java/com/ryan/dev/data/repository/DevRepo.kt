package com.ryan.dev.data.repository

import com.ryan.dev.common.base.BaseRepository
import com.ryan.dev.common.network.BusinessException
import com.ryan.dev.data.mapper.toModel
import com.ryan.dev.data.remote.api.ApiManager
import com.ryan.dev.data.remote.dto.devdto.AppVersionDto
import com.ryan.dev.data.remote.response.toWanResponse
import com.ryan.dev.domain.model.HomeConfigModel
import com.ryan.dev.utils.session.UserSessionManager

object DevRepo : BaseRepository() {
    
    private val api = ApiManager.developerApi
    
    var homeConfig: HomeConfigModel? = null
        private set
    
    suspend fun getDeveloperInfo() = execute {
        api.getDeveloperInfo().toWanResponse()
    }
    
    suspend fun getReaderRules() = execute {
        api.getReaderRules().toWanResponse()
    }
    
    suspend fun getAppVersion() = execute {
        api.getAppVersion().toWanResponse()
    }
    
    private suspend fun getBetaUsers() = execute {
        api.getBetaUsers().toWanResponse()
    }
    
    /**
     * 登录 → 拉取测试名单 → 匹配当前用户 → 命中则取测试版本信息。
     *
     * 不能写在单个 execute {} 里，因为 execute {} 的 block 要求统一返回
     * WanResponse<T>，而这里存在「未登录/不在名单内」这种不发起第二次网络请求
     * 就要提前返回的分支，与 execute {} 的签名约束冲突，所以单独抽成编排函数。
     *
     * @return Result.success(data) —— 命中测试资格，data 为测试版本信息
     *         Result.failure(e)    —— 未登录、不在测试名单内，或接口真正报错
     */
    suspend fun getBetaAppVersion(): Result<AppVersionDto> {
        if (!UserSessionManager.get().isLoggedIn) {
            return Result.failure(BusinessException.NotLoggedIn())
        }

        val curUserId = UserSessionManager.get().wanId

        val betaUsers = getBetaUsers().getOrElse { e ->
            return Result.failure(e)
        }

        val isBetaUser = betaUsers.any { it.userId == curUserId.toLong() }
        if (!isBetaUser) {
            return Result.failure(BusinessException.NotBetaUser())
        }

        return execute {
            api.getBetaAppVersion().toWanResponse()
        }
    }
    
    suspend fun getHomePageConfig() = execute {
        api.getHomePageConfig().toWanResponse().let {
            if (it.code == 0) {
                homeConfig = it.data?.toModel()
            }
            it
        }
    }
    
    suspend fun getGrayConfig() = execute {
        api.getGrayConfig().toWanResponse()
    }
    
    suspend fun getAdvert() = execute {
        api.getAdvert().toWanResponse()
    }
}