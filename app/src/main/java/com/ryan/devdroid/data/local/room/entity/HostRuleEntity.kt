package com.ryan.devdroid.data.local.room.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Host 拦截规则实体。
 *
 * 用于保存 WebView / 网页访问相关的 Host 白名单、黑名单规则。
 *
 * 数据来源分为两种：
 *
 * 1. 内置规则
 *    - 来自 assets/host_intercept_rules.json
 *    - builtIn = true
 *    - 随 App 发布
 *    - App 升级时可以通过 JSON 版本进行增量同步
 *
 * 2. 用户规则
 *    - 用户在设置页面手动添加
 *    - builtIn = false
 *    - 完全由用户管理
 *    - 不受后续 JSON 默认配置更新影响
 *
 * 注意：
 *
 * JSON 只是「默认配置源」，
 * Room 才是 App 运行期间真正使用的规则数据源。
 *
 * 因此不要在每次启动 App 时简单地执行：
 *
 *     JSON -> Room 全量覆盖
 *
 * 否则会覆盖用户对规则做出的修改。
 */
@Entity(tableName = "host_rules")
data class HostRuleEntity(
    
    /**
     * Host。
     *
     * 例如：
     *
     *     github.com
     *     www.github.com
     *     www.taobao.com
     *
     * Host 作为主键，因此同一个 Host 在数据库中只能存在一条规则。
     *
     * 这里暂时不建议擅自对 Host 做统一化处理，例如：
     *
     *     github.com
     *     www.github.com
     *
     * 自动合并成同一条。
     *
     * 因为这可能改变旧版本中的实际匹配行为。
     */
    @PrimaryKey
    val host: String,
    
    /**
     * 规则类型。
     *
     * WHITE：
     *     白名单。
     *
     * BLACK：
     *     黑名单。
     *
     * 具体的拦截逻辑由上层 Repository / RuleMatcher 决定，
     * Entity 本身只负责保存规则数据。
     */
    val type: HostRuleType,
    
    /**
     * 是否启用。
     *
     * true：
     *     规则正常生效。
     *
     * false：
     *     规则仍然保存在数据库中，但暂时不参与匹配。
     *
     * enabled 和 deleted 的含义不同：
     *
     *     enabled = false
     *         表示「暂时不用」
     *
     *     deleted = true
     *         表示「用户已经删除」
     *
     * 因此用户只是关闭某条规则时，
     * 不应该将 deleted 设置为 true。
     */
    val enabled: Boolean = true,
    
    /**
     * 是否为内置规则。
     *
     * true：
     *     该规则来自 App 自带的默认 JSON 配置。
     *
     * false：
     *     该规则由用户自己创建。
     *
     * 这是区分「内置规则」和「用户规则」最重要的字段。
     *
     * 内置规则：
     *
     *     builtIn = true
     *
     * 用户新增规则：
     *
     *     builtIn = false
     *
     * 两者在删除和默认配置同步时的处理方式不同。
     */
    val builtIn: Boolean,
    
    /**
     * 用户是否修改/接管过该规则。
     *
     * 这个字段表示：
     *
     *     「用户是否明确对这条内置规则做过操作」
     *
     * 而不是：
     *
     *     「当前值是否和默认 JSON 一样」
     *
     * 例如：
     *
     * 默认：
     *
     *     github.com -> WHITE
     *
     * 用户修改：
     *
     *     github.com -> BLACK
     *
     * 后来用户又改回来：
     *
     *     github.com -> WHITE
     *
     * 虽然最终结果和默认配置一样，
     * 但 userModified 仍然应该保持 true。
     *
     * 这样 App 后续升级默认配置时，
     * 就不会因为默认值发生变化而再次覆盖用户的选择。
     *
     * 对于用户自己新增的规则：
     *
     *     builtIn = false
     *
     * 因为它本身就是用户规则，所以通常直接设置为 true。
     */
    val userModified: Boolean = false,
    
    /**
     * 是否已经被用户删除。
     *
     * 这个字段主要用于「内置规则」。
     *
     * 为什么内置规则删除不能直接 DELETE？
     *
     * 例如默认 JSON 中存在：
     *
     *     github.com -> WHITE
     *
     * 用户点击删除后，如果直接执行：
     *
     *     DELETE FROM host_rules
     *
     * 那么数据库中就没有 github.com 了。
     *
     * App 下一次启动进行默认规则同步时，
     * 又会发现 JSON 中存在 github.com，
     * 然后重新插入。
     *
     * 结果就是：
     *
     *     用户删除
     *         ↓
     *     App 更新/重新同步
     *         ↓
     *     github.com 又出现
     *
     * 因此对于内置规则：
     *
     *     deleted = true
     *
     * 表示：
     *
     *     「用户明确要求删除这条默认规则」
     *
     * 后续同步 JSON 时必须尊重这个状态，
     * 不能重新插入。
     *
     * 对于用户自己新增的规则，
     * 则没有必要使用墓碑，
     * 可以直接从数据库中物理删除。
     */
    val deleted: Boolean = false,
    
    /**
     * 该规则最后同步的内置配置版本。
     *
     * 这个字段用于判断当前数据库中的内置规则
     * 是由哪个版本的默认 JSON 配置产生的。
     *
     * 例如：
     *
     * assets/host_intercept_rules.json
     *
     * {
     *     "version": 3,
     *     "rules": [...]
     * }
     *
     * 那么同步完成后：
     *
     *     builtInVersion = 3
     *
     * 注意：
     *
     * builtInVersion 不是 Room Database 的 version。
     *
     * 两者完全是不同的概念：
     *
     *     Room Database version
     *         ↓
     *     数据库结构版本
     *
     *     builtInVersion
     *         ↓
     *     Host 默认规则配置版本
     *
     * 用户自己新增的规则没有对应的 JSON 版本，
     * 因此：
     *
     *     builtIn = false
     *     builtInVersion = 0
     */
    val builtInVersion: Int = 0
)