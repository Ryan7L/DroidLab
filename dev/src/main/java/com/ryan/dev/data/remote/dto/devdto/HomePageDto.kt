package com.ryan.dev.data.remote.dto.devdto

import kotlinx.serialization.Serializable

/**
 *      {
 *
 * 		        "homeTitle": null,
 * 		        "toolbarBgColor": "",
 * 		        "toolbarBgUrl": "",
 * 		        "secondFloorBgUrl": "",
 * 		        "secondFloorBgBlur": 0.05,
 * 		        "enableDateRanges": ["202602110000-202603032359"]
 *
 * 	}
 *
 */
@Serializable
data class HomePageDto(
    val homeTitle: String?,
    val toolbarBgColor: String,
    val toolbarBgUrl: String,
    val secondFloorBgUrl: String,
    val secondFloorBgBlur: Double,
    val enableDateRanges: List<String>?
)
