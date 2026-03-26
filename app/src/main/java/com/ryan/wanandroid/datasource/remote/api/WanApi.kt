package com.ryan.wanandroid.datasource.remote.api

import com.crayon.ryan.net.ApiService
import com.ryan.wanandroid.datasource.remote.response.WanResponse
import com.ryan.wanandroid.model.dto.BookDto
import retrofit2.http.GET

interface WanApi: ApiService {
    @GET("chapter/547/sublist/json")
    suspend fun getBooks(): WanResponse<List<BookDto>>
}