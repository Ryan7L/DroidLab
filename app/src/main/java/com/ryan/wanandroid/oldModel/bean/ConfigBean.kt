package com.ryan.wanandroid.oldModel.bean

/**
 *      {
 *         "grayFilter": false,
 *         "_theme_": "空为默认主题，其他主题包括:red,green,pink,gold",
 *         "theme": "red",
 *         "homeTitle": null,
 *         "actionBarBgColor": "",
 *         "actionBarBgImageUrl": "",
 *         "secondFloorBgImageUrl": "",
 *         "secondFloorBgImageBlurPercent": 0.05,
 *         "_enableAtDate_": "null为立即开启，[]为不开启，指定日期范围[202012300000-202101040000,202012300000-202101040000]为指定时间段开启",
 *         "enableAtDate": [
 *             "202602110000-202603032359"
 *         ]
 *     }
 *
 */
data class ConfigBean(
    val grayFilter: Boolean,
    val theme: String,
    val homeTitle: String,
    val actionBarBgColor: String,
    val actionBarBgImageUrl: String,
    val secondFloorBgImageUrl: String,
    val secondFloorBgImageBlurPercent: Float,
    val enableAtDate: List<String>?,
    val _theme_: String,
    val _enableAtDate_: String
){
    fun isEnableAtNow(): Boolean {
        val list = DateRangeEntity.parse(enableAtDate) ?: return true
        for (entity in list) {
            if (entity.containsNow()) {
                return true
            }
        }
        return false
    }
}
