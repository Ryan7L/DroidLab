package per.goweii.wanandroid.testing

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import per.goweii.wanandroid.data.local.dao.ReadLaterDao
import per.goweii.wanandroid.data.local.dao.ReadRecordDao
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.data.local.model.ReadRecordModel

/**
 * 共享内存版 [ReadRecordDao]（保留真实 Room DAO 的排序、进度只升不降与上限裁剪语义）。
 */
open class InMemoryReadRecordDao(
    val state: MutableStateFlow<List<ReadRecordModel>> = MutableStateFlow(emptyList()),
) : ReadRecordDao {
    constructor(initial: List<ReadRecordModel>) : this(MutableStateFlow(initial))

    override suspend fun insert(vararg mode: ReadRecordModel) {
        val current = state.value.associateBy { it.link }.toMutableMap()
        mode.forEach { current[it.link] = it }
        state.value = current.values.sortedByDescending { it.lastTime }
    }

    override suspend fun insertIgnore(mode: ReadRecordModel): Long {
        if (state.value.any { it.link == mode.link }) return -1L
        val next = (state.value + mode).sortedByDescending { it.lastTime }
        state.value = next
        return 1L
    }

    override suspend fun updateLastTime(link: String, lastTime: Long) {
        state.value = state.value.map {
            if (it.link == link) it.copy(lastTime = lastTime) else it
        }.sortedByDescending { it.lastTime }
    }

    override suspend fun updateTitle(link: String, title: String) {
        state.value = state.value.map {
            if (it.link == link) it.copy(title = title) else it
        }
    }

    override suspend fun updatePercent(link: String, percent: Int, lastTime: Long) {
        state.value = state.value.map {
            if (it.link == link && it.percent < percent) {
                it.copy(percent = percent, lastTime = lastTime)
            } else {
                it
            }
        }.sortedByDescending { it.lastTime }
    }

    override suspend fun findByLink(link: String): ReadRecordModel? =
        state.value.firstOrNull { it.link == link }

    override suspend fun delete(link: String) {
        state.value = state.value.filterNot { it.link == link }
    }

    override suspend fun deleteAll() {
        state.value = emptyList()
    }

    override suspend fun findAll(offset: Int, count: Int): List<ReadRecordModel> =
        state.value.drop(offset).take(count)

    override suspend fun findByLinks(links: List<String>): List<ReadRecordModel> =
        state.value.filter { it.link in links }

    override suspend fun deleteIfMaxCount(maxCount: Int) {
        state.value = state.value.take(maxCount)
    }

    override fun observeAll(): Flow<List<ReadRecordModel>> = state

    override fun observeByLink(link: String): Flow<ReadRecordModel?> =
        state.map { list -> list.firstOrNull { it.link == link } }
}

/**
 * 共享内存版 [ReadLaterDao]（按写入时间倒序存储）。
 */
open class InMemoryReadLaterDao(
    initial: List<ReadLaterModel> = emptyList(),
) : ReadLaterDao {
    val state = MutableStateFlow(initial)

    override suspend fun insert(vararg mode: ReadLaterModel) {
        val current = state.value.associateBy { it.link }.toMutableMap()
        mode.forEach { current[it.link] = it }
        state.value = current.values.sortedByDescending { it.time }
    }

    override suspend fun delete(link: String) {
        state.value = state.value.filterNot { it.link == link }
    }

    override suspend fun deleteAll() {
        state.value = emptyList()
    }

    override suspend fun findAll(offset: Int, count: Int): List<ReadLaterModel> =
        state.value.drop(offset).take(count)

    override suspend fun findLately(count: Int): List<ReadLaterModel> =
        state.value.take(count)

    override suspend fun findByLink(link: String): List<ReadLaterModel> =
        state.value.filter { it.link == link }

    override fun observeAll(): Flow<List<ReadLaterModel>> = state

    override fun observeLately(count: Int): Flow<List<ReadLaterModel>> =
        state.map { it.take(count) }

    override fun observeExists(link: String): Flow<Boolean> =
        state.map { list -> list.any { it.link == link } }
}
