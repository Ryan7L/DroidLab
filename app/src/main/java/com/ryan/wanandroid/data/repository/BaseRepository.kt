package com.ryan.wanandroid.data.repository

import com.ryan.wanandroid.common.core.network.ApiException
import com.ryan.wanandroid.data.remote.response.WanResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Repository 基类，统一封装网络请求和本地数据库操作的执行、异常收敛。
 *
 * 设计要点：
 * 1. 网络部分：见 [executeNullable]/[execute]，围绕 WanResponse 的业务码做判断。
 * 2. 本地数据库（Room）部分：见 [executeLocal]/[executeLocalFlow]。
 *    Room 没有"业务码"这个概念——DAO 方法要么正常返回，要么抛异常，
 *    所以本地数据不复用网络那套 code 判断逻辑，只做统一的线程切换和异常收敛。
 * 3. 子类根据接口语义选择合适的方法，网络/本地各自独立，不强行合并成一套 API，
 *    因为强行合并会导致方法签名要兼容"有 code" vs "没有 code"两种情况，
 *    反而让调用方需要理解更多没有实际意义的参数。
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
    
    // ------------------------- 本地数据库（Room）部分 -------------------------
    
    /**
     * 执行一次一次性的 Room 操作（增/删/改，或单次查询），
     * 统一切到 IO 线程、统一把异常收敛进 Result，不做业务码判断
     * （Room 没有这个概念——SQL 执行失败会直接抛异常，成功就是成功）。
     *
     * 适用场景：insert/update/delete，或者用 suspend fun 声明的单次查询
     * （比如"查一条记录""查是否存在"这种一次性取值，而不是持续观察变化）。
     *
     * @param block 实际的 DAO 调用，比如 `dao.insert(entity)` 或 `dao.getById(id)`
     * @return 成功：Result.success(结果)；失败：Result.failure(异常)
     *         （常见异常比如 SQLiteConstraintException 违反唯一约束等）
     */
    protected suspend fun <T> executeLocal(
        block: suspend () -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            // 与网络部分同理：取消异常必须重新抛出，不能被吞进 Result.failure，
            // 否则破坏结构化并发的取消传播
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    /**
     * 要求本地查询结果非空的执行方法，基于 [executeLocal] 派生。
     *
     * 与 [executeLocal] 的差异：[executeLocal] 允许 data 为 null 且视为正常结果
     * （比如"按 id 查一条不存在的记录"本身就是合理的业务场景）；
     * 而这里显式要求结果必须存在——适用于"理论上一定能查到，查不到就说明数据出了问题"
     * 的场景（比如按刚插入生成的自增主键回查、或者外键约束保证了对应记录一定存在）。
     *
     * 不要滥用这个方法：如果调用方本身无法确定结果是否存在（比如根据用户输入的
     * 任意条件查询），应该用 [executeLocal] 保留 T? 语义，让调用方自己处理
     * "查不到"这个正常分支，而不是在这里把它错误地转换成异常。
     *
     * @param block 实际的 DAO 调用，返回值允许为 null（比如查询类方法的正常签名）
     * @return 成功：Result.success(非空结果)
     *         失败：Result.failure(异常)，包括原有的数据库异常，
     *         以及新增的"查询结果为空，但调用方要求必须存在"这种异常情况
     */
    protected suspend fun <T> executeLocalNonNull(
        block: suspend () -> T?
    ): Result<T> {
        return executeLocal(block).mapCatching { data ->
            data ?: throw NoSuchElementException("本地查询结果为空，但调用方要求结果必须存在")
        }
    }
    
    /**
     * 包装一个持续观察数据变化的 Room Flow（比如 @Query 返回 Flow<List<T>> 的 DAO 方法）。
     *
     * 为什么不用 Result 包装：Result 是"一次性"的结果类型，
     * 而 Flow 本身会随数据库变化持续发出新值，这种"细水长流"的语义
     * 用一次性的 Result<T> 包装每一次发射，对调用方（通常是 ViewModel 里的
     * StateFlow/collectIn）没有实际帮助，反而增加一层不必要的拆包动作。
     * 所以这里只做"指定 IO 调度器 + 捕获上游异常转换成空数据"处理，
     * 让 Flow 本身的响应式语义保持不变，调用方直接 collect 就能拿到最新数据。
     *
     * @param fallback 上游 Flow 出现异常时的兜底值（比如空列表），
     *                 避免异常导致整个 Flow 直接终止、UI 侧的 collect 也跟着停止工作
     */
    protected fun <T> executeLocalFlow(
        fallback: T,
        block: () -> Flow<T>
    ): Flow<T> = block()
        .catch { e ->
            // 数据库读取本身很少抛异常（除非磁盘损坏等极端情况），
            // 这里捕获是为了防止意外异常导致整条 Flow 终止，
            // 打印/上报异常的逻辑可以按需要在这里补充
            emit(fallback)
        }
        .flowOn(Dispatchers.IO)
}