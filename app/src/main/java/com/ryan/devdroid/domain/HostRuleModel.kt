package com.ryan.devdroid.domain

import com.ryan.devdroid.data.local.room.entity.HostRuleType

/**
 * Host 拦截规则（对外模型）。
 *
 * 只包含业务层实际使用的字段：
 *   - [host] 域名
 *   - [type] 规则类型（白名单 / 黑名单）
 *
 * Room 内部字段（enabled、builtIn、userModified、deleted、builtInVersion）
 * 由 Repository 层处理，不暴露给调用方。
 */
data class HostRuleModel(
    val host: String,
    val type: HostRuleType
)
