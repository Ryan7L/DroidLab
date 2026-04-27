package com.ryan.wanandroid.datasource.remote.response

import com.crayon.ryan.net.ApiException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WanResponse<T>(
    @SerialName("errorCode") val code: Int,
    val data: T?,
    @SerialName("errorMsg") val msg: String
){
//    val isSuccess get() = code == 0
//
//    fun toResult(): Result<T> = when {
//        isSuccess && data != null -> Result.success(data)
//        isSuccess && data == null -> Result.failure(NullPointerException("data is null"))
//        else -> Result.failure(ApiException(code, msg))
//    }
}
