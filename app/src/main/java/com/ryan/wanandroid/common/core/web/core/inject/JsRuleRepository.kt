package com.ryan.wanandroid.common.core.web.core.inject

/**
 * JS 规则仓库：负责从服务端获取规则，并提供给注入引擎读取。
 *
 * 约束：shouldInterceptRequest 可能在多个线程读规则，
 * getRules() 必须随时可读（返回上次成功缓存的结果）。
 */
interface JsRuleRepository {
    /** 返回当前可用规则（通常是内存缓存）。失败时返回空列表。 */
    fun getRules(): List<JsInjectionRule>

    /** 主动刷新规则（通常从服务端拉取）。 */
    fun refresh()
}
