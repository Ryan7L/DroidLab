//package com.ryan.devdroid.data.datasource.remote.api
//
//import com.crayon.ryan.net.ApiService
//import com.ryan.devdroid.model.dto.PoetryDto
//import kotlinx.serialization.Serializable
//import kotlinx.serialization.json.JsonElement
//import retrofit2.http.GET
//import retrofit2.http.Header
//import retrofit2.http.Headers
//
//interface PoetryApi : ApiService {
//    @GET("token")
//    @Headers(value = [HEADER_USER_AGENT])
//    suspend fun getToken(): PoetryTokenResponse
//
//    @GET("sentence")
//    @Headers(value = [HEADER_USER_AGENT])
//    suspend fun getPoetry(@Header("X-User-Token") token: String): PoetryResponse
//
//}
//
//@Serializable
//data class PoetryResponse(
//    val status: String,
//    val data: PoetryDto,
//    val token: String?,
//    val ipAddress: String,
//    val warning: JsonElement?
//)
//@Serializable
//data class PoetryTokenResponse(
//    val status: String,
//    val data: String,
//)
