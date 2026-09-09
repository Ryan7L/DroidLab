package com.ryan.wanandroid.common.core.web.wan.inject

import com.ryan.wanandroid.common.core.web.core.network.WebHttpClient
import com.ryan.wanandroid.common.core.web.wan.inject.CssStyleManager.FILE_CACHE_TTL_MS
import com.ryan.wanandroid.common.core.web.wan.inject.CssStyleManager.addStyle
import com.ryan.wanandroid.common.core.web.wan.inject.CssStyleManager.disableJsModifyCss
import com.ryan.wanandroid.common.core.web.wan.inject.CssStyleManager.disableJsModifyCssScript
import com.ryan.wanandroid.common.core.web.wan.inject.CssStyleManager.get
import com.ryan.wanandroid.common.core.web.wan.inject.CssStyleManager.getFromFile
import com.ryan.wanandroid.common.core.web.wan.inject.CssStyleManager.getFromNet
import com.ryan.wanandroid.common.core.web.wan.inject.CssStyleManager.memoryCache
import com.ryan.wanandroid.common.ext.filesDirectory
import com.ryan.wanandroid.common.utils.AppContextHolder
import com.ryan.wanandroid.common.Constant
import com.ryan.wanandroid.http.DeveloperHostInterceptor
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

/**
 * 阅读模式 CSS 样式管理器：负责将指定主题的 CSS 样式插入到文章 HTML 中，
 * 并维护该 CSS 内容自身的三级缓存（内存 -> 磁盘文件 -> 网络）。
 *
 * 三级缓存的读取顺序（见 [get]）：
 * 1. 内存缓存 [memoryCache]：进程存活期内最快，但重启后丢失；
 * 2. 磁盘文件缓存：跨进程持久化，依据文件修改时间判断是否过期（见 [getFromFile]）；
 * 3. 网络请求 [getFromNet]：磁盘缓存不存在或已过期时才会触发。
 */
object CssStyleManager {
    
    // 三个正则分别用于定位 HTML 中的 <head>、<script>、<style> 标签及其内容。
    // 提到类级别只编译一次，避免每次调用都重新编译正则
    // （java.util.regex.Pattern.compile 本身有一定开销，而这三个正则内容是固定不变的）。
    private val headPattern = Pattern.compile("(<head[\\s\\S]*?>)([\\s\\S]*?)(</head>)")
    private val scriptPattern = Pattern.compile("(<script[\\s\\S]*?>)([\\s\\S]*?)(</script>)")
    private val stylePattern = Pattern.compile("(<style[\\s\\S]*?>)([\\s\\S]*?)(</style>)")
    
    /**
     * 注入到页面第一个 `<script>` 标签末尾的脚本：将 `HTMLElement.prototype.style` 的
     * setter 重写为抛异常，阻止页面自身的 JS 在阅读模式下动态修改元素的行内样式，
     * 避免阅读模式注入的排版样式被页面脚本覆盖。
     *
     * 通过 [disableJsModifyCss] 显式接入，不在 [addStyle]/[get] 中自动调用——
     * 是否需要禁止页面 JS 改样式，由调用方（如具体的阅读模式拦截器）按需决定，
     * 因为这会改变页面原有 JS 行为，不适合作为默认的隐式副作用。
     */
    private val disableJsModifyCssScript = """
        Object.defineProperty(HTMLElement.prototype, 'style', {
          get: function() {
            return this.attributes.style;
          },
          set: function(value) {
            throw new Error('CSS modification is not allowed.');
          }
        });
    """.trimIndent()
    
    /**
     * CSS 资源的请求 base url，host 使用虚拟域名 [DeveloperHostInterceptor.DEVELOPER_HOST]，
     * 实际请求会被 [DeveloperHostInterceptor] 拦截并重定向到真实镜像服务器地址。
     * 引用同一个常量而非各自硬编码字符串，避免两边不一致导致的静默失效
     * （host 对不上，请求会被正常发出但不会被拦截重写，最终指向一个不存在的域名）。
     */
    private const val NET_BASE_URL = "https://goweii/web/css/"
    
    /**
     * 磁盘文件缓存的有效期：超过这个时长视为过期，重新向网络请求。
     * 过期判断依据的是文件本身的最后修改时间（见 [getFromFile]），而不是进程内存状态——
     * 内存状态在每次冷启动后都会丢失，若以内存状态判断过期，磁盘缓存实际上永远不会被
     * 真正读取到（每次冷启动后的第一次调用都会因为内存里查不到记录而被误判为"已过期"）。
     */
    private const val FILE_CACHE_TTL_MS = 24 * 60 * 60 * 1000L
    
    // 用 ConcurrentHashMap 而非普通 HashMap：CSS 请求可能被多个页面/多个线程并发触发，
    // 普通 HashMap 在并发读写下有数据不一致甚至死循环（扩容时）的风险。
    private val memoryCache = ConcurrentHashMap<String, String>()
    
    /**
     * 在 HTML 的 `<head>` 标签内插入指定主题的 `<style>` 标签。
     *
     * @param html 原始文章 HTML
     * @param name 主题名，对应 CSS 缓存的 key，同时也是网络请求路径的一部分（见 [getFromNet]）
     * @return 插入样式后的 HTML；若未找到 `<head>` 标签或对应主题没有可用 CSS，原样返回
     */
    fun addStyle(html: String, name: String): String {
        val matcher = headPattern.matcher(html)
        if (!matcher.find()) return html
        
        val start = matcher.start(0)
        val end = matcher.end(0)
        val result = StringBuilder()
        result.append(html, 0, start)
        result.append(matcher.group(1)) // <head ...> 开始标签本身
        result.append('\n')
        get(name)?.let { css ->
            result.append("<style>\n")
            result.append(css)
            result.append("\n</style>\n")
        }
        result.append(matcher.group(2)) // <head> 原有内容
        result.append(matcher.group(3)) // </head> 结束标签
        result.append(html, end, html.length)
        return result.toString()
    }
    
    /**
     * 在 HTML 第一个 `<script>` 标签内追加 [disableJsModifyCssScript]，
     * 阻止页面自身的 JS 修改元素的行内样式。
     *
     * 是否调用由使用方决定（见 [disableJsModifyCssScript] 的说明），
     * 典型用法是在阅读模式渲染流程中，紧跟 [addStyle] 之后对同一份 html 调用本方法。
     *
     * @return 处理后的 HTML；若 HTML 中不存在 `<script>` 标签，原样返回
     */
    fun disableJsModifyCss(html: String): String {
        val matcher = scriptPattern.matcher(html)
        if (!matcher.find()) return html
        
        val start = matcher.start(0)
        val end = matcher.end(0)
        val result = StringBuilder()
        result.append(html, 0, start)
        result.append(matcher.group(1)) // <script ...> 开始标签
        result.append(matcher.group(2)) // 原有脚本内容
        result.append('\n')
        result.append(disableJsModifyCssScript)
        result.append('\n')
        result.append(matcher.group(3)) // </script> 结束标签
        result.append(html, end, html.length)
        return result.toString()
    }
    
    /**
     * 将指定主题的 CSS 追加到 HTML 中第一个已存在的 `<style>` 标签内容末尾。
     * 与 [addStyle] 的区别：[addStyle] 是在 `<head>` 内新增一个 `<style>` 标签，
     * 这个方法是往 HTML 里已有的第一个 `<style>` 标签里追加内容。
     *
     * @return 追加样式后的 HTML；若没有可用 CSS 或 HTML 中不存在 `<style>` 标签，原样返回
     */
    fun appendCssOnFirstStyle(html: String, name: String): String {
        val css = get(name) ?: return html
        val matcher = stylePattern.matcher(html)
        if (!matcher.find()) return html
        
        val start = matcher.start(0)
        val end = matcher.end(0)
        val result = StringBuilder()
        result.append(html, 0, start)
        result.append(matcher.group(1)) // <style ...> 开始标签
        result.append(matcher.group(2)) // 原有样式内容
        result.append('\n')
        result.append(css)
        result.append('\n')
        result.append(matcher.group(3)) // </style> 结束标签
        result.append(html, end, html.length)
        return result.toString()
    }
    
    /**
     * 获取指定主题的 CSS 内容，依次尝试内存缓存、磁盘文件缓存、网络请求。
     * 命中磁盘或网络后会回填到内存缓存；命中网络后还会写入磁盘文件。
     *
     * @param name 主题名
     * @return CSS 文本内容，三级缓存都未命中（含网络请求失败）时返回 null
     */
    fun get(name: String): String? {
        memoryCache[name]?.let { return it }
        
        getFromFile(name)?.let { css ->
            memoryCache[name] = css
            return css
        }
        
        val css = getFromNet(name) ?: return null
        memoryCache[name] = css
        writeToFile(name, css)
        return css
    }
    
    /**
     * 从磁盘文件读取 CSS，若文件不存在或已超过 [FILE_CACHE_TTL_MS] 未更新则视为未命中。
     *
     * 过期判断使用 [File.lastModified]（文件系统层面的修改时间，跨进程持久有效），
     * 而不是任何进程内存状态，这样才能保证"磁盘缓存"这个名字名副其实——
     * 即使 App 被杀掉重启，只要文件本身没过期，依然能命中，不需要重新请求网络。
     */
    private fun getFromFile(name: String): String? {
        val cssFile = getCacheFile(name)
        if (!cssFile.exists()) return null
        
        val age = System.currentTimeMillis() - cssFile.lastModified()
        if (age > FILE_CACHE_TTL_MS) return null
        
        return try {
            cssFile.readText().takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            // 文件可能在读取过程中被并发删除/损坏，读取失败按未命中处理，回退到网络请求
            e.printStackTrace()
            null
        }
    }
    
    /**
     * 将 CSS 内容写入磁盘文件，文件的写入时间由文件系统自动记录，
     * 后续 [getFromFile] 的过期判断依赖这个时间戳，此处不需要额外维护。
     */
    private fun writeToFile(name: String, css: String) {
        val cssFile = getCacheFile(name)
        try {
            cssFile.parentFile?.takeIf { !it.exists() }?.mkdirs()
            cssFile.writeText(css) // 直接覆盖写入，文件系统会自动更新 lastModified
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    private fun getCacheFile(name: String): File {
        return File(AppContextHolder.applicationContext.filesDirectory, "web/css/$name.css")
    }
    
    /**
     * 向网络请求指定主题的 CSS 文件，请求经由 [WebHttpClient]（内部装配了
     * [DeveloperHostInterceptor]），虚拟 host 会被自动重定向到真实的镜像地址。
     *
     * 使用 [okhttp3.Response.use] 确保无论成功、非 2xx 还是异常，响应体都会被正确关闭，
     * 避免连接泄漏。
     */
    private fun getFromNet(name: String): String? {
        return try {
            WebHttpClient.request(
                url = "$NET_BASE_URL$name.css",
                userAgent = Constant.BROWSER_UA,
            ).execute().use { response ->
                if (response.isSuccessful) response.body.string() else null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
