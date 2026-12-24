package per.goweii.wanandroid.data.repository

import kotlinx.coroutines.flow.Flow
import per.goweii.wanandroid.data.local.dao.ReadLaterDao
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.db.WanDb

/**
 * 稍后阅读本地数据仓库（基于 Room suspend + Flow，替代旧 ReadLaterExecutor）。
 */
class ReadLaterRepository(
    private val daoProvider: () -> ReadLaterDao = { WanDb.db().readLaterDao() },
) {
    private val dao: ReadLaterDao get() = daoProvider()

    fun observeAll(): Flow<List<ReadLaterModel>> = dao.observeAll()

    fun observeLately(count: Int): Flow<List<ReadLaterModel>> = dao.observeLately(count)

    fun observeExists(link: String): Flow<Boolean> = dao.observeExists(link)

    suspend fun add(title: String, link: String) {
        dao.insert(ReadLaterModel(link, title, System.currentTimeMillis()))
    }

    suspend fun remove(link: String) {
        dao.delete(link)
    }

    suspend fun removeAll() {
        dao.deleteAll()
    }

    suspend fun getPage(offset: Int, count: Int): List<ReadLaterModel> =
        dao.findAll(offset, count)

    suspend fun getLately(count: Int): List<ReadLaterModel> =
        dao.findLately(count)

    suspend fun exists(link: String): Boolean =
        dao.findByLink(link).isNotEmpty()
}
