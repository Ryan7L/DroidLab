package com.ryan.wanandroid.repository

import com.ryan.wanandroid.datasource.remote.api.ApiManager
import com.ryan.wanandroid.datasource.remote.api.DeveloperApi
import com.ryan.wanandroid.model.dto.AppUpdateDto
import com.ryan.wanandroid.model.dto.TestUserDto
import com.ryan.wanandroid.model.mapper.toModel
import com.ryan.wanandroid.model.model.AppUpdateModel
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
    
}