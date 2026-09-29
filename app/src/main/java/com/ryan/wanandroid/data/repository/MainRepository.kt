package com.ryan.wanandroid.data.repository

import com.ryan.wanandroid.data.remote.api.ApiManager
import com.ryan.wanandroid.data.remote.dto.AppVersionDto
import com.ryan.wanandroid.common.utils.UserUtils

class MainRepository() : BaseRepository() {
    
    private val devApi = ApiManager.developerApi
    suspend fun getAppVersion() = execute {
        devApi.getAppVersion()
    }
    
    private suspend fun getBetaUsers() = execute {
        devApi.getBetaUsers()
    }
    
    /**
     * 编排：登录 → 拉取测试名单 → 匹配当前用户 → 命中则取测试版本号。
     *
     * 不能写在单个 execute {} 里，因为 execute {} 的 block 要求统一返回
     * BaseResponse<T>，而这里存在“未登录/不在名单内”这种不发起第二次网络请求
     * 就要提前返回的分支，与 execute {} 的签名约束冲突，所以单独抽成一个
     * suspend 编排函数。
     *
     * @return Result.success(data)   —— 命中测试资格，data 为测试版本信息
     *         Result.success(null)  —— 流程正常，但不符合测试资格（未登录/不在名单内）
     *         Result.failure(e)     —— 名单接口或版本接口真正报错
     */
    suspend fun getAppVersionBetaIfEligible(): Result<AppVersionDto> {
        if (!UserUtils.getInstance().isLogin) {
            return Result.failure(Exception("未登录"))
        }
        
        val curUserId = UserUtils.getInstance().wanId
        
        val betaUsers = getBetaUsers().getOrElse { e ->
            return Result.failure(e)
        }
        
        val isBetaUser = betaUsers.any { it.id == curUserId }
        if (!isBetaUser) {
            return Result.failure(Exception("当前用户不在测试名单内"))
        }
        
        return getAppVersionBeta()
    }
    
    private suspend fun getAppVersionBeta() = execute {
        devApi.getAppVersionBeta()
    }
    
    suspend fun getThemeConfig() = execute {
        devApi.getThemeConfig()
    }
    
    suspend fun getAdvert() = execute {
        devApi.getBanner()
    }
}
    
