package com.crayon.droidlab.data.remote.api

import com.crayon.droidlab.common.network.ApiService
import com.crayon.droidlab.data.remote.dto.TrendingDto
import com.crayon.droidlab.data.remote.response.TrendingResponse
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

interface TrendingApi : ApiService {
    
    @GET("dailynews")
    @Headers(HEADER_USER_AGENT)
    suspend fun getTrending(@Query("platform") platform: String): TrendingResponse<TrendingDto>
}