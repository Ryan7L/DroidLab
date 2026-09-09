package com.ryan.wanandroid.common.core.web.core.model

import android.webkit.WebView

/**
 * WebView 长按/点击命中测试结果的封装类。
 *
 * 对 [WebView.HitTestResult] 进行包装,将 Android 原生的 int 类型常量
 * 转换为类型安全的枚举 [Type],避免直接使用魔法数字,便于业务层判断和维护。
 *
 * @property result WebView 原生返回的命中测试结果对象
 */
data class HitResult(
    private val result: WebView.HitTestResult
) {
    
    /**
     * 命中类型与枚举的映射表。
     *
     * 使用 Map 而非 when 表达式的原因:
     * 1. 避免每次调用 getType() 都重新执行一遍 when 分支匹配,
     *    Map 只在类加载时构建一次,查询为 O(1)。
     * 2. 新增类型时只需在 Map 中增加一条映射,结构更清晰。
     *
     * companion object 保证该映射表在所有 HitResult 实例间共享,
     * 不会随对象创建重复分配内存。
     */
    companion object {
        private val TYPE_MAP = mapOf(
            WebView.HitTestResult.ANCHOR_TYPE to Type.ANCHOR_TYPE,
            WebView.HitTestResult.PHONE_TYPE to Type.PHONE_TYPE,
            WebView.HitTestResult.GEO_TYPE to Type.GEO_TYPE,
            WebView.HitTestResult.EMAIL_TYPE to Type.EMAIL_TYPE,
            WebView.HitTestResult.IMAGE_TYPE to Type.IMAGE_TYPE,
            WebView.HitTestResult.IMAGE_ANCHOR_TYPE to Type.IMAGE_ANCHOR_TYPE,
            WebView.HitTestResult.SRC_ANCHOR_TYPE to Type.SRC_ANCHOR_TYPE,
            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE to Type.SRC_IMAGE_ANCHOR_TYPE,
            WebView.HitTestResult.EDIT_TEXT_TYPE to Type.EDIT_TEXT_TYPE
        )
    }
    
    /**
     * 获取命中类型对应的枚举值。
     *
     * 若 [result.type] 不在映射表中(如 UNKNOWN_TYPE,
     * 或未来 Android 系统新增了未适配的类型),统一返回 [Type.UNKNOWN_TYPE],
     * 保证方法永远不会返回 null 或抛出异常,调用方无需做额外的空判断。
     *
     * @return 命中类型枚举
     */
    val type: Type
        get() = TYPE_MAP[result.type] ?: Type.UNKNOWN_TYPE
    
    /**
     * 获取命中结果的额外信息(extra)。
     *
     * 例如:
     * - ANCHOR_TYPE / SRC_ANCHOR_TYPE:通常是链接的 URL
     * - IMAGE_TYPE:图片的 URL
     * - PHONE_TYPE:电话号码
     * - EMAIL_TYPE:邮箱地址
     *
     * result.extra 在原生 API 中可能为 null(例如命中类型为 UNKNOWN_TYPE 时),
     * 这里用 Elvis 操作符兜底返回空字符串,避免调用方处理 null。
     *
     * @return 额外信息字符串,若无则返回空字符串
     */
    val extra: String
        get() = result.extra ?: ""
    
    /**
     * 命中类型枚举,与 [WebView.HitTestResult] 中的常量一一对应。
     */
    enum class Type {
        /** 未知类型 / 未命中任何可识别元素 */
        UNKNOWN_TYPE,
        /** 链接锚点(非图片、非 src 类型的普通超链接) */
        ANCHOR_TYPE,
        /** 电话号码 */
        PHONE_TYPE,
        /** 地理位置信息(地图地址) */
        GEO_TYPE,
        /** 邮箱地址 */
        EMAIL_TYPE,
        /** 图片(非链接图片) */
        IMAGE_TYPE,
        /** 带链接的图片(点击图片会跳转) */
        IMAGE_ANCHOR_TYPE,
        /** 带 src 属性的锚点链接 */
        SRC_ANCHOR_TYPE,
        /** 带 src 属性的图片链接 */
        SRC_IMAGE_ANCHOR_TYPE,
        /** 可编辑文本框 */
        EDIT_TEXT_TYPE
    }
}
