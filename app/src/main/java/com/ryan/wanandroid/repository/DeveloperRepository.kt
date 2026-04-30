package com.ryan.wanandroid.repository

import com.ryan.wanandroid.datasource.remote.api.ApiManager
import com.ryan.wanandroid.datasource.remote.api.DeveloperApi
import com.ryan.wanandroid.model.dto.AppUpdateDto
import com.ryan.wanandroid.model.dto.ArticleUrlRuleDto
import com.ryan.wanandroid.model.dto.TestUserDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.mapper.toModels
import com.ryan.wanandroid.model.model.AppUpdateModel
import com.ryan.wanandroid.model.model.ArticleUrlRuleModel
import com.ryan.wanandroid.model.model.BannerModel
import com.ryan.wanandroid.model.model.DynamicThemeConfigModel
import com.ryan.wanandroid.model.model.SplashAdModel
import com.ryan.wanandroid.model.model.TestUserModel

class DeveloperRepository (private val api: DeveloperApi = ApiManager.developerApi): BaseRepository() {
    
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