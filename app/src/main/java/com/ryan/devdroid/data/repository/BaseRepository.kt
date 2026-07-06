package com.ryan.devdroid.data.repository

import com.ryan.devdroid.common.core.network.ApiException
import com.ryan.devdroid.data.remote.response.WanResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Repository 基类，统一封装网络请求的执行、异常收敛、业务码判断。
 *
 * 设计要点：
 * 1. 所有网络请求的"发起 + 解析 + 业务码判断 + 异常转换"逻辑只在 [executeNullable] 里写一份，
 *    [execute] 基于它派生，避免两个方法各自重复一遍 try-catch/线程切换的样板代码。
 * 2. 子类根据接口语义二选一：
 *    - data 为 null 是正常情况（提交/删除/打卡类接口）→ 用 [executeNullable]，返回 Result<T?>
 *    - data 为 null 视为异常（登录/详情/列表类接口）→ 用 [execute]，返回 Result<T>，
 *      调用方无需再做一次 null 判断
 */
abstract class BaseRepository {
    
    companion object {
        /** 后端约定的成功业务码，与 BaseResponse.code 对比 */
        private const val CODE_SUCCESS = 0
    }
    
    /**
     * 核心实现：执行一次网络请求，统一处理线程切换、业务码判断、异常收敛。
     * 允许 data 为空，直接透传 T?，不做额外判空——由调用方自行决定 null 是否需要处理。
     *
     * @param block 实际发起网络请求的挂起函数，通常是对 ApiService 某个接口的直接调用
     * @return 成功：Result.success(data)，data 可能为 null
     *         失败：Result.failure(异常)，异常来源分两类——
     *         业务失败（code != CODE_SUCCESS）包装成 [ApiException]；
     *         其他异常（网络超时、断网、解析失败等）原样透传
     */
    protected suspend fun <T> executeNullable(
        block: suspend () -> WanResponse<T>
    ): Result<T?> = withContext(Dispatchers.IO) {
        // 统一切到 IO 线程执行，避免请求前后的解析/判断逻辑意外跑在调用方所在线程（比如主线程）
        try {
            val response = block()
            if (response.code == CODE_SUCCESS) {
                Result.success(response.data)
            } else {
                // 业务码非成功，转换成统一的 ApiException，携带后端返回的错误码和错误信息
                Result.failure(ApiException(response.code, response.message))
            }
        } catch (e: CancellationException) {
            // 协程取消异常必须重新抛出，不能被下面的 catch (e: Exception) 吞掉，
            // 否则会破坏结构化并发：父协程（如 viewModelScope）取消时，
            // 子任务如果把取消异常当成普通失败包装进 Result，会导致协程树的取消状态不一致。
            throw e
        } catch (e: Exception) {
            // 网络层异常（IOException 超时/断网）、解析异常等，统一收敛进 Result.failure，
            // 调用方不需要自己写 try-catch。
            Result.failure(e)
        }
    }
    
    /**
     * 要求 data 非空的请求执行方法，基于 [executeNullable] 派生。
     * 如果请求成功但 data 为 null，视为后端违反了接口约定，转换成失败结果，
     * 而不是让调用方每次都要处理"成功了但是 null"这种理论上不该出现的分支。
     *
     * @return 成功：Result.success(非空 data)
     *         失败：Result.failure(异常)，包括原有的业务/网络异常，
     *         以及新增的"成功但 data 为空"这种异常情况
     */
    protected suspend fun <T> execute(
        block: suspend () -> WanResponse<T>
    ): Result<T> {
        // mapCatching：在 executeNullable 已经处理过的 Result 基础上，
        // 只对"成功但 data 为 null"这一种情况做二次转换，
        // 其余异常分支（业务失败、网络异常、取消异常已提前 throw）保持透传，不重复处理。
        return executeNullable(block).mapCatching { data ->
            data ?: throw ApiException(
                CODE_SUCCESS,
                "接口返回成功（code=$CODE_SUCCESS）但 data 为空，请检查后端返回或改用 executeNullable"
            )
        }
    }
}