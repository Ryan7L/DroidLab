package com.ryan.devdroid.common.core.web.interceptor

import android.net.Uri
import android.webkit.WebResourceResponse
import com.ryan.devdroid.common.core.web.interceptor.WebHttpClient.stringRespBody
import okhttp3.Call
import java.util.concurrent.CopyOnWriteArrayList

/**
 * [WebUrlInterceptor] 的公共基类，负责两件与具体拦截逻辑无关的事：
 * 1. 统一管理拦截器发出的所有网络请求，使得页面销毁/切换时可以通过 [cancel] 统一取消；
 * 2. 统一捕获 [doIntercept] 抛出的任何异常，防止某个拦截器实现的意外 bug
 *    （正则解析失败、空指针等）一路抛穿 [android.webkit.WebViewClient.shouldInterceptRequest]，
 *    影响该资源加载甚至拖垮所在线程。
 *
 * 子类不应再直接 override [intercept]（已声明为 final），而是实现 [doIntercept]，
 * 真正的拦截逻辑写在这里即可，无需自己关心异常兜底。
 */
abstract class BaseWebUrlInterceptor : WebUrlInterceptor {
    private val callList = CopyOnWriteArrayList<Call>()
    
    /**
     * 子类在此实现具体的拦截逻辑，语义与 [WebUrlInterceptor.intercept] 完全一致，
     * 唯一区别是不需要自己处理异常兜底——抛出的任何异常都会被 [intercept] 捕获并转为
     * 返回 null（即"本拦截器不处理，交还给 WebView 自己处理"），不会影响页面其余资源的加载。
     */
    protected abstract fun doIntercept(
        pageUri: Uri,
        uri: Uri,
        userAgent: String?,
        reqHeaders: Map<String, String>?,
        reqMethod: String?
    ): WebResourceResponse?
    
    final override fun intercept(
        pageUri: Uri,
        uri: Uri,
        userAgent: String?,
        reqHeaders: Map<String, String>?,
        reqMethod: String?
    ): WebResourceResponse? {
        return try {
            doIntercept(pageUri, uri, userAgent, reqHeaders, reqMethod)
        } catch (e: Exception) {
            // 任何拦截器实现内部的意外异常，都不应该影响该资源本身的正常加载——
            // 兜底返回 null，相当于放弃拦截，交还给 WebView 走它自己的网络加载流程。
            e.printStackTrace()
            null
        }
    }
    
    /**
     * 同步执行请求并返回响应体，同时将请求登记到 [callList] 以便 [cancel] 能追踪到它。
     *
     * 用 try/finally 确保无论 [stringRespBody] 正常返回还是抛出异常，
     * 这个 Call 都会被从列表中移除——否则一次异常会导致该 Call 永久滞留在列表里，
     * 后续 [cancel] 会对一个早已结束的请求做无意义的 cancel() 调用。
     */
    fun Call.resp(): String? {
        callList.add(this)
        return try {
            stringRespBody()
        } finally {
            callList.remove(this)
        }
    }
    
    /**
     * 取消所有正在进行中的请求，通常在页面销毁/离开时调用，避免请求持有的资源
     * （连接、回调持有的 Context 等）继续存活。
     */
    override fun cancel() {
        callList.forEach { it.cancel() }
        callList.clear()
    }
}