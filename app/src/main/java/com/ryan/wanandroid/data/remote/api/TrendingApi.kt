package com.ryan.wanandroid.data.remote.api

import com.ryan.wanandroid.common.core.HEADER_USER_AGENT
import com.ryan.wanandroid.common.core.network.ApiService
import com.ryan.wanandroid.data.remote.dto.TrendingDto
import com.ryan.wanandroid.data.remote.response.TrendingResponse
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

interface TrendingApi : ApiService {
    
    @GET("dailynews")
    @Headers(HEADER_USER_AGENT)
    suspend fun getTrending(@Query("platform") platform: String): TrendingResponse<TrendingDto>
}