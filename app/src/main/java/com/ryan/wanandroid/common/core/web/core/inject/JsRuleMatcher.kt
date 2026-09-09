package com.ryan.wanandroid.common.core.web.core.inject

import com.ryan.wanandroid.common.core.web.core.model.FrameScope
import com.ryan.wanandroid.common.core.web.core.model.FrameType
import com.ryan.wanandroid.common.core.web.core.model.WebRequestContext
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/**
 * JS 规则匹配器：编译正则 + frameScope 判断 + stage 判断。
 * 编译后的 Pattern 缓存在 ConcurrentHashMap 中，因为 match 会高频调用。
 */
class JsRuleMatcher {
    private val compiledCache = ConcurrentHashMap<String, Pattern>()

    fun matches(rule: JsInjectionRule, requestContext: WebRequestContext, stage: InjectionStage): Boolean {
        if (!rule.enabled) return false
        if (rule.stage != stage) return false
        if (!matchesFrameScope(rule.frameScope, requestContext.frameType)) return false
        val pattern = compileRegexPattern(rule.urlRegex) ?: return false
        return runCatching { pattern.matcher(requestContext.url).find() }.getOrDefault(false)
    }

    private fun matchesFrameScope(scope: FrameScope, frameType: FrameType): Boolean {
        return when (scope) {
            FrameScope.ALL_FRAMES -> true
            FrameScope.MAIN_FRAME_ONLY -> frameType == FrameType.MAIN
            FrameScope.SUB_FRAMES_ONLY -> frameType == FrameType.SUB
        }
    }

    private fun compileRegexPattern(regex: String): Pattern? {
        compiledCache[regex]?.let { return it }
        val compiled = try {
            Pattern.compile(regex)
        } catch (e: PatternSyntaxException) {
            e.printStackTrace()
            null
        }
        if (compiled != null) {
            compiledCache[regex] = compiled
        }
        return compiled
    }
}
