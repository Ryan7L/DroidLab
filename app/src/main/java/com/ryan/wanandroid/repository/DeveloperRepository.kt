package com.ryan.wanandroid.repository

import com.ryan.wanandroid.datasource.remote.api.ApiManager
import com.ryan.wanandroid.datasource.remote.api.DeveloperApi
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.AppUpdateModel

class DeveloperRepository (private val api: DeveloperApi = ApiManager.developerApi): BaseRepository() {
    
//    suspend fun getAppUpdateInfo(): AppUpdateModel? = apiCall({
//        api.getAppVersionInfo()
//    }){
//        it?.toModel()
//    }
}