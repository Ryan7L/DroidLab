package com.ryan.dev.domain.model

data class DeveloperInfoMode(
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