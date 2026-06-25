package com.ryan.wanandroid.repository

import com.ryan.devdroid.data.datasource.local.room.DroidLabDb
import com.ryan.devdroid.data.datasource.local.room.dao.BookmarkDao
import com.ryan.devdroid.model.entity.BookmarkEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * 书签数据仓库（Repository）
 *
 * 作为 ViewModel 与 DAO 之间的中间层，负责：
 * 1. 将数据库操作切换到 IO 线程（[Dispatchers.IO]），避免阻塞主线程
 * 2. 统一封装业务逻辑（如构造实体、异常处理），DAO 只负责纯粹的 SQL 操作
 * 3. 通过 [Result] 包装返回值，让调用方以统一方式处理成功/失败
 * 4. 提供 [Flow] 接口实现数据库变化的实时响应
 *
 * 使用示例（在 ViewModel 中）：
 * ```kotlin
 * private val bookmarkRepository = BookmarkRepository()
 *
 * // 一次性查询
 * viewModelScope.launch {
 *     bookmarkRepository.addBookmark(link, title)
 *         .onSuccess { bookmark -> /* 更新 UI */ }
 *         .onFailure { e -> /* 显示错误 */ }
 * }
 *
 * // 实时监听（Flow）
 * val bookmarks = bookmarkRepository.observeAll(offset = 0, count = 20)
 *     .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
 * ```
 *
 * @param dao 书签 DAO，默认从全局数据库单例获取，支持测试时注入 Mock DAO
 */
class BookmarkRepo(
    private val dao: BookmarkDao = DroidLabDb.instance.bookmarkDao()
) {

    // ─────────────────────────── 写操作 ───────────────────────────

    /**
     * 添加书签。
     *
     * 若该链接已存在（主键冲突），则根据 DAO 的 [OnConflictStrategy.REPLACE] 策略覆盖旧记录，
     * 相当于刷新收藏时间。
     *
     * @param link  文章链接
     * @param title 文章标题
     * @return [Result.success] 携带新增的 [BookmarkEntity]；数据库异常时返回 [Result.failure]
     */
    suspend fun addBookmark(link: String, title: String): Result<BookmarkEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bookmark = BookmarkEntity(
                    link = link, title = title, time = System.currentTimeMillis()
                )
                dao.insert(bookmark)
                bookmark
            }
        }

    /**
     * 根据链接删除书签（取消收藏）。
     *
     * @param link 要删除的文章链接
     * @return [Result.success] 表示删除成功；数据库异常时返回 [Result.failure]
     */
    suspend fun removeBookmark(link: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { dao.delete(link) }
    }

    /**
     * 清空所有书签。
     *
     * @return [Result.success] 表示清空成功；数据库异常时返回 [Result.failure]
     */
    suspend fun removeAllBookmarks(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { dao.deleteAll() }
    }

    // ─────────────────────────── 一次性查询 ───────────────────────────

    /**
     * 分页查询书签列表，按收藏时间倒序排列（一次性查询）。
     *
     * @param offset 分页偏移量（从第几条开始，首页传 0）
     * @param count  每页数量
     * @return [Result.success] 携带书签列表；数据库异常时返回 [Result.failure]
     */
    suspend fun getPagedBookmarks(offset: Int, count: Int): Result<List<BookmarkEntity>> =
        withContext(Dispatchers.IO) {
            runCatching { dao.findPaged(offset, count) }
        }

    /**
     * 查询最近收藏的 [count] 条书签（一次性查询）。
     *
     * @param count 查询数量上限
     * @return [Result.success] 携带书签列表；数据库异常时返回 [Result.failure]
     */
    suspend fun getRecentBookmarks(count: Int): Result<List<BookmarkEntity>> =
        withContext(Dispatchers.IO) {
            runCatching { dao.findRecent(count) }
        }

    /**
     * 查询指定链接是否已收藏（一次性查询）。
     *
     * @param link 文章链接
     * @return [Result.success] 携带 true（已收藏）或 false（未收藏）；异常时返回 [Result.failure]
     */
    suspend fun isBookmarked(link: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching { dao.findByLink(link).isNotEmpty() }
    }

    suspend fun getBookmarkByLink(link: String): Result<BookmarkEntity?> =
        withContext(Dispatchers.IO) {
            runCatching { dao.findByLink(link).firstOrNull() }
        }

    // ─────────────────────────── Flow 实时监听 ───────────────────────────

    /**
     * 以 [Flow] 形式实时监听书签列表，数据库变化时自动推送最新数据。
     * 适合在 ViewModel 中通过 [stateIn] 转换为 StateFlow 供 UI 观察。
     *
     * 已配置 [flowOn(Dispatchers.IO)] 确保数据库查询在 IO 线程执行，
     * 并通过 [catch] 捕获异常，发射空列表作为降级处理。
     *
     * @param offset 分页偏移量
     * @param count  每页数量
     */
    fun observePagedBookmarks(offset: Int, count: Int): Flow<List<BookmarkEntity>> =
        dao.observePaged(offset, count).catch { emit(emptyList()) }.flowOn(Dispatchers.IO)

    /**
     * 以 [Flow] 形式实时监听最近收藏的 [count] 条书签。
     *
     * @param count 查询数量上限
     */
    fun observeRecentBookmarks(count: Int): Flow<List<BookmarkEntity>> =
        dao.observeRecent(count).catch { emit(emptyList()) }.flowOn(Dispatchers.IO)

    /**
     * 以 [Flow] 形式实时监听指定链接的收藏状态。
     * 可用于实时更新收藏按钮的选中/取消选中状态。
     *
     * @param link 文章链接
     * @return 发射 true（已收藏）或 false（未收藏）的 Flow
     */
    fun observeIsBookmarked(link: String): Flow<Boolean> =
        dao.observeByLink(link).catch { emit(emptyList()) }.map { it.isNotEmpty() }
            .flowOn(Dispatchers.IO)
}