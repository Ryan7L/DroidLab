package com.ryan.wanandroid.data.remote.response

import com.ryan.dev.common.base.BaseRepository
import com.ryan.dev.data.remote.api.ApiManager
import com.ryan.dev.data.remote.dto.devdto.AppVersionDto
import com.ryan.dev.data.remote.response.toWanResponse
import com.ryan.dev.utils.session.UserSessionManager

class DevRepo : BaseRepository() {
    private val api = ApiManager.developerApi
    
    private suspend fun getBetaUsers() = execute {
        api.getBetaUsers().toWanResponse()
    }
    
    suspend fun getAppVersionBetaIfEligible(): Result<AppVersionDto> {
        if (!UserSessionManager.get().isLoggedIn) {
            return Result.failure(Exception("未登录"))
        }
        
        val curUserId = UserSessionManager.get().wanId
        
        val betaUsers = getBetaUsers().getOrElse { e ->
            return Result.failure(e)
        }
        
        val isBetaUser = betaUsers.any { it.userId == curUserId.toLong() }
        if (!isBetaUser) {
            return Result.failure(Exception("当前用户不在测试名单内"))
        }
        
        return getAppVersionBeta()
    }
    
    private suspend fun getAppVersionBeta() = execute {
        api.getBetaAppVersion().toWanResponse()
    }
}