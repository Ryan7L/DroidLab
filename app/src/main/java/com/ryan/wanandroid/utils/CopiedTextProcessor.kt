package com.ryan.wanandroid.utils

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import com.ryan.devdroid.common.utils.AppContextHolder
import com.ryan.wanandroid.utils.utils.LogUtils
import com.ryan.wanandroid.utils.wanpwd.WanPwdParser

/**
 * 剪贴板文本处理器
 *
 * 负责监听并处理剪贴板中的文本内容，支持识别以下类型：
 * - 链接（http / https）
 * - 万能密码（WanPwd）
 * - 其他忽略内容
 *
 * 使用方式：
 * ```
 * // 方式一：注册与调用分离，适合回调注册一次、多处触发的场景
 * CopiedTextProcessor.instance
 *     .onLink { link -> }
 *     .onPwd { parser -> }
 *     .onIgnored { }
 *
 * CopiedTextProcessor.instance.process() // 可多次调用
 *
 * // 方式二：链式一次性调用
 * CopiedTextProcessor.instance
 *     .onLink { link -> }
 *     .onPwd { parser -> }
 *     .onIgnored { }
 *     .process()
 * ```
 *
 * @author CuiZhen
 * @date 2019/12/28
 * GitHub: https://github.com/goweii
 */
class CopiedTextProcessor private constructor() {

    companion object {
        /**
         * 单例实例，使用 SYNCHRONIZED 模式保证多线程环境下的安全性。
         * 通过 lazy 延迟初始化，首次访问时才创建实例。
         */
        val instance: CopiedTextProcessor by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
            CopiedTextProcessor()
        }
    }

    /**
     * 系统剪贴板服务，使用 lazy 延迟获取，避免在构造时过早访问系统服务。
     */
    private val clipboardManager: ClipboardManager by lazy {
        AppContextHolder.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    }

    /**
     * 上一次已处理过的剪贴板文本。
     * 用于去重判断，避免对同一段文本重复触发回调。
     * 调用 [processed] 后更新为当前处理文本。
     */
    private var lastCopiedText: String? = null

    /**
     * 当前从剪贴板读取到的文本。
     * 在每次 [process] 调用时刷新。
     */
    private var currProcessText: String? = null

    /**
     * 识别为链接时触发的回调。
     * 参数为完整的链接字符串。
     * 通过 [onLink] 注册，null 表示未注册。
     */
    private var onLink: ((String) -> Unit)? = null

    /**
     * 识别为万能密码时触发的回调。
     * 参数为解析后的 [WanPwdParser] 对象。
     * 通过 [onPwd] 注册，null 表示未注册。
     */
    private var onPwd: ((WanPwdParser) -> Unit)? = null

    /**
     * 内容被忽略时触发的回调。
     * 以下情况视为忽略：剪贴板为空、内容与上次相同、无法匹配链接或万能密码。
     * 通过 [onIgnored] 注册，null 表示未注册。
     */
    private var onIgnored: (() -> Unit)? = null

    /**
     * 注册链接识别回调。
     *
     * @param block 识别为链接时执行的回调，参数为链接字符串
     * @return 当前实例，支持链式调用
     */
    fun onLink(block: (String) -> Unit): CopiedTextProcessor {
        onLink = block
        return this
    }

    /**
     * 注册万能密码识别回调。
     *
     * @param block 识别为万能密码时执行的回调，参数为 [WanPwdParser] 解析结果
     * @return 当前实例，支持链式调用
     */
    fun onPwd(block: (WanPwdParser) -> Unit): CopiedTextProcessor {
        onPwd = block
        return this
    }

    /**
     * 注册忽略回调。
     *
     * @param block 内容被忽略时执行的回调
     * @return 当前实例，支持链式调用
     */
    fun onIgnored(block: () -> Unit): CopiedTextProcessor {
        onIgnored = block
        return this
    }

    /**
     * 标记当前文本已处理完毕。
     *
     * 将 [currProcessText] 同步到 [lastCopiedText]，
     * 下次 [process] 调用时若剪贴板内容未变化则不会重复触发回调。
     * 通常在回调内容消费完成后调用。
     */
    fun processed() {
        currProcessText?.takeIf { it.isNotEmpty() }?.let {
            lastCopiedText = it
        }
    }

    /**
     * 读取剪贴板内容并按优先级依次尝试匹配，触发对应回调。
     *
     * 匹配优先级：
     * 1. 链接（http / https） → 触发 [onLink]
     * 2. 万能密码             → 触发 [onPwd]
     * 3. 以上均不满足         → 触发 [onIgnored]
     *
     * 以下情况直接触发 [onIgnored]，跳过匹配流程：
     * - 剪贴板为空
     * - 当前内容与上次处理内容相同（去重）
     */
    fun process() {
        // 每次调用时重新读取剪贴板内容
        currProcessText = primaryClipText

        currProcessText
            // 过滤空文本及与上次相同的内容（去重）
            ?.takeIf { it.isNotEmpty() && it != lastCopiedText }
            ?.let { text ->
                when {
                    // 优先判断是否为 http / https 链接
                    text.isLink() -> {
                        onLink?.invoke(text)
                        return
                    }
                    // 其次尝试万能密码解析
                    else -> WanPwdParser.match(text)?.let { parser ->
                        onPwd?.invoke(parser)
                        return
                    }
                }
            }

        // 未命中任何规则，触发忽略回调
        onIgnored?.invoke()
        LogUtils.d("CopiedTextProcessor", "nothing")
    }

    /**
     * 读取剪贴板首条文本内容。
     *
     * 以下情况返回空字符串：
     * - 剪贴板无内容
     * - 条目数为 0
     * - 首条文本为空
     */
    private val primaryClipText: String
        get() = clipboardManager.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.text
            ?.toString()
            ?.takeIf { it.isNotEmpty() }
            ?: ""

    /**
     * 判断当前字符串是否为 http 或 https 链接。
     * 使用 [Uri.parse] 解析 scheme，解析异常时返回 false。
     */
    private fun String.isLink(): Boolean = runCatching {
        Uri.parse(this).scheme?.let { it == "http" || it == "https" } ?: false
    }.getOrDefault(false)
}