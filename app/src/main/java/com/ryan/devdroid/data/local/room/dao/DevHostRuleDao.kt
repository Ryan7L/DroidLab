package com.ryan.devdroid.data.local.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ryan.devdroid.data.local.room.entity.HostRuleEntity
import com.ryan.devdroid.data.local.room.entity.HostRuleType

import kotlinx.coroutines.flow.Flow

/**
 * Host 规则 DAO。
 *
 * 负责访问 host_rules 表。
 *
 * Host 规则分为两类：
 *
 * 1. 内置规则
 *    - builtIn = true
 *    - 来自 assets/host_intercept_rules.json
 *    - 可以随着默认配置版本升级
 *
 * 2. 用户规则
 *    - builtIn = false
 *    - 用户自己添加
 *    - 不受默认 JSON 配置影响
 *
 * 删除规则时：
 *
 * 1. 删除内置规则
 *    -> 逻辑删除
 *    -> deleted = true
 *
 * 2. 删除用户规则
 *    -> 物理删除
 *
 * 注意：
 *
 * Flow 方法用于观察数据库变化。
 *
 * suspend 方法用于一次性读取或修改数据库。
 */
@Dao
interface DevHostRuleDao {
    
    // ========================================================================
    // Flow 查询
    // ========================================================================
    
    /**
     * 观察所有未删除的规则。
     *
     * 适合设置页面、规则管理页面使用。
     *
     * 当数据库中的规则发生变化时，
     * Flow 会自动发射最新数据。
     *
     * deleted = 1 的内置规则属于删除墓碑，
     * 正常 UI 不应该显示。
     *
     * 内置规则排在前面，
     * 然后按照 Host 字母顺序排列。
     */
    @Query(
        """
        SELECT *
        FROM host_rules
        WHERE deleted = 0
        ORDER BY builtIn DESC, host COLLATE NOCASE ASC
        """
    )
    fun observeAll(): Flow<List<HostRuleEntity>>
    
    /**
     * 观察所有启用中的规则。
     *
     * 适合需要实时响应规则变化的场景。
     *
     * 只有：
     *
     * enabled = true
     * deleted = false
     *
     * 的规则才会返回。
     */
    @Query(
        """
        SELECT *
        FROM host_rules
        WHERE enabled = 1
          AND deleted = 0
        ORDER BY host COLLATE NOCASE ASC
        """
    )
    fun observeEnabledRules(): Flow<List<HostRuleEntity>>
    
    /**
     * 观察指定类型的规则。
     *
     * 例如：
     *
     * observeByType(HostRuleType.WHITE)
     *
     * 获取白名单。
     */
    @Query(
        """
        SELECT *
        FROM host_rules
        WHERE type = :type
          AND deleted = 0
        ORDER BY host COLLATE NOCASE ASC
        """
    )
    fun observeByType(
        type: HostRuleType
    ): Flow<List<HostRuleEntity>>
    
    /**
     * 观察指定 Host。
     *
     * 注意：
     *
     * 这里不主动过滤 deleted。
     *
     * 因为详情页 / Repository 可能需要知道：
     *
     * “这个 Host 是不存在，还是被用户删除了？”
     */
    @Query(
        """
        SELECT *
        FROM host_rules
        WHERE host = :host
        LIMIT 1
        """
    )
    fun observeByHost(
        host: String
    ): Flow<HostRuleEntity?>
    
    // ========================================================================
    // 一次性查询 —— 非 Flow
    // ========================================================================
    
    /**
     * 一次性获取所有未删除规则。
     *
     * 这是非 Flow 版本。
     *
     * 适合：
     *
     * - Repository 内部处理
     * - 一次性获取规则
     * - 不需要持续监听数据库变化
     */
    @Query(
        """
        SELECT *
        FROM host_rules
        WHERE deleted = 0
        ORDER BY builtIn DESC, host COLLATE NOCASE ASC
        """
    )
    suspend fun getAll(): List<HostRuleEntity>
    
    /**
     * 一次性获取所有启用中的规则。
     *
     * 适合 WebView / HostMatcher 在某个时机
     * 一次性读取当前有效规则。
     */
    @Query(
        """
        SELECT *
        FROM host_rules
        WHERE enabled = 1
          AND deleted = 0
        ORDER BY host COLLATE NOCASE ASC
        """
    )
    suspend fun getEnabledRules(): List<HostRuleEntity>
    
    /**
     * 一次性获取指定类型的规则。
     *
     * deleted = false。
     */
    @Query(
        """
        SELECT *
        FROM host_rules
        WHERE type = :type
          AND deleted = 0
        ORDER BY host COLLATE NOCASE ASC
        """
    )
    suspend fun getByType(
        type: HostRuleType
    ): List<HostRuleEntity>
    
    /**
     * 一次性获取指定类型且启用中的规则。
     */
    @Query(
        """
        SELECT *
        FROM host_rules
        WHERE type = :type
          AND enabled = 1
          AND deleted = 0
        ORDER BY host COLLATE NOCASE ASC
        """
    )
    suspend fun getEnabledRules(
        type: HostRuleType
    ): List<HostRuleEntity>
    
    /**
     * 根据 Host 一次性查询规则。
     *
     * 注意：
     *
     * 不过滤 deleted。
     *
     * 这是故意的。
     *
     * 因为：
     *
     *     null
     *         -> 数据库中从来没有这条规则
     *
     *     deleted = true
     *         -> 用户曾经删除过这条内置规则
     *
     * 两种情况对于默认规则同步来说是不一样的。
     */
    @Query(
        """
        SELECT *
        FROM host_rules
        WHERE host = :host
        LIMIT 1
        """
    )
    suspend fun getByHost(
        host: String
    ): HostRuleEntity?
    
    /**
     * 获取所有数据库记录，包括删除墓碑。
     *
     * 主要用于：
     *
     *     默认 JSON -> Room
     *
     * 的规则同步。
     *
     * 同步时必须知道哪些规则曾经被用户删除过。
     */
    @Query(
        """
        SELECT *
        FROM host_rules
        """
    )
    suspend fun getAllIncludingDeleted(): List<HostRuleEntity>
    
    /**
     * 判断某个 Host 是否存在。
     *
     * 包括 deleted = true 的记录。
     *
     * 因此：
     *
     * deleted = true
     *
     * 仍然算存在。
     */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1
            FROM host_rules
            WHERE host = :host
        )
        """
    )
    suspend fun exists(
        host: String
    ): Boolean
    
    /**
     * 判断某个 Host 是否存在且当前有效。
     *
     * deleted = false。
     */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1
            FROM host_rules
            WHERE host = :host
              AND deleted = 0
        )
        """
    )
    suspend fun existsActive(
        host: String
    ): Boolean
    
    // ========================================================================
    // 插入
    // ========================================================================
    
    /**
     * 插入一条规则。
     *
     * 使用 IGNORE：
     *
     * 如果 Host 已经存在，
     * 不覆盖原来的数据。
     *
     * 是否更新已有规则，
     * 应由 Repository 根据业务规则决定。
     *
     * 返回值：
     *
     *     >= 0
     *         插入成功，对应 rowId
     *
     *     -1
     *         因主键冲突而忽略
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(
        rule: HostRuleEntity
    ): Long
    
    /**
     * 批量插入规则。
     *
     * 主要用于：
     *
     * - 首次初始化默认规则
     * - 批量导入规则
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(
        rules: List<HostRuleEntity>
    ): List<Long>
    
    // ========================================================================
    // 更新
    // ========================================================================
    
    /**
     * 更新完整规则。
     *
     * Repository 已经构造好完整 Entity 后，
     * 可以直接使用这个方法。
     */
    @Update
    suspend fun update(
        rule: HostRuleEntity
    )
    
    /**
     * 批量更新规则。
     */
    @Update
    suspend fun updateAll(
        rules: List<HostRuleEntity>
    )
    
    /**
     * 修改规则启用状态。
     *
     * 用户主动修改规则，
     * 因此 userModified = true。
     */
    @Query(
        """
        UPDATE host_rules
        SET enabled = :enabled,
            userModified = 1
        WHERE host = :host
        """
    )
    suspend fun updateEnabled(
        host: String,
        enabled: Boolean
    )
    
    /**
     * 修改规则类型。
     *
     * 用户主动修改 WHITE / BLACK，
     * 因此 userModified = true。
     */
    @Query(
        """
        UPDATE host_rules
        SET type = :type,
            userModified = 1
        WHERE host = :host
        """
    )
    suspend fun updateType(
        host: String,
        type: HostRuleType
    )
    
    /**
     * 同时修改规则类型和启用状态。
     *
     * 适合规则编辑页面。
     */
    @Query(
        """
        UPDATE host_rules
        SET type = :type,
            enabled = :enabled,
            userModified = 1
        WHERE host = :host
        """
    )
    suspend fun updateRule(
        host: String,
        type: HostRuleType,
        enabled: Boolean
    )
    
    // ========================================================================
    // 删除
    // ========================================================================
    
    /**
     * 删除内置规则。
     *
     * 内置规则不能直接物理删除。
     *
     * 原因：
     *
     *     JSON 中仍然可能存在该规则。
     *
     * 如果直接 DELETE：
     *
     *     Room 中没有
     *         ↓
     *     下一次同步 JSON
     *         ↓
     *     又被重新 INSERT
     *
     * 所以这里使用“墓碑”：
     *
     *     deleted = true
     *     userModified = true
     *
     * 后续默认配置同步看到 deleted = true 后，
     * 就不能重新添加这条规则。
     */
    @Query(
        """
        UPDATE host_rules
        SET deleted = 1,
            userModified = 1
        WHERE host = :host
          AND builtIn = 1
        """
    )
    suspend fun deleteBuiltInRule(
        host: String
    )
    
    /**
     * 删除用户自己新增的规则。
     *
     * 用户规则：
     *
     *     builtIn = false
     *
     * 不存在默认 JSON，
     * 因此没有必要保存删除墓碑。
     *
     * 直接物理删除即可。
     */
    @Query(
        """
        DELETE FROM host_rules
        WHERE host = :host
          AND builtIn = 0
        """
    )
    suspend fun deleteUserRule(
        host: String
    )
    
    /**
     * 物理删除指定规则。
     *
     * 一般不建议业务层直接调用。
     *
     * 主要用于：
     *
     * - 数据清理
     * - 默认规则升级
     * - 测试
     */
    @Query(
        """
        DELETE FROM host_rules
        WHERE host = :host
        """
    )
    suspend fun deleteByHost(
        host: String
    )
    
    /**
     * 删除所有规则。
     *
     * 一般只用于：
     *
     * - 恢复默认配置
     * - 调试
     * - 测试
     */
    @Query("DELETE FROM host_rules")
    suspend fun deleteAll()
    
    // ========================================================================
    // 默认规则同步
    // ========================================================================
    
    /**
     * 使用新的默认配置更新内置规则。
     *
     * 只有满足以下条件的规则才允许被默认 JSON 覆盖：
     *
     *     builtIn = true
     *     userModified = false
     *     deleted = false
     *
     * 也就是说：
     *
     * 用户没有操作过
     *     ↓
     * 可以跟随 App 默认配置升级
     *
     * 用户操作过
     *     ↓
     * 不允许默认配置覆盖
     */
    @Query(
        """
        UPDATE host_rules
        SET type = :type,
            enabled = :enabled,
            builtInVersion = :version
        WHERE host = :host
          AND builtIn = 1
          AND userModified = 0
          AND deleted = 0
        """
    )
    suspend fun updateFromBuiltIn(
        host: String,
        type: HostRuleType,
        enabled: Boolean,
        version: Int
    )
    
    /**
     * 更新内置规则的默认配置版本。
     *
     * 注意：
     *
     * 这里不修改：
     *
     *     type
     *     enabled
     *     deleted
     *
     * 因为用户可能已经修改过这些值。
     *
     * 只记录：
     *
     *     “这个内置规则已经检查过当前 JSON 版本”
     */
    @Query(
        """
        UPDATE host_rules
        SET builtInVersion = :version
        WHERE host = :host
          AND builtIn = 1
        """
    )
    suspend fun updateBuiltInVersion(
        host: String,
        version: Int
    )
    
    /**
     * 将已经从默认 JSON 中移除、
     * 但是用户修改过的内置规则，
     * 转换为用户自己的规则。
     *
     * 例如：
     *
     * V1：
     *
     *     github.com -> WHITE
     *
     * 用户修改：
     *
     *     github.com -> BLACK
     *
     * V2：
     *
     *     github.com 被默认配置删除
     *
     * 此时不能删除用户的规则，
     * 而是把它变成：
     *
     *     builtIn = false
     *
     * 从此完全由用户管理。
     */
    @Query(
        """
        UPDATE host_rules
        SET builtIn = 0,
            builtInVersion = 0
        WHERE host = :host
          AND builtIn = 1
          AND userModified = 1
          AND deleted = 0
        """
    )
    suspend fun convertToUserRule(
        host: String
    )
    
    /**
     * 删除已经从默认 JSON 中移除，
     * 并且用户从未修改过的内置规则。
     *
     * 这种情况下没有必要保留数据。
     *
     * 例如：
     *
     * V1：
     *
     *     A
     *     B
     *     C
     *
     * V2：
     *
     *     A
     *     C
     *
     * 如果 B：
     *
     *     userModified = false
     *
     * 说明用户从来没有操作过 B，
     * 可以直接物理删除。
     */
    @Query(
        """
        DELETE FROM host_rules
        WHERE host = :host
          AND builtIn = 1
          AND userModified = 0
          AND deleted = 0
        """
    )
    suspend fun deleteRemovedBuiltInRule(
        host: String
    )
    
    /**
     * 恢复被用户删除的内置规则。
     *
     * 例如用户点击：
     *
     *     “恢复默认”
     *
     * Repository 找到 JSON 中对应的默认规则后，
     * 可以调用这个方法恢复。
     */
    @Query(
        """
        UPDATE host_rules
        SET deleted = 0,
            userModified = 0,
            builtIn = 1,
            type = :type,
            enabled = :enabled,
            builtInVersion = :version
        WHERE host = :host
          AND builtIn = 1
        """
    )
    suspend fun restoreBuiltInRule(
        host: String,
        type: HostRuleType,
        enabled: Boolean,
        version: Int
    )
}