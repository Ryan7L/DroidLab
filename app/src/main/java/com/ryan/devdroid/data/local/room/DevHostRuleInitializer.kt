package com.ryan.devdroid.data.local.room

import android.content.Context
import com.ryan.devdroid.data.local.room.dao.DevHostRuleDao
import com.ryan.devdroid.data.local.room.entity.HostRuleEntity
import com.ryan.devdroid.data.local.room.entity.HostRuleType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class HostConfigFile(
    val version: Int,
    val rules: List<HostConfigRule>
)

@Serializable
private data class HostConfigRule(
    val host: String,
    val type: String
)

object DevHostRuleInitializer {

    private const val CONFIG_FILE = "HostConfig.json"

    suspend fun initialize(context: Context) {
        val dao = DevDroidDb.db().hostRuleDao()
        val config = loadConfig(context) ?: return
        syncRules(dao, config)
    }

    private suspend fun loadConfig(context: Context): HostConfigFile? {
        return withContext(Dispatchers.IO) {
            try {
                val json = context.assets.open(CONFIG_FILE).bufferedReader().use { it.readText() }
                Json.decodeFromString<HostConfigFile>(json)
            } catch (e: Exception) {
                null
            }
        }
    }

    private suspend fun syncRules(dao: DevHostRuleDao, config: HostConfigFile) {
        val version = config.version
        val existingRules = dao.getAllIncludingDeleted()
        val existingMap = existingRules.associateBy { it.host }

        for (rule in config.rules) {
            val type = when (rule.type) {
                "BLACK" -> HostRuleType.BLACK
                else -> HostRuleType.WHITE
            }
            val existing = existingMap[rule.host]

            when {
                // Room 中不存在 -> 插入新内置规则
                existing == null -> {
                    dao.insert(
                        HostRuleEntity(
                            host = rule.host,
                            type = type,
                            enabled = true,
                            builtIn = true,
                            builtInVersion = version
                        )
                    )
                }
                // Room 中存在且是内置规则，用户未修改且未删除 -> 跟随 JSON 更新
                existing.builtIn && !existing.userModified && !existing.deleted -> {
                    dao.updateFromBuiltIn(rule.host, type, true, version)
                }
                // 其他情况（用户已修改/已删除）-> 只更新版本号，不覆盖用户选择
                existing.builtIn -> {
                    dao.updateBuiltInVersion(rule.host, version)
                }
            }
        }

        // 处理 JSON 中已移除但 Room 中仍存在的内置规则
        val configHosts = config.rules.map { it.host }.toSet()
        for (existing in existingRules) {
            if (!existing.builtIn) continue
            if (existing.host in configHosts) continue

            if (existing.userModified) {
                // 用户修改过 -> 转为用户规则
                dao.convertToUserRule(existing.host)
            } else if (!existing.deleted) {
                // 用户从未修改过 -> 直接删除
                dao.deleteRemovedBuiltInRule(existing.host)
            }
        }
    }
}
