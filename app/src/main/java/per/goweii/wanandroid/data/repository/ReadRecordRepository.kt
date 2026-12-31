package per.goweii.wanandroid.data.repository

import kotlinx.coroutines.flow.Flow
import per.goweii.wanandroid.data.local.dao.ReadRecordDao
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.db.WanDb

/**
 * 阅读历史本地数据仓库（基于 Room suspend + Flow，替代旧 ReadRecordExecutor）。
 */
class ReadRecordRepository(
    private val clockMs: () -> Long,
    private val daoProvider: () -> ReadRecordDao,
) {
    constructor(
        daoProvider: () -> ReadRecordDao = { WanDb.db().readRecordDao() },
    ) : this(
        clockMs = { System.currentTimeMillis() },
        daoProvider = daoProvider,
    )
    
    private val dao: ReadRecordDao get() = daoProvider()
    
    fun observeAll(): Flow<List<ReadRecordModel>> = dao.observeAll()
    
    fun observeByLink(link: String): Flow<ReadRecordModel?> = dao.observeByLink(link)
    
    suspend fun addOrUpdate(title: String, link: String, maxCount: Int = DEFAULT_MAX_COUNT) {
        dao.upsertRecord(
            link = link,
            title = title,
            now = clockMs(),
            maxCount = maxCount,
        )
    }
    
    suspend fun updateTitle(link: String, title: String) {
        dao.updateTitle(link, title)
    }
    
    suspend fun updatePercent(link: String, percent: Int) {
        dao.updatePercent(link, percent, clockMs())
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
