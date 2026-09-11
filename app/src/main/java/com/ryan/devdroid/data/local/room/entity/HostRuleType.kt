package com.ryan.devdroid.data.local.room.entity

/**
 * Host 拦截规则类型。
 */
enum class HostRuleType {
    
    /**
     * 白名单。
     *
     * 表示该 Host 按白名单规则处理。
     */
    WHITE,
    
    /**
     * 黑名单。
     *
     * 表示该 Host 按黑名单规则处理。
     */
    BLACK
}