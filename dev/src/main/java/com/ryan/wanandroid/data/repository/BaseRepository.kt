package com.ryan.wanandroid.data.repository

import com.ryan.wanandroid.core.network.ApiException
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