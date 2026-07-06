package com.ryan.devdroid.data.remote.api

import com.ryan.devdroid.common.core.HEADER_USER_AGENT
import com.ryan.devdroid.common.core.network.ApiService
import com.ryan.devdroid.data.remote.response.PoetryResponse
import retrofit2.http.GET
import retrofit2.http.Headers

interface PoetryApi : ApiService {
    
    
    @GET("daily-poem?dataSource=LOCAL_DAILY_POEM")
    @Headers(HEADER_USER_AGENT)
    suspend fun getPoetry(): PoetryResponse
}