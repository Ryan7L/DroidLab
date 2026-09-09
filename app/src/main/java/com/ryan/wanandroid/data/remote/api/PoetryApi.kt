package com.ryan.wanandroid.data.remote.api

import com.ryan.wanandroid.common.core.HEADER_USER_AGENT
import com.ryan.wanandroid.common.core.network.ApiService
import com.ryan.wanandroid.data.remote.response.PoetryResponse
import retrofit2.http.GET
import retrofit2.http.Headers

interface PoetryApi : ApiService {
    
    
    @GET("daily-poem?dataSource=LOCAL_DAILY_POEM")
    @Headers(HEADER_USER_AGENT)
    suspend fun getPoetry(): PoetryResponse
}