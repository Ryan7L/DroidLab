package com.ryan.wanandroid.common.core.web.core.inject

import com.ryan.wanandroid.common.core.web.core.RequestScope
import com.ryan.wanandroid.common.core.web.core.model.WebRequestContext

/**
 * JS 注入计划：把"匹配到的规则"转为"需要执行哪些脚本"。
 * 只做 rule 过滤、排序、脚本 resolve，真正执行交给 JsExecutor。
 */
class JsInjectionPlanner(
    private val repository: JsRuleRepository,
    private val matcher: JsRuleMatcher,
    private val resolver: JsScriptResolver,
) {
    fun plan(requestContext: WebRequestContext, scope: RequestScope, stage: InjectionStage): List<String> {
        val rules = repository.getRules()
        if (rules.isEmpty()) return emptyList()
        return rules.asSequence()
            .filter { matcher.matches(it, requestContext, stage) }
            .sortedByDescending { it.priority }
            .mapNotNull { resolver.resolve(it, requestContext, scope) }
            .toList()
    }
}
