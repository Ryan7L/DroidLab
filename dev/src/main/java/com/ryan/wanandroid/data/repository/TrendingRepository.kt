package com.ryan.wanandroid.data.repository

import com.ryan.wanandroid.data.mapper.toWanResponse
import com.ryan.wanandroid.data.remote.api.ApiManager

class TrendingRepository: BaseRepository() {
    private val trendingApi = ApiManager.trendingApi
    
    suspend fun getTrending(platform: String) = execute {
        trendingApi.getTrending(platform).toWanResponse()
    }
}