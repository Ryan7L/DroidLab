//package com.ryan.wanandroid.datasource.remote
//
//import com.crayon.ryan.net.ApiException
//import com.ryan.droidlab.core.receiver.LoginReceiver
//import com.ryan.wanandroid.datasource.remote.response.WanResponse
//import com.ryan.wanandroid.utils.UserUtils
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.flow.Flow
//import kotlinx.coroutines.flow.MutableStateFlow
//import kotlinx.coroutines.flow.channelFlow
//import kotlinx.coroutines.flow.flow
//import kotlinx.coroutines.flow.flowOn
//import kotlinx.coroutines.launch
//import kotlinx.coroutines.withContext
//import java.io.IOException
//
///** 服务端约定的未登录错误码 */
//const val CODE_NOT_LOGIN = -1001
//
//
//// ─────────────────────────────────────────────────────────────────────────────
//// 二态结果建模
//// ─────────────────────────────────────────────────────────────────────────────
//
///**
// * 网络请求结果的二态建模
// *
// * - [Success]：请求成功（code=0），data 可为 null（表示服务端明确返回空）
// * - [Failure]：请求失败（网络异常 / 业务异常 / 未登录）
// *
// * 空态处理：
// * 原 [Empty] 独立类型已合并进 [Success]，通过 data 是否为 null 区分：
// * ```
// * Success(data != null) → 有数据，使用 onData { } 处理
// * Success(data == null) → 空态，使用 onEmpty { } 处理
// * Failure(error)        → 失败，使用 onFailure { } 处理
// * ```
// *
// * 典型用法：
// * ```kotlin
// * requestFlow { api.getBooks() }
// *     .collect { result ->
// *         result
// *             .onSuccess { showLoaded() }           // 请求成功（含空态）时执行
// *             .onData { data -> render(data) }      // 有数据时执行
// *             .onEmpty { showEmptyView() }          // 空态时执行
// *             .onFailure { e -> showError(e) }      // 失败时执行
// *     }
// * ```
// */
//sealed class RequestResult<out T> {
//
//    /**
//     * 请求成功（code=0）
//     *
//     * @param data 服务端返回的数据，为 null 时表示空态（服务端明确返回空）
//     */
//    data class Success<T>(val data: T?) : RequestResult<T>()
//
//    /**
//     * 请求失败
//     *
//     * @param error 失败原因（网络异常 / 业务异常 / 未登录）
//     */
//    data class Failure(val error: Throwable) : RequestResult<Nothing>()
//
//    /**
//     * 请求成功时执行（无论 data 是否为 null）
//     *
//     * 适合在成功时统一做 UI 状态切换，再用 [onData] / [onEmpty] 分别处理有无数据的情况。
//     */
//    fun onSuccess(action: () -> Unit): RequestResult<T> {
//        if (this is Success) action()
//        return this
//    }
//
//    /**
//     * 请求成功且 data 不为 null 时执行
//     *
//     * 适合渲染列表、更新 UI 等需要实际数据的场景。
//     */
//    fun onData(action: (T) -> Unit): RequestResult<T> {
//        if (this is Success && data != null) action(data)
//        return this
//    }
//
//    /**
//     * 请求成功但 data 为 null 时执行（即空态）
//     *
//     * 适合展示空页面、空列表占位图等场景。
//     */
//    fun onEmpty(action: () -> Unit): RequestResult<T> {
//        if (this is Success && data == null) action()
//        return this
//    }
//
//    /**
//     * 请求失败时执行
//     *
//     * 适合展示错误提示、上报异常等场景。
//     */
//    fun onFailure(action: (Throwable) -> Unit): RequestResult<T> {
//        if (this is Failure) action(error)
//        return this
//    }
//
//    /**
//     * 将 [Success] 中的数据转换为另一种类型
//     *
//     * 仅在 [Success] 时执行 [transform]，[Failure] 直接透传。
//     * data 为 null（空态）时，transform 不执行，透传 Success(null)。
//     *
//     * 对应关系：
//     * ```
//     * Success(data != null) → transform(data) → Success(新数据)
//     * Success(data == null) → 透传，不执行 transform → Success(null)
//     * Failure(error)        → 透传，不执行 transform
//     * ```
//     *
//     * 使用示例：
//     * ```kotlin
//     * requestFlow { api.getBooks() }
//     *     .collect { result ->
//     *         result
//     *             .map { dtoList -> dtoList.map { it.toUiModel() } }
//     *             .onData { uiList -> adapter.submitList(uiList) }
//     *             .onEmpty { showEmptyView() }
//     *             .onFailure { e -> showError(e.message) }
//     *     }
//     * ```
//     */
//    inline fun <R> map(transform: (T) -> R): RequestResult<R> = when (this) {
//        is Success -> Success(data?.let { transform(it) })
//        is Failure -> this
//    }
//}
//
//
//// ─────────────────────────────────────────────────────────────────────────────
//// 内部工具函数
//// ─────────────────────────────────────────────────────────────────────────────
//
///**
// * 处理未登录：切换到主线程执行登出回调，再抛出异常中断当前流程
// *
// * @param onNotLogin 登出回调，默认执行本地登出 + 发送未登录广播
// */
//private suspend fun handleNotLogin(
//    onNotLogin: suspend () -> Unit = {
//        UserUtils.getInstance().logout()
//        LoginReceiver.sendNotLogin()
//    },
//) {
//    withContext(Dispatchers.Main) { onNotLogin() }
//    throw ApiException(CODE_NOT_LOGIN, "用户未登录")
//}
//
///**
// * 将任意 [Throwable] 统一转换为 [ApiException]
// *
// * ```
// * ApiException → 原样返回
// * IOException  → ApiException(-1,  "网络异常，请检查网络连接")
// * 其他异常     → ApiException(-2,  message ?: "未知错误")
// * ```
// */
//private fun Throwable.toApiException(): ApiException = when (this) {
//    is ApiException -> this
//    is IOException  -> ApiException(-1, "网络异常，请检查网络连接")
//    else            -> ApiException(-2, message ?: "未知错误")
//}
//
///**
// * 将服务端响应 [WanResponse] 转换为 [RequestResult]
// *
// * ```
// * code = 0          → Success(data)          data 可为 null，表示空态
// * code = CODE_NOT_LOGIN → 执行登出 + 广播    → Failure(ApiException)
// * 其他 code         → Failure(ApiException(code, msg))
// * ```
// */
//private suspend fun <T> WanResponse<T>.toRequestResult(
//    onNotLogin: suspend () -> Unit,
//): RequestResult<T> = when (code) {
//    0              -> RequestResult.Success(data)
//    CODE_NOT_LOGIN -> {
//        handleNotLogin(onNotLogin)
//        // handleNotLogin 内部会 throw，此行仅为满足编译器的类型推断
//        RequestResult.Failure(ApiException(CODE_NOT_LOGIN, "用户未登录"))
//    }
//    else           -> RequestResult.Failure(ApiException(code, msg))
//}
//
//
//// ─────────────────────────────────────────────────────────────────────────────
//// Loading 扩展
//// ─────────────────────────────────────────────────────────────────────────────
//
///**
// * 为任意 [Flow] 附加 Loading 状态控制
// *
// * 流程：
// * ```
// * collect 开始
// *     │
// *     ├─► [主线程] loadingState = true
// *     │
// *     ├─► 上游 Flow 正常执行并 emit 数据
// *     │
// *     └─► Flow 结束 / 异常 / 取消（finally 保证必然执行）
// *             │
// *             └─► [主线程] loadingState = false
// * ```
// *
// * ⚠️ [requestCacheFirst] 的 Flow 持续存活，不会自然结束，
// * 不适合直接使用此扩展，请参考 [requestCacheFirst] 的 Loading 示例手动控制。
// *
// * 使用示例：
// * ```kotlin
// * val loading = MutableStateFlow(false)
// *
// * fun loadData() {
// *     viewModelScope.launch {
// *         requestFlow { api.getData() }
// *             .withLoading(loading)
// *             .collect { result ->
// *                 result
// *                     .onData { render(it) }
// *                     .onEmpty { showEmpty() }
// *                     .onFailure { showError(it) }
// *             }
// *     }
// * }
// * ```
// *
// * @param loadingState ViewModel 中持有的 MutableStateFlow<Boolean>
// */
//fun <T> Flow<T>.withLoading(loadingState: MutableStateFlow<Boolean>): Flow<T> = flow {
//    withContext(Dispatchers.Main) { loadingState.value = true }
//    try {
//        collect { emit(it) }
//    } finally {
//        withContext(Dispatchers.Main) { loadingState.value = false }
//    }
//}.flowOn(Dispatchers.IO)
//
//
//// ─────────────────────────────────────────────────────────────────────────────
//// 核心请求策略
//// ─────────────────────────────────────────────────────────────────────────────
//
///**
// * 单次网络请求，无缓存
// *
// * 适用场景：不需要本地缓存的操作，如登录、提交表单、点赞等。
// *
// * 流程：
// * ```
// * 发起请求 apiCall()
// *     │
// *     ├─► 成功 (code=0)
// *     │       ├─► data 非空 → emit Success(data)
// *     │       └─► data 为空 → emit Success(null)   ← 空态
// *     │
// *     ├─► 未登录 (code=-1001)
// *     │       └─► [主线程] 执行登出 + 广播 → emit Failure(ApiException)
// *     │
// *     ├─► 业务错误 (其他 code)
// *     │       └─► emit Failure(ApiException(code, msg))
// *     │
// *     └─► 异常
// *             ├─► IOException → emit Failure(ApiException(-1, "网络异常"))
// *             └─► 其他异常   → emit Failure(ApiException(-2, "未知错误"))
// * ```
// *
// * 使用示例：
// * ```kotlin
// * requestFlow { api.login(name, pwd) }
// *     .withLoading(loading)
// *     .collect { result ->
// *         result
// *             .onData { user -> navigateToHome(user) }
// *             .onEmpty { showEmptyView() }
// *             .onFailure { e -> showError(e.message) }
// *     }
// * ```
// */
//fun <T> requestFlow(
//    onNotLogin: suspend () -> Unit = {
//        UserUtils.getInstance().logout(); LoginReceiver.sendNotLogin()
//    },
//    apiCall: suspend () -> WanResponse<T>,
//): Flow<RequestResult<T>> = flow {
//    try {
//        emit(apiCall().toRequestResult(onNotLogin))
//    } catch (e: Exception) {
//        emit(RequestResult.Failure(e.toApiException()))
//    }
//}.flowOn(Dispatchers.IO)
//
//
///**
// * 缓存优先，同时发起网络请求，有更新时自动刷新（持续监听）
// *
// * 适用场景：需要快速展示内容且保持数据最新，如首页列表、书单等。
// *
// * 流程：
// * ```
// * ┌─────────────────────────────────────────────────────────┐
// * │ [并行]                                                   │
// * │                                                         │
// * │  DB 监听 job（持续存活）          网络请求                │
// * │       │                              │                  │
// * │       ├─► 非空缓存 → emit Success    发起 apiCall()      │
// * │       │   null/空列表 → 过滤，不 emit    │               │
// * │       │                    ┌─────────┴──────────┐       │
// * │       │                    │                    │       │
// * │       │               成功 (code=0)         失败/异常    │
// * │       │                    │                    │       │
// * │       │          data 非空 → saveToDb()    cancel job   │
// * │       │                    │             emit Failure   │
// * │       │        Room 写入触发 Flow 更新      (或登出)     │
// * │       ├─◄──── emit Success(最新数据)                    │
// * │       │  (Room 内部 diff，无变化不触发)                  │
// * │       │                    │                            │
// * │       │         data 为空 → emit Success(null)  ← 空态  │
// * └───────┴────────────────────┴────────────────────────────┘
// * ```
// *
// * ⚠️ 此 Flow 持续存活，不会自然结束，[withLoading] 的 finally 不会触发。
// * Loading 需在首次数据到达后手动关闭：
// * ```kotlin
// * val loading = MutableStateFlow(false)
// *
// * fun loadHome() {
// *     viewModelScope.launch {
// *         loading.value = true
// *         var isFirst = true
// *         requestCacheFirst(dbFlow, apiCall, saveToDb)
// *             .collect { result ->
// *                 if (isFirst) { isFirst = false; loading.value = false }
// *                 result
// *                     .onData { render(it) }
// *                     .onEmpty { showEmpty() }
// *                     .onFailure { showError(it) }
// *             }
// *     }
// * }
// * ```
// */
//fun <Remote, Local> requestCacheFirst(
//    dbFlow: Flow<Local>,
//    apiCall: suspend () -> WanResponse<Remote>,
//    saveToDb: suspend (Remote) -> Unit,
//    onNotLogin: suspend () -> Unit = {
//        UserUtils.getInstance().logout(); LoginReceiver.sendNotLogin()
//    },
//): Flow<RequestResult<Local>> = channelFlow {
//    // 启动 DB 监听 job，持续将本地数据变更推送给下游
//    val dbJob = launch {
//        dbFlow.collect { data ->
//            // 空列表 / null 不向下游 emit，等待网络数据写入后触发更新
//            if (data is Collection<*> && data.isEmpty()) return@collect
//            if (data == null) return@collect
//            send(RequestResult.Success(data))
//        }
//    }
//
//    try {
//        val response = apiCall()
//        when (response.code) {
//            0 -> {
//                if (response.data != null) {
//                    saveToDb(response.data)
//                } else {
//                    dbJob.cancel()                    // ← 先停止 DB 监听
////                    send(RequestResult.Success(null)) // ← 再发送空态
//                }
//            }
//            CODE_NOT_LOGIN -> {
//                dbJob.cancel()
//                handleNotLogin(onNotLogin)
//            }
//            else -> {
//                dbJob.cancel()
//                send(RequestResult.Failure(ApiException(response.code, response.msg)))
//            }
//        }
//    } catch (e: Exception) {
//        dbJob.cancel()
//        send(RequestResult.Failure(e.toApiException()))
//    }
//}.flowOn(Dispatchers.IO)
//
//
///**
// * 有缓存直接返回，无缓存才发起网络请求（一次性读取）
// *
// * 适用场景：不常变化的数据，如导航列表、知识体系、分类树等。
// *
// * DAO 返回类型与"无缓存"判定规则：
// * ```
// * Entity?       → null       视为无缓存
// * List<Entity>  → 空列表 []  视为无缓存
// * Flow<Entity>  → ×          不适用，请使用 requestCacheFirst
// * ```
// *
// * 流程：
// * ```
// * dbQuery() 读取本地缓存
// *     │
// *     ├─► 有缓存（非 null 且非空集合）
// *     │       └─► emit Success(cached) → 结束，不请求网络
// *     │
// *     └─► 无缓存（null 或空集合）
// *             │
// *             └─► 发起 apiCall()
// *                     │
// *                     ├─► 成功 (code=0)
// *                     │       ├─► data 非空
// *                     │       │       ├─► saveToDb(data)  写入 Room
// *                     │       │       └─► emit Success(dbQuery())  ← 含 null 可能
// *                     │       └─► data 为空 → emit Success(null)  ← 空态
// *                     │
// *                     ├─► 未登录 (code=-1001)
// *                     │       └─► [主线程] 登出 + 广播 → emit Failure
// *                     │
// *                     ├─► 业务错误 (其他 code)
// *                     │       └─► emit Failure(ApiException(code, msg))
// *                     │
// *                     └─► 异常
// *                             ├─► IOException → emit Failure(ApiException(-1))
// *                             └─► 其他异常   → emit Failure(ApiException(-2))
// * ```
// *
// * 使用示例：
// * ```kotlin
// * requestCacheOrNet(dbQuery, apiCall, saveToDb)
// *     .withLoading(loading)
// *     .collect { result ->
// *         result
// *             .onData { render(it) }
// *             .onEmpty { showEmpty() }
// *             .onFailure { showError(it) }
// *     }
// * ```
// */
//fun <Remote, Local> requestCacheOrNet(
//    dbQuery: suspend () -> Local?,
//    apiCall: suspend () -> WanResponse<Remote>,
//    saveToDb: suspend (Remote) -> Unit,
//    onNotLogin: suspend () -> Unit = {
//        UserUtils.getInstance().logout(); LoginReceiver.sendNotLogin()
//    },
//): Flow<RequestResult<Local>> = flow {
//    val cached = dbQuery()
//
//    // 有缓存直接返回，跳过网络请求
//    if (cached != null && (cached !is Collection<*> || cached.isNotEmpty())) {
//        emit(RequestResult.Success(cached))
//        return@flow
//    }
//
//    try {
//        val response = apiCall()
//        when (response.code) {
//            0 -> {
//                if (response.data != null) {
//                    saveToDb(response.data)
//                    // 写入后重新读取，保证返回数据与 Room 实体一致
//                    // dbQuery() 理论上不为 null，若为 null 则以 Success(null) 表达空态
//                    emit(RequestResult.Success(dbQuery()))
//                } else {
//                    // 服务端明确返回空，直接发送空态
//                    emit(RequestResult.Success(null))
//                }
//            }
//            CODE_NOT_LOGIN -> handleNotLogin(onNotLogin)
//            else           -> emit(RequestResult.Failure(ApiException(response.code, response.msg)))
//        }
//    } catch (e: Exception) {
//        emit(RequestResult.Failure(e.toApiException()))
//    }
//}.flowOn(Dispatchers.IO)
//
//
///**
// * 强制走网络，结果写入 Room 后返回（忽略缓存）
// *
// * 适用场景：下拉刷新、强制更新等需要忽略缓存获取最新数据的场景。
// *
// * 流程：
// * ```
// * 发起 apiCall()（直接请求，不读缓存）
// *     │
// *     ├─► 成功 (code=0)
// *     │       ├─► data 非空
// *     │       │       ├─► saveToDb(data)   写入 Room
// *     │       │       └─► emit Success(dbQuery())   ← 读取最新写入
// *     │       └─► data 为空 → emit Success(null)    ← 空态
// *     │
// *     ├─► 未登录 (code=-1001)
// *     │       └─► [主线程] 登出 + 广播 → emit Failure
// *     │
// *     ├─► 业务错误 (其他 code)
// *     │       └─► emit Failure(ApiException(code, msg))
// *     │
// *     └─► 异常
// *             ├─► IOException → emit Failure(ApiException(-1, "网络异常"))
// *             └─► 其他异常   → emit Failure(ApiException(-2, "未知错误"))
// * ```
// *
// * 使用示例：
// * ```kotlin
// * requestOnlyNet(apiCall, saveToDb, dbQuery)
// *     .withLoading(loading)
// *     .collect { result ->
// *         result
// *             .onData { render(it) }
// *             .onEmpty { showEmpty() }
// *             .onFailure { showError(it) }
// *     }
// * ```
// */
//fun <Remote, Local> requestOnlyNet(
//    apiCall: suspend () -> WanResponse<Remote>,
//    saveToDb: suspend (Remote) -> Unit,
//    dbQuery: suspend () -> Local,
//    onNotLogin: suspend () -> Unit = {
//        UserUtils.getInstance().logout(); LoginReceiver.sendNotLogin()
//    },
//): Flow<RequestResult<Local>> = flow {
//    try {
//        val response = apiCall()
//        when (response.code) {
//            0 -> {
//                if (response.data != null) {
//                    saveToDb(response.data)
//                    // suspend 保证顺序执行，dbQuery 读到的是刚写入的最新数据
//                    emit(RequestResult.Success(dbQuery()))
//                } else {
//                    // 服务端明确返回空，直接发送空态
//                    emit(RequestResult.Success(null))
//                }
//            }
//            CODE_NOT_LOGIN -> handleNotLogin(onNotLogin)
//            else           -> emit(RequestResult.Failure(ApiException(response.code, response.msg)))
//        }
//    } catch (e: Exception) {
//        emit(RequestResult.Failure(e.toApiException()))
//    }
//}.flowOn(Dispatchers.IO)