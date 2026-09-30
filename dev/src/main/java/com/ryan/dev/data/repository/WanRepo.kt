package com.ryan.dev.data.repository

import com.ryan.dev.common.base.BaseRepository
import com.ryan.dev.data.remote.api.ApiManager

object WanRepo : BaseRepository() {
    private val api = ApiManager.wanApi
    suspend fun login(userName: String, password: String) = execute {
        api.login(userName, password)
    }
    
    suspend fun register(userName: String, password: String, repassword: String) = execute {
        api.register(userName, password, repassword)
    }
}