package com.ryan.wanandroid.model.dto

import com.ryan.wanandroid.utils.DateRangeUtils
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *      {
 *        "grayFilter": false,
 *        "_theme_": "空为默认主题，其他主题包括:red,green,pink,gold",
 *        "theme": "red",
 *        "homeTitle": null,
 *        "actionBarBgColor": "",
 *        "actionBarBgImageUrl": "",
 *        "secondFloorBgImageUrl": "",
 *        "secondFloorBgImageBlurPercent": 0.05,
 *        "_enableAtDate_": "null为立即开启，[]为不开启，指定日期范围[202012300000-202101040000,202012300000-202101040000]为指定时间段开启",
 *        "enableAtDate": [
 *          "202602110000-202603032359"
 *        ]
 *      }
 *
 */
@Serializable
data class ThemeConfigDto(
    @SerialName("grayFilter") val gray: Boolean = false,
    val theme: String = "",
    val homeTitle: String? = null,
    val actionBarBgColor: String = "",
    val actionBarBgImageUrl: String = "",
    val secondFloorBgImageUrl: String = "",
    val secondFloorBgImageBlurPercent: Double = 0.0,
    val enableAtDate: List<String> = emptyList()

) {
    fun enableNow(): Boolean = DateRangeUtils.parse(enableAtDate)?.any {
        DateRangeUtils.containsNow(it)
    } ?: true
}