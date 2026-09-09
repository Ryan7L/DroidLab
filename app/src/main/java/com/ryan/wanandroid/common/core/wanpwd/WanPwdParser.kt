package com.ryan.wanandroid.common.core.wanpwd

import com.ryan.wanandroid.common.core.wanpwd.WanPwdParser.match
import com.ryan.wanandroid.BuildConfig

/**
 * 口令类型枚举。
 *
 * 优化说明：Java 版的 find() 用静态 for 循环遍历 values() 查找，
 * Kotlin 用 `entries.firstOrNull {}` 一行表达，语义等价但更简洁。
 * （`entries` 是 Kotlin 1.9+ 对 enum values() 的替代写法，避免每次调用都拷贝数组。）
 */
enum class WanPwdType(val flag: String) {
    UNKNOWN(""),
    QQ(BuildConfig.WANPWD_TYPE_QQ),
    USERPAGE(BuildConfig.WANPWD_TYPE_USERPAGE),
    CDKEY(BuildConfig.WANPWD_TYPE_CDKEY),
    WEB(BuildConfig.WANPWD_TYPE_WEB),
    ABOUTME(BuildConfig.WANPWD_TYPE_ABOUTME),
    CREATE_CDKEY(BuildConfig.WANPWD_TYPE_CREATE_CDKEY);

    companion object {
        fun find(flag: String?): WanPwdType = entries.firstOrNull { it.flag == flag } ?: UNKNOWN
    }
}

/**
 * 解析出的口令数据：类型 + 内容。
 *
 * 优化说明：
 * - 用 `data class` 替代 Java 里手写的 equals()/hashCode()，编译器自动生成，
 *   且默认按值比较，语义和原实现一致（原 equals 也是按 type + content 比较）。
 * - 新增 [toWanPwd] 方法，把"类型 -> 具体实现类"的映射从 WanPwdParser 的构造函数
 *   里搬到这里。这样 WanPwdParser 不再需要持有状态、也不需要自己的 equals/hashCode，
 *   Pwd 自己就知道该"变成"哪个 IWanPwd 实现，职责更清晰。
 * - 用 `when` 对 WanPwdType 做穷尽匹配：以后新增枚举值时，
 *   如果忘记在这里补充对应分支，编译器会直接报错，比 Java 的 switch + default 更安全。
 */
data class Pwd(
    val type: WanPwdType = WanPwdType.UNKNOWN,
    val content: String? = null
) {
    fun toWanPwd(): IWanPwd = when (type) {
        WanPwdType.UNKNOWN -> UnknownWanPwd
        WanPwdType.CDKEY -> CDKeyWanPwd(content.orEmpty())
        WanPwdType.QQ -> QQWanPwd(content.orEmpty())
        WanPwdType.USERPAGE -> UserPageWanPwd(content.orEmpty())
        WanPwdType.WEB -> WebWanPwd(content.orEmpty())
        WanPwdType.ABOUTME -> AboutMeWanPwd
        WanPwdType.CREATE_CDKEY -> CreateCDKeyWanPwd(content.orEmpty())
    }
}

/**
 * 口令解析器。
 *
 * 优化说明：Java 版是一个"有状态"的类，构造时就把 Pwd 解析成对应的 IWanPwd 并持有
 * 两个字段，还额外实现了 equals()/hashCode()（但整个项目似乎并没有真正利用这两个方法
 * 做实例比较），这些都属于不必要的状态和样板代码。
 *
 * 这里把它降级为一个无状态的 `object`，对外只暴露一个纯函数 [match]：
 * 输入一段文本，直接返回解析结果 IWanPwd?（找不到或找到多个候选都返回 null）。
 * 调用方不再需要关心中间的 WanPwdParser / Pwd 实例，用起来更直接：
 *
 *   val wanPwd = WanPwdParser.match(clipboardText) ?: return
 *   dialog.show(wanPwd.showText, wanPwd.btnText) { wanPwd.runnable?.invoke() }
 */
object WanPwdParser {

    private val PATTERN_PASSWORD = Regex(BuildConfig.WANPWD_PATTERN)

    /**
     * 从一段文本中查找唯一匹配的口令，并解析为对应的 [IWanPwd]。
     * 若文本中不存在，或存在多个候选口令（无法唯一确定），返回 null。
     */
    fun match(text: String): IWanPwd? {
        val candidates = findPasswords(text)
        if (candidates.size != 1) return null
        return parsePassword(candidates[0]).toWanPwd()
    }

    /** 用正则找出文本中所有疑似口令的片段 */
    private fun findPasswords(text: String): List<String> =
        PATTERN_PASSWORD.findAll(text).map { it.value }.toList()

    /** 把一段完整的口令字符串拆分成 类型 + 内容 */
    private fun parsePassword(pwd: String): Pwd {
        if (!PATTERN_PASSWORD.matches(pwd)) return Pwd()

        // 分隔符取自 WANPWD_FORMAT 格式串本身的第二个字符（原逻辑保持不变）
        val split = BuildConfig.WANPWD_FORMAT.format("", "")[1].toString()
        val parts = pwd.substring(1, pwd.length - 1).split(split)

//        parts.forEach { LogUtils.d("CopiedTextProcessor", "parsePassword=$it") }

        if (parts.size != 2) return Pwd()
        return Pwd(WanPwdType.find(parts[0]), parts[1])
    }
}
