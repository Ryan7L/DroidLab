package com.ryan.dev.data.repository

import com.ryan.dev.common.base.BaseRepository
import com.ryan.dev.data.remote.api.ApiManager
import com.ryan.dev.data.remote.response.toWanResponse


object TrendingRepo: BaseRepository() {
    private val trendingApi = ApiManager.trendingApi
    
    suspend fun getTrending(platform: String) = execute {
        trendingApi.getDailyNews(platform).toWanResponse()
    }
}