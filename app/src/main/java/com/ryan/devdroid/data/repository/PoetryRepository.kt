package com.ryan.devdroid.data.repository

import com.ryan.devdroid.data.mapper.toWanResponse
import com.ryan.devdroid.data.remote.api.ApiManager

class PoetryRepository : BaseRepository() {

    private val api = ApiManager.poetryApi
    
    suspend fun getPoetry() = execute { api.getPoetry().toWanResponse() }
    
}