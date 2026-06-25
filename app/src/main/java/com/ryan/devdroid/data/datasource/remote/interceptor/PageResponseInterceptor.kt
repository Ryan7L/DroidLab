package com.ryan.devdroid.data.datasource.remote.interceptor

import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject

/**
 * 用于处理WanAndroid 接口 请求page 与返回的page不一致的情况，当性能影响大，暂时只作为一个方案，不使用
 *
 */
class PageResponseInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        
        if (request.url.host != "wanandroid.com") {
            return chain.proceed(request)
        }
        if (request.url.queryParameter("page") == null) {
            return chain.proceed(request)
        }
        
        val response = chain.proceed(request)
        val contentType = response.body?.contentType()
        val bodyString = response.body?.string() ?: return response
        
        return try {
            val root = JSONObject(bodyString)
            
            if (root.optInt("errorCode", -1) != 0) {
                return response.newBuilder().body(bodyString.toResponseBody(contentType)).build()
            }
            
            root.optJSONObject("data")?.let { data ->
                if (data.has("curPage")) {
                    data.put("curPage", data.getInt("curPage") - 1)
                }
            }
            
            response.newBuilder().body(root.toString().toResponseBody(contentType)).build()
        } catch (e: Exception) {
            response
        }
    }
}