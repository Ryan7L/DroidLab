package com.crayon.droidlab.common.core.network

/**
 * API 服务基础接口
 *
 * 所有 Retrofit 接口定义类均需实现此接口，
 * 以便 [RetrofitClient.getService] 的泛型约束能够在编译期保证类型安全。
 *
 * 用法示例：
 * ```kotlin
 * interface UserApiService : ApiService {
 *     @GET("user/info")
 *     suspend fun getUserInfo(): UserInfo
 * }
 * ```
 */
interface ApiService