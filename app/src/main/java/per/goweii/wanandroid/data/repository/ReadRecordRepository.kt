package per.goweii.wanandroid.data.repository

import kotlinx.coroutines.flow.Flow
import per.goweii.wanandroid.data.local.dao.ReadRecordDao
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.db.WanDb

/**
 * 阅读历史本地数据仓库（基于 Room suspend + Flow，替代旧 ReadRecordExecutor）。
 */
class ReadRecordRepository(
    private val daoProvider: () -> ReadRecordDao = { WanDb.db().readRecordDao() },
) {
    private val dao: ReadRecordDao get() = daoProvider()

    fun observeAll(): Flow<List<ReadRecordModel>> = dao.observeAll()

    fun observeByLink(link: String): Flow<ReadRecordModel?> = dao.observeByLink(link)

    suspend fun addOrUpdate(title: String, link: String, maxCount: Int = DEFAULT_MAX_COUNT) {
        val now = System.currentTimeMillis()
        val existing = dao.findByLink(link)
        if (existing == null) {
            dao.insert(ReadRecordModel(link, title, now, now, 0))
            if (maxCount > 0) {
                dao.deleteIfMaxCount(maxCount)
            }
        } else {
            dao.updateLastTime(link, now)
            if (title.isNotBlank() && title != existing.title) {
                dao.updateTitle(link, title)
            }
        }
    }

    suspend fun updateTitle(link: String, title: String) {
        dao.updateTitle(link, title)
    }

    suspend fun updatePercent(link: String, percent: Int) {
        dao.updatePercent(link, percent, System.currentTimeMillis())
    }

    suspend fun remove(link: String) {
        dao.delete(link)
    }

    suspend fun removeAll() {
        dao.deleteAll()
    }

    suspend fun getPage(offset: Int, count: Int): List<ReadRecordModel> =
        dao.findAll(offset, count)

    suspend fun findByLink(link: String): ReadRecordModel? =
        dao.findByLink(link)

    companion object {
        const val DEFAULT_MAX_COUNT = 1000
    }
}
