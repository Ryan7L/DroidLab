package com.ryan.wanandroid.data.repository

import com.ryan.wanandroid.data.mapper.toWanResponse
import com.ryan.wanandroid.data.remote.api.ApiManager

class PoetryRepository : BaseRepository() {

    private val api = ApiManager.poetryApi
    
    suspend fun getPoetry() = execute { api.getPoetry().toWanResponse() }
    
}