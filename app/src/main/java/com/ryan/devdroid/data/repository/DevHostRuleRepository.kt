package com.ryan.devdroid.data.repository

import com.ryan.devdroid.data.local.room.DevDroidDb
import com.ryan.devdroid.data.local.room.dao.DevHostRuleDao
import com.ryan.devdroid.data.local.room.entity.HostRuleEntity
import com.ryan.devdroid.data.local.room.entity.HostRuleType
import com.ryan.devdroid.domain.HostRuleModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Host 拦截规则仓库。
 *
 * 基于 Room，管理白名单 / 黑名单规则的增删改查。
 *
 * 对外只暴露 [HostRuleModel]（host + type），
 * Room 内部字段（builtIn、userModified、deleted 等）不泄漏给调用方。
 */
object DevHostRuleRepository {

    private fun dao(): DevHostRuleDao = DevDroidDb.db().hostRuleDao()

    private fun HostRuleEntity.toModel(): HostRuleModel =
        HostRuleModel(host = host, type = type)

    // ========================================================================
    // 观察（Flow）—— 返回 HostRuleModel
    // ========================================================================

    fun observeAll(): Flow<List<HostRuleModel>> =
        dao().observeAll().map { list -> list.map { it.toModel() } }

    fun observeByType(type: HostRuleType): Flow<List<HostRuleModel>> =
        dao().observeByType(type).map { list -> list.map { it.toModel() } }

    fun observeWhiteRules(): Flow<List<HostRuleModel>> =
        dao().observeByType(HostRuleType.WHITE).map { list -> list.map { it.toModel() } }

    fun observeBlackRules(): Flow<List<HostRuleModel>> =
        dao().observeByType(HostRuleType.BLACK).map { list -> list.map { it.toModel() } }

    fun observeEnabledRules(): Flow<List<HostRuleModel>> =
        dao().observeEnabledRules().map { list -> list.map { it.toModel() } }

    fun observeByHost(host: String): Flow<HostRuleModel?> =
        dao().observeByHost(host).map { it?.toModel() }

    // ========================================================================
    // 一次性读取（suspend）—— 返回 HostRuleModel
    // ========================================================================

    suspend fun getAll(): List<HostRuleModel> =
        dao().getAll().map { it.toModel() }

    suspend fun getByType(type: HostRuleType): List<HostRuleModel> =
        dao().getByType(type).map { it.toModel() }

    suspend fun getWhiteRules(): List<HostRuleModel> =
        dao().getByType(HostRuleType.WHITE).map { it.toModel() }

    suspend fun getBlackRules(): List<HostRuleModel> =
        dao().getByType(HostRuleType.BLACK).map { it.toModel() }

    suspend fun getEnabledRules(): List<HostRuleModel> =
        dao().getEnabledRules().map { it.toModel() }

    suspend fun getEnabledRules(type: HostRuleType): List<HostRuleModel> =
        dao().getEnabledRules(type).map { it.toModel() }

    suspend fun getByHost(host: String): HostRuleModel? =
        dao().getByHost(host)?.toModel()

    // ========================================================================
    // 修改（suspend）
    // ========================================================================

    suspend fun addRule(host: String, type: HostRuleType, enabled: Boolean = true) {
        dao().insert(
            HostRuleEntity(
                host = host,
                type = type,
                enabled = enabled,
                builtIn = false,
                userModified = true
            )
        )
    }

    suspend fun updateEnabled(host: String, enabled: Boolean) {
        dao().updateEnabled(host, enabled)
    }

    suspend fun updateType(host: String, type: HostRuleType) {
        dao().updateType(host, type)
    }

    suspend fun updateRule(host: String, type: HostRuleType, enabled: Boolean) {
        dao().updateRule(host, type, enabled)
    }

    suspend fun deleteRule(host: String) {
        val rule = dao().getByHost(host) ?: return
        if (rule.builtIn) {
            dao().deleteBuiltInRule(host)
        } else {
            dao().deleteUserRule(host)
        }
    }

    suspend fun deleteAll() {
        dao().deleteAll()
    }
}
