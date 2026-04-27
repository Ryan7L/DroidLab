package com.ryan.wanandroid.datasource.remote.datasource

import com.ryan.wanandroid.datasource.remote.api.ApiManager
import com.ryan.wanandroid.datasource.remote.api.DeveloperApi
import com.ryan.wanandroid.utils.ext.flatten

class DeveloperRemoteDataSource(private val api: DeveloperApi = ApiManager.developerApi) {
    suspend fun getAppVersion()    = runCatching { api.getAppVersionInfo().toResult() }.flatten()
    suspend fun getBetaAppVersion()= runCatching { api.getBetaAppVersion().toResult() }.flatten()
    suspend fun getThemeConfig()   = runCatching { api.getThemeConfig().toResult() }.flatten()
    suspend fun getSplashAdvert()  = runCatching { api.getSplashAdvert().toResult() }.flatten()
    suspend fun getDeveloperInfo() = runCatching { api.getDeveloperInfo().toResult() }.flatten()
    suspend fun getWebUrlRegex()   = runCatching { api.getWebUrlRegex().toResult() }.flatten()
    suspend fun getTestUserList()  = runCatching { api.getTestUserList().toResult() }.flatten()
    suspend fun getDeveloperAdvert()= runCatching { api.getDeveloperAdvert().toResult() }.flatten()
}