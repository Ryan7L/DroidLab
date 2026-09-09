package com.ryan.wanandroid.common.core.web.core.inject

import com.ryan.wanandroid.common.core.web.core.model.FrameScope

/** JS 注入的时机。 */
enum class InjectionStage {
    DOCUMENT_START, DOM_READY, PAGE_FINISHED,
}

/**
 * 服务端下发的 JS 注入规则。
 *
 * 可直接映射为后端 JSON 字段：
 * - id：规则唯一标识
 * - enabled：是否开启
 * - priority：优先级（用于多个规则排序）
 * - urlRegex：命中 url 的正则
 * - frameScope：命中 frame 范围
 * - stage：注入时机
 * - payload：脚本载荷（内联 / 远端脚本 url）
 * - version：用于缓存与灰度控制
 */
data class JsInjectionRule(
    val id: String,
    val enabled: Boolean = true,
    val priority: Int = 0,
    val urlRegex: String,
    val frameScope: FrameScope = FrameScope.ALL_FRAMES,
    val stage: InjectionStage = InjectionStage.PAGE_FINISHED,
    val payload: JsPayload,
    val version: String? = null,
)

/** JS 载荷：内联脚本或远端脚本地址。 */
sealed interface JsPayload {
    data class Inline(val script: String) : JsPayload
    data class Remote(val url: String) : JsPayload
}
