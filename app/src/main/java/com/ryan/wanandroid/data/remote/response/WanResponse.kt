package com.ryan.wanandroid.data.remote.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *      {
 *          "data": ...,
 *          "errorCode": 0,
 *          "errorMsg": ""
 *      }
 *
 */
@Serializable
data class WanResponse<T>(
    val data: T?,
    @SerialName("errorCode") val code: Int,
    @SerialName("errorMsg") val message: String
)