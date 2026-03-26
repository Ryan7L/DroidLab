package com.ryan.wanandroid.datasource.remote

import com.crayon.ryan.net.ApiException
import com.ryan.droidlab.core.receiver.LoginReceiver
import com.ryan.wanandroid.datasource.remote.response.WanResponse
import com.ryan.wanandroid.utils.UserUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** 服务端约定的未登录错误码 */
const val CODE_NOT_LOGIN = -1001

// ─────────────────────────────────────────────────────────────────────────────
// 三态结果建模
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 网络请求结果的三态建模
 *
 * - [Success]：code=0 且 data 非空
 * - [Empty]  ：code=0 但 data 为 null（服务端明确返回空）
 * - [Failure]：请求失败（网络异常 / 业务异常 / 未登录）
 */
sealed class RequestResult<out T> {

    data class Success<T>(val data: T) : RequestResult<T>()
    data class Failure(val error: Throwable) : RequestResult<Nothing>()
    object Empty : RequestResult<Nothing>()

    fun onSuccess(action: (T) -> Unit): RequestResult<T> {
        if (this is Success) action(data)
        return this
    }

    fun onFailure(action: (Throwable) -> Unit): RequestResult<T> {
        if (this is Failure) action(error)
        return this
    }

    fun onEmpty(action: () -> Unit): RequestResult<T> {
        if (this is Empty) action()
        return this
    }
    /**
     * 将 [Success] 中的数据转换为另一种类型
     *
     * 仅在 [Success] 时执行 [transform]，[Failure] 和 [Empty] 直接透传，不做任何处理。
     *
     * 对应关系：
     * ```
     * Success(data)  → transform(data) → Success(新数据)
     * Failure(error) → 直接透传，不执行 transform
     * Empty          → 直接透传，不执行 transform
     * ```
     *
     * 使用示例：
     * ```kotlin
     * requestFlow { api.getBooks() }
     *     .collect { result ->
     *         result
     *             .map { dtoList -> dtoList.map { it.toUiModel() } }  // DTO → UiModel
     *             .onSuccess { uiList -> adapter.submitList(uiList) }
     *             .onFailure { e -> showError(e.message) }
     *             .onEmpty { showEmptyView() }
     *     }
     * ```
     */
    inline fun <R> map(transform: (T) -> R): RequestResult<R> = when (this) {
        is Success -> Success(transform(data))
        is Failure -> this   // Failure 是 RequestResult<Nothing>，可直接赋值给任意 RequestResult<R>
        is Empty   -> this   // Empty   是 RequestResult<Nothing>，同上
    }
}

@Deprecated("请使用 onEmpty", ReplaceWith("onEmpty(action)"))
fun <T> RequestResult<T>.onNull(action: () -> Unit) = onEmpty(action)


// ─────────────────────────────────────────────────────────────────────────────
// 内部工具函数
// ─────────────────────────────────────────────────────────────────────────────

private suspend fun handleNotLogin(
    onNotLogin: suspend () -> Unit = {
        UserUtils.getInstance().logout()
        LoginReceiver.sendNotLogin()
    },
) {
    withContext(Dispatchers.Main) { onNotLogin() }
    throw ApiException(CODE_NOT_LOGIN, "用户未登录")
}

private fun Throwable.toApiException(): ApiException = when (this) {
    is ApiException -> this
    is IOException  -> ApiException(-1, "网络异常，请检查网络连接")
    else            -> ApiException(-2, message ?: "未知错误")
}

private suspend fun <T> WanResponse<T>.toRequestResult(
    onNotLogin: suspend () -> Unit,
): RequestResult<T> = when (code) {
    0              -> if (data != null) RequestResult.Success(data) else RequestResult.Empty
    CODE_NOT_LOGIN -> {
        handleNotLogin(onNotLogin)
        RequestResult.Failure(ApiException(CODE_NOT_LOGIN, "用户未登录"))
    }
    else           -> RequestResult.Failure(ApiException(code, msg))
}


// ─────────────────────────────────────────────────────────────────────────────
// Loading 扩展
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 为任意 [Flow] 附加 Loading 状态控制
 *
 * 流程：
 * ```
 * collect 开始
 *     │
 *     ├─► [主线程] loadingState = true
 *     │
 *     ├─► 上游 Flow 正常执行并 emit 数据
 *     │
 *     └─► Flow 结束 / 异常 / 取消（finally 保证必然执行）
 *             │
 *             └─► [主线程] loadingState = false
 * ```
 *
 * 注意：[requestCacheFirst] 的 Flow 持续存活不会自然结束，
 * 应在首次 emit 后手动关闭 Loading，不适合直接使用此扩展。
 *
 * 使用示例：
 * ```kotlin
 * // ViewModel
 * val loading = MutableStateFlow(false)
 *
 * fun loadData() {
 *     viewModelScope.launch {
 *         requestFlow { api.getData() }
 *             .withLoading(loading)
 *             .collect { result -> ... }
 *     }
 * }
 * ```
 *
 * @param loadingState ViewModel 中持有的 MutableStateFlow<Boolean>
 */
fun <T> Flow<T>.withLoading(loadingState: MutableStateFlow<Boolean>): Flow<T> = flow {
    withContext(Dispatchers.Main) { loadingState.value = true }
    try {
        collect { emit(it) }
    } finally {
        withContext(Dispatchers.Main) { loadingState.value = false }
    }
}.flowOn(Dispatchers.IO)


// ─────────────────────────────────────────────────────────────────────────────
// 核心请求策略
// ─────────────────────────────────────────────────────────────────────────────

/**
 * 单次网络请求，无缓存
 *
 * 适用场景：不需要本地缓存的操作，如登录、提交表单等。
 *
 * 流程：
 * ```
 * 发起请求 apiCall()
 *     │
 *     ├─► 成功 (code=0)
 *     │       ├─► data 非空 → emit Success(data)
 *     │       └─► data 为空 → emit Empty
 *     │
 *     ├─► 未登录 (code=-1001)
 *     │       └─► [主线程] 执行登出 + 广播 → emit Failure(ApiException)
 *     │
 *     ├─► 业务错误 (其他 code)
 *     │       └─► emit Failure(ApiException(code, msg))
 *     │
 *     └─► 异常
 *             ├─► IOException  → emit Failure(ApiException(-1, "网络异常"))
 *             └─► 其他异常     → emit Failure(ApiException(-2, "未知错误"))
 * ```
 *
 * Loading 控制示例：
 * ```kotlin
 * requestFlow { api.login(name, pwd) }
 *     .withLoading(loading)
 *     .collect { result ->
 *         result.onSuccess { }
 *               .onFailure { }
 *               .onEmpty { }
 *     }
 * ```
 */
fun <T> requestFlow(
    onNotLogin: suspend () -> Unit = {
        UserUtils.getInstance().logout(); LoginReceiver.sendNotLogin()
    },
    apiCall: suspend () -> WanResponse<T>,
): Flow<RequestResult<T>> = flow {
    try {
        emit(apiCall().toRequestResult(onNotLogin))
    } catch (e: Exception) {
        emit(RequestResult.Failure(e.toApiException()))
    }
}.flowOn(Dispatchers.IO)


/**
 * 缓存优先，同时发起网络请求，有更新时自动刷新（持续监听）
 *
 * 适用场景：需要快速展示内容且保持数据最新，如首页列表、书单等。
 *
 * 流程：
 * ```
 * ┌─────────────────────────────────────────────────────────┐
 * │ [并行]                                                   │
 * │                                                         │
 * │  DB 监听 job（持续存活）          网络请求                │
 * │       │                              │                  │
 * │       ├─► 有缓存 → emit Success  发起 apiCall()          │
 * │       │                              │                  │
 * │       │                    ┌─────────┴──────────┐       │
 * │       │                    │                    │       │
 * │       │               成功 (code=0)         失败/异常    │
 * │       │                    │                    │       │
 * │       │            data 非空 → saveToDb()   cancel job  │
 * │       │                    │              emit Failure  │
 * │       │        Room 写入触发 Flow            (或登出)    │
 * │       ├─◄──── emit 最新数据                             │
 * │       │  (Room 内部 diff，无变化不触发)                  │
 * │       │                    │                            │
 * │       │            data 为空 → emit Empty               │
 * └───────┴────────────────────┴────────────────────────────┘
 * ```
 *
 * ⚠️ 此 Flow 持续存活，不会自然结束，[withLoading] 的 finally 不会触发。
 * Loading 需在首次数据到达后手动关闭：
 * ```kotlin
 * val loading = MutableStateFlow(false)
 *
 * fun loadHome() {
 *     viewModelScope.launch {
 *         loading.value = true
 *         var isFirst = true
 *         requestCacheFirst(dbFlow, apiCall, saveToDb)
 *             .collect { result ->
 *                 if (isFirst) { isFirst = false; loading.value = false }
 *                 // 处理 result...
 *             }
 *     }
 * }
 * ```
 */
fun <Remote, Local> requestCacheFirst(
    dbFlow: Flow<Local>,
    apiCall: suspend () -> WanResponse<Remote>,
    saveToDb: suspend (Remote) -> Unit,
    onNotLogin: suspend () -> Unit = {
        UserUtils.getInstance().logout(); LoginReceiver.sendNotLogin()
    },
): Flow<RequestResult<Local>> = channelFlow {
    val dbJob = launch {
        dbFlow.collect { data ->
            if (data is Collection<*> && data.isEmpty()) return@collect  // 空列表不发送
            if (data == null) return@collect                              // null 不发送
            send(RequestResult.Success(data))
        }
    }

    try {
        val response = apiCall()
        when (response.code) {
            0              -> response.data?.let { saveToDb(it) } ?: send(RequestResult.Empty)
            CODE_NOT_LOGIN -> { dbJob.cancel(); handleNotLogin(onNotLogin) }
            else           -> { dbJob.cancel(); send(RequestResult.Failure(ApiException(response.code, response.msg))) }
        }
    } catch (e: Exception) {
        dbJob.cancel()
        send(RequestResult.Failure(e.toApiException()))
    }
}.flowOn(Dispatchers.IO)


/**
 * 有缓存直接返回，无缓存才发起网络请求（一次性读取）
 *
 * 适用场景：不常变化的数据，如导航列表、知识体系、分类树等。
 *
 * DAO 返回类型与"无缓存"的判定规则：
 * ```
 * Entity?       → null       视为无缓存
 * List<Entity>  → 空列表 []  视为无缓存
 * Flow<Entity>  → ×          不适用，请使用 requestCacheFirst
 * ```
 *
 * 流程：
 * ```
 * dbQuery() 读取本地缓存
 *     │
 *     ├─► 有缓存（非 null 且非空集合）
 *     │       └─► emit Success(cached) → 结束，不请求网络
 *     │
 *     └─► 无缓存（null 或空集合）
 *             │
 *             └─► 发起 apiCall()
 *                     │
 *                     ├─► 成功 (code=0)
 *                     │       ├─► data 非空
 *                     │       │       ├─► saveToDb(data)  写入 Room
 *                     │       │       ├─► dbQuery()       再次读取
 *                     │       │       └─► emit Success(local) 或 Empty
 *                     │       └─► data 为空 → emit Empty
 *                     │
 *                     ├─► 未登录 (code=-1001)
 *                     │       └─► [主线程] 登出 + 广播 → emit Failure
 *                     │
 *                     ├─► 业务错误 (其他 code)
 *                     │       └─► emit Failure(ApiException(code, msg))
 *                     │
 *                     └─► 异常
 *                             ├─► IOException → emit Failure(ApiException(-1))
 *                             └─► 其他异常   → emit Failure(ApiException(-2))
 * ```
 *
 * Loading 控制示例：
 * ```kotlin
 * requestCacheOrNet(dbQuery, apiCall, saveToDb)
 *     .withLoading(loading)
 *     .collect { result -> ... }
 * ```
 */
fun <Remote, Local> requestCacheOrNet(
    dbQuery: suspend () -> Local?,
    apiCall: suspend () -> WanResponse<Remote>,
    saveToDb: suspend (Remote) -> Unit,
    onNotLogin: suspend () -> Unit = {
        UserUtils.getInstance().logout(); LoginReceiver.sendNotLogin()
    },
): Flow<RequestResult<Local>> = flow {
    val cached = dbQuery()

    if (cached != null && (cached !is Collection<*> || cached.isNotEmpty())) {
        emit(RequestResult.Success(cached))
        return@flow
    }

    try {
        val response = apiCall()
        when (response.code) {
            0 -> {
                if (response.data != null) {
                    saveToDb(response.data)
                    val local = dbQuery()
                    if (local != null) emit(RequestResult.Success(local))
                    else emit(RequestResult.Empty)
                } else {
                    emit(RequestResult.Empty)
                }
            }
            CODE_NOT_LOGIN -> handleNotLogin(onNotLogin)
            else           -> emit(RequestResult.Failure(ApiException(response.code, response.msg)))
        }
    } catch (e: Exception) {
        emit(RequestResult.Failure(e.toApiException()))
    }
}.flowOn(Dispatchers.IO)


/**
 * 强制走网络，结果写入 Room 后返回（忽略缓存）
 *
 * 适用场景：下拉刷新、强制更新等需要忽略缓存获取最新数据的场景。
 *
 * 流程：
 * ```
 * 发起 apiCall()（直接请求，不读缓存）
 *     │
 *     ├─► 成功 (code=0)
 *     │       ├─► data 非空
 *     │       │       ├─► saveToDb(data)   写入 Room
 *     │       │       ├─► dbQuery()        立即读取（suspend 保证顺序，读到最新写入）
 *     │       │       └─► emit Success(local)
 *     │       └─► data 为空 → emit Empty
 *     │
 *     ├─► 未登录 (code=-1001)
 *     │       └─► [主线程] 登出 + 广播 → emit Failure
 *     │
 *     ├─► 业务错误 (其他 code)
 *     │       └─► emit Failure(ApiException(code, msg))
 *     │
 *     └─► 异常
 *             ├─► IOException → emit Failure(ApiException(-1, "网络异常"))
 *             └─► 其他异常   → emit Failure(ApiException(-2, "未知错误"))
 * ```
 *
 * Loading 控制示例：
 * ```kotlin
 * requestOnlyNet(apiCall, saveToDb, dbQuery)
 *     .withLoading(loading)
 *     .collect { result -> ... }
 * ```
 */
fun <Remote, Local> requestOnlyNet(
    apiCall: suspend () -> WanResponse<Remote>,
    saveToDb: suspend (Remote) -> Unit,
    dbQuery: suspend () -> Local,
    onNotLogin: suspend () -> Unit = {
        UserUtils.getInstance().logout(); LoginReceiver.sendNotLogin()
    },
): Flow<RequestResult<Local>> = flow {
    try {
        val response = apiCall()
        when (response.code) {
            0 -> {
                if (response.data != null) {
                    saveToDb(response.data)
                    emit(RequestResult.Success(dbQuery()))
                } else {
                    emit(RequestResult.Empty)
                }
            }
            CODE_NOT_LOGIN -> handleNotLogin(onNotLogin)
            else           -> emit(RequestResult.Failure(ApiException(response.code, response.msg)))
        }
    } catch (e: Exception) {
        emit(RequestResult.Failure(e.toApiException()))
    }
}.flowOn(Dispatchers.IO)