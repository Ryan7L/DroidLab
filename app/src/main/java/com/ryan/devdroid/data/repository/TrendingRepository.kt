package com.ryan.devdroid.data.repository

import com.ryan.devdroid.data.mapper.toWanResponse
import com.ryan.devdroid.data.remote.api.ApiManager

class TrendingRepository: BaseRepository() {
    private val trendingApi = ApiManager.trendingApi
    
    suspend fun getTrending(platform: String) = execute {
        trendingApi.getTrending(platform).toWanResponse()
    }
}