package com.ryan.wanandroid.repository

import com.crayon.ryan.net.ApiException
import com.ryan.wanandroid.datasource.remote.response.WanResponse
import com.youth.banner.Transformer

abstract class BaseRepository {
    
    protected suspend fun <T> apiCall(
        block:suspend ()-> WanResponse<T>
    ):T?{
        val response = block()
        if (response.code == 0){
            return response.data
        }else{
            throw ApiException(response.code,response.msg)
        }
    }
    protected suspend fun <Dto,Model> apiCall(
        block:suspend ()-> WanResponse<Dto>,
        mapper:(Dto?)->Model
    ):Model?{
        val response = block()
        if (response.code == 0){
            return mapper(response.data)
        }else{
            throw ApiException(response.code,response.msg)
        }
    }
    

}