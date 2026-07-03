package com.ryan.devdroid.domain.model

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
data class BaseResponse<T>(
    val data: T?,
    @SerialName("errorCode") val code: Int,
    @SerialName("errorMsg") val message: String
)
