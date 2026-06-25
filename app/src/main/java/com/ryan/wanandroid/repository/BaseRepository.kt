package com.ryan.wanandroid.repository

import com.ryan.devdroid.core.net.ApiException
import com.ryan.wanandroid.common.base.mvvm.vm.AuthException
import com.ryan.devdroid.data.datasource.remote.response.WanResponse

/**
 * Repository 基类，统一封装 [WanResponse] 的解包与异常转换。
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 异常体系
 * ─────────────────────────────────────────────────────────────────────
 *
 * | code     | 抛出异常             | 处理层           |
 * |----------|----------------------|------------------|
 * | -1001    | [NeedLoginException] | BaseViewModel    |（统一跳转登录）
 * | 其他非 0 | [BusinessException]  | ViewModel / UI   |（按需展示错误）
 * | HTTP异常 | IOException 等       | ViewModel / UI   |（网络错误提示）
 *
 * ─────────────────────────────────────────────────────────────────────
 * ★ 返回值约定
 * ─────────────────────────────────────────────────────────────────────
 *
 * 返回 `T?`，与 [UiState.Success.data] / [UiEvent.Success.data] 的可空设计对齐：
 * - data 有值 → 返回 T
 * - data 为 null → 返回 null，UI 侧 onEmpty 接收
 */
abstract class BaseRepository {
    
    /**
     * 执行网络请求并解包 [WanResponse]，无 DTO → Model 转换。
     *
     * 用法：
     * ```kotlin
     * suspend fun isFollowing(userId: Int): Boolean? = safeCall {
     *     api.isFollowing(userId)
     * }
     * ```
     */
    protected suspend fun <T> safeCall(
        block: suspend () -> WanResponse<T>,
    ): T? = block().unwrap()
    
    /**
     * 执行网络请求并解包 [WanResponse]，同时将 Dto 转换为 Model。
     *
     * 用法：
     * ```kotlin
     * suspend fun getAppVersionInfo(): AppVersionModel? = safeCall(
     *     block     = { api.getAppVersionInfo() },
     *     transform = AppUpdateDto::toModel,
     * )
     * ```
     */
    protected suspend fun <Dto, Model> safeCall(
        block: suspend () -> WanResponse<Dto>,
        transform: (Dto) -> Model,
    ): Model? = block().unwrap()?.let(transform)
    
    /**
     * 执行网络请求并解包 [WanResponse]，支持列表 Dto → Model 批量转换。
     *
     * 用法：
     * ```kotlin
     * suspend fun getArticleList(): List<ArticleModel>? = safeCallList(
     *     block     = { api.getArticleList() },
     *     transform = ArticleDto::toModel,
     * )
     * ```
     */
    protected suspend fun <Dto, Model> safeCallList(
        block: suspend () -> WanResponse<List<Dto>>,
        transform: (Dto) -> Model,
    ): List<Model>? = block().unwrap()?.map(transform)
    
    // ──────────────────────────────────────────────────────────────────
    
    /**
     * 解包 [WanResponse]，按 code 决定返回数据或抛出对应异常。
     */
    private fun <T> WanResponse<T>.unwrap(): T? = when (code) {
        SUCCESS_CODE   -> data
        NEED_LOGIN_CODE -> throw AuthException()
        else           -> throw ApiException( code,  msg)
    }
    
    companion object {
        private const val SUCCESS_CODE    = 0
        private const val NEED_LOGIN_CODE = -1001
    }
}