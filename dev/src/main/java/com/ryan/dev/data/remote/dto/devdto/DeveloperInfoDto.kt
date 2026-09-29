package com.ryan.dev.data.remote.dto.devdto

import kotlinx.serialization.Serializable

/**
 *      {
 *
 * 		        "avatar": "https://avatar.gitee.com/uploads/64/1696564_goweii.png",
 * 		        "name": "Goweii",
 * 		        "desc": "不相信自己的人没有努力的价值",
 * 		        "githubUrl": "https://github.com/goweii",
 * 		        "jianshuUrl": "https://www.jianshu.com/u/78fecab193fa",
 * 		        "qq": "",
 * 		        "qqGroup": "147715512",
 * 		        "qqGroupKey": "JmCQm5bb3okRTF3XHl_yyWQCwfcIKkfJ",
 * 		        "qqQrUrl": "https://cdn.jsdelivr.net/gh/Ryan7L/DroidLabServer@main/img/qq_qrcode.png",
 * 		        "wechatQrUrl": "https://cdn.jsdelivr.net/gh/Ryan7L/DroidLabServer@main/img/wx_qrcode.png",
 * 		        "alipayQrUrl": "https://cdn.jsdelivr.net/gh/Ryan7L/DroidLabServer@main/img/zfb_qrcode.png"
 *
 * 	}
 *
 */
@Serializable
data class DeveloperInfoDto(
    val avatar: String,
    val name: String,
    val desc: String,
    val githubUrl: String,
    val jianshuUrl: String,
    val qq: String,
    val qqGroup: String,
    val qqGroupKey: String,
    val qqQrUrl: String,
    val wechatQrUrl: String,
    val alipayQrUrl: String
)
