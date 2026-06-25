package com.ryan.wanandroid.repository

import com.ryan.devdroid.data.datasource.remote.api.ApiManager
import com.ryan.devdroid.data.datasource.remote.api.DeveloperApi
import com.ryan.devdroid.model.mapper.toModel
import com.ryan.devdroid.model.mapper.toModels
import com.ryan.devdroid.model.model.AppUpdateModel
import com.ryan.devdroid.model.model.ArticleUrlRuleModel
import com.ryan.devdroid.model.model.BannerModel
import com.ryan.devdroid.model.model.DynamicThemeConfigModel
import com.ryan.devdroid.model.model.SplashAdModel
import com.ryan.devdroid.model.model.TestUserModel

class DeveloperRepo (private val api: DeveloperApi = ApiManager.developerApi): BaseRepository() {
    
    suspend fun getAppUpdateInfo(): AppUpdateModel? = safeCall({
        api.getAppVersionInfo()
    }){ it.toModel() }
    
    suspend fun getBetaAppVersionInfo(): AppUpdateModel? = safeCall({api.getBetaAppVersion()}) {
        it.toModel()
    }
    
    suspend fun getTestUserList(): List<TestUserModel>? = safeCallList({api.getTestUserList()}){
        it.toModel()
    }
    
    suspend fun getConfig(isDebug: Boolean?): DynamicThemeConfigModel? = safeCall({api.getThemeConfig()}){
        it.toModel(isDebug)
    }
    
    suspend fun getSplashAd(isDebug: Boolean?): SplashAdModel? = safeCall({api.getSplashAdvert()}){
        it.toModel(isDebug)
    }
    
    suspend fun getArticleUrlRule(): List<ArticleUrlRuleModel>? = safeCallList({
        api.getWebUrlRegex()
    }){
        it.toModel()
    }
    
    suspend fun getDeveloperAdvert(): List<BannerModel>? = safeCall({api.getDeveloperAdvert()}){
        it.toModels()
    }
    
}