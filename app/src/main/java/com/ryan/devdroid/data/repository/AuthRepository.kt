package com.ryan.devdroid.data.repository

import com.ryan.devdroid.data.remote.api.ApiManager
import com.ryan.devdroid.data.remote.api.WanApi

class AuthRepository(private val api: WanApi = ApiManager.wanApi) : BaseRepository() {
    
    
    suspend fun register(username: String, password: String) = execute {
        api.register(username, password, password)
    }
    
    suspend fun login(username: String, password: String) = execute {
        api.login(username, password)
    }
    
    suspend fun logout() = execute {
        api.logout()
    }
}

