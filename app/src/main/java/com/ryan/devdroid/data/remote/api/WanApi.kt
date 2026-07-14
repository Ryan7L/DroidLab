package com.ryan.devdroid.data.remote.api

import com.ryan.devdroid.common.core.network.ApiService
import com.ryan.devdroid.data.remote.dto.AuthDto
import com.ryan.devdroid.data.remote.dto.WanBannerDto
import com.ryan.devdroid.data.remote.response.WanResponse
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST

interface WanApi : ApiService {
    
    @FormUrlEncoded
    @POST("user/register")
   suspend fun register(
        @Field("username") username: String,
        @Field("password") password: String,
        @Field("repassword") repassword: String
    ): WanResponse<AuthDto>
    
    @FormUrlEncoded
    @POST("user/login")
    suspend fun login(
        @Field("username") username: String, @Field("password") password: String
    ): WanResponse<AuthDto>
    
    @GET("user/logout/json")
    suspend fun logout(): WanResponse<Unit>
 
    @GET("banner/json")
    suspend fun getBanner(): WanResponse<List<WanBannerDto>>
}