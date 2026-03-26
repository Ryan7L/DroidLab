package com.ryan.wanandroid.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *       {
 *          "icon": "https://avatar.gitee.com/uploads/64/1696564_goweii.png",
 *          "name": "Goweii",
 *          "desc": "不相信自己的人没有努力的价值",
 *          "github": "https://github.com/goweii",
 *          "jianshu": "https://www.jianshu.com/u/78fecab193fa",
 *          "qq": "",
 *          "qq_group": "147715512",
 *          "qq_group_key": "JmCQm5bb3okRTF3XHl_yyWQCwfcIKkfJ",
 *          "qq_qrcode": "https://gitee.com/goweii/WanAndroidServer/raw/master/about/qq_qrcode.png",
 *          "wx_qrcode": "https://gitee.com/goweii/WanAndroidServer/raw/master/about/wx_qrcode.png",
 *          "zfb_qrcode": "https://gitee.com/goweii/WanAndroidServer/raw/master/about/zfb_qrcode.png"
 *      }
 *
 */
@Serializable
data class DeveloperInfoDto(
    val icon: String,
    val name: String,
    val desc: String,
    val github: String,
    val jianshu: String,
    val qq: String,
    @SerialName("qq_group") val qqGroup: String,
    @SerialName("qq_group_key") val qqGroupKey: String,
    @SerialName("qq_qrcode") val qqQrcode: String,
    @SerialName("wx_qrcode") val wxQrcode: String,
    @SerialName("zfb_qrcode") val zfbQrcode: String
) {
}