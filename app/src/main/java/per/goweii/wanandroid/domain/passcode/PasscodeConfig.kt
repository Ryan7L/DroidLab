package per.goweii.wanandroid.domain.passcode

import per.goweii.wanandroid.BuildConfig

/**
 * 口令类型枚举（替代原 `WanPwdParser.Type`）。
 *
 * 与协议标识的映射由 [PasscodeConfig] 统一维护，避免直接耦合构建配置常量。
 */
enum class PasscodeType {
    /** 无法识别或未配置标识的口令（兜底引导至设置/更新页） */
    UNKNOWN,
    
    /** QQ 联系口令 */
    QQ_CONTACT,
    
    /** 玩安卓用户主页口令 */
    USER_PROFILE,
    
    /** 兑换激活码口令 */
    ACTIVATION_CODE,
    
    /** 网页链接或应用内路由口令 */
    WEB_LINK,
    
    /** 关于作者页面口令 */
    ABOUT_AUTHOR,
    
    /** 为目标用户生成激活码口令（仅开发者账号可用） */
    GENERATE_ACTIVATION_CODE,
}

/**
 * 口令格式与协议配置。
 *
 * 默认格式示例：`【wan#web:https%3A%2F%2Fwanandroid.com】`
 * - [prefix] 起止前导标识，默认 `【wan#`
 * - [suffix] 结束标识，默认 `】`
 * - [delimiter] 类型与内容的分隔符，默认 `:`（解析时使用 `split(delimiter, limit = 2)`，内容本身允许含分隔符）
 * - [typeFlags] 各 [PasscodeType] 对应的协议标识串（空标识不会参与匹配，杜绝空串误判）
 * - [developerUserId] 允许执行「生成激活码」口令的开发者用户 ID（为空时禁用生成能力）
 */
data class PasscodeConfig(
    val prefix: String = DEFAULT_PREFIX,
    val suffix: String = DEFAULT_SUFFIX,
    val delimiter: String = DEFAULT_DELIMITER,
    val typeFlags: Map<PasscodeType, String> = DEFAULT_TYPE_FLAGS,
    val developerUserId: String = "",
) {
    init {
        require(prefix.isNotEmpty()) { "Passcode prefix must not be empty" }
        require(suffix.isNotEmpty()) { "Passcode suffix must not be empty" }
        require(delimiter.isNotEmpty()) { "Passcode delimiter must not be empty" }
    }
    
    /** 基于 [prefix] 与 [suffix] 自动构造的安全匹配正则（`[\s\S]*?` 惰性跨行匹配，不跨越结束符）。 */
    val pattern: Regex = Regex(
        Regex.escape(prefix) + "([\\s\\S]*?)" + Regex.escape(suffix),
    )
    
    // 预构建「标识 → 类型」反查表，过滤 UNKNOWN 与空白标识，避免空配置误劫持解析
    private val flagToType: Map<String, PasscodeType> = buildMap {
        typeFlags.forEach { (type, flag) ->
            if (type != PasscodeType.UNKNOWN && flag.isNotBlank()) {
                put(flag, type)
            }
        }
    }
    
    /** 根据协议标识反查 [PasscodeType]，未命中或为空时返回 [PasscodeType.UNKNOWN]。 */
    fun resolveType(flag: String?): PasscodeType {
        if (flag.isNullOrBlank()) return PasscodeType.UNKNOWN
        return flagToType[flag] ?: PasscodeType.UNKNOWN
    }
    
    /** 查询指定 [PasscodeType] 对应的协议标识串。 */
    fun flagOf(type: PasscodeType): String? = typeFlags[type]?.takeIf { it.isNotBlank() }
    
    companion object {
        const val DEFAULT_PREFIX = "【wan#"
        const val DEFAULT_SUFFIX = "】"
        const val DEFAULT_DELIMITER = ":"
        
        val DEFAULT_TYPE_FLAGS: Map<PasscodeType, String> = mapOf(
            PasscodeType.QQ_CONTACT to "qq",
            PasscodeType.USER_PROFILE to "user",
            PasscodeType.ACTIVATION_CODE to "code",
            PasscodeType.WEB_LINK to "web",
            PasscodeType.ABOUT_AUTHOR to "about",
            PasscodeType.GENERATE_ACTIVATION_CODE to "gen_code",
        )
        
        val DEFAULT: PasscodeConfig = PasscodeConfig()
        
        /**
         * 兼容读取 `BuildConfig.WANPWD_*`（来自 `local.properties`），任一字段未配置时安全回退 [DEFAULT]。
         */
        fun fromBuildConfig(
            formatTemplate: String = BuildConfig.WANPWD_FORMAT,
            qqFlag: String = BuildConfig.WANPWD_TYPE_QQ,
            userProfileFlag: String = BuildConfig.WANPWD_TYPE_USERPAGE,
            activationCodeFlag: String = BuildConfig.WANPWD_TYPE_CDKEY,
            webLinkFlag: String = BuildConfig.WANPWD_TYPE_WEB,
            aboutAuthorFlag: String = BuildConfig.WANPWD_TYPE_ABOUTME,
            generateActivationCodeFlag: String = BuildConfig.WANPWD_TYPE_CREATE_CDKEY,
            developerUserId: String = BuildConfig.DEVELOPER_ID,
        ): PasscodeConfig {
            val parsed = parseFormatTemplate(formatTemplate)
            val prefix = parsed.first
            val delimiter = parsed.second
            val suffix = parsed.third
            val mergedFlags = buildMap {
                putAll(DEFAULT_TYPE_FLAGS)
                if (qqFlag.isNotBlank()) put(PasscodeType.QQ_CONTACT, qqFlag)
                if (userProfileFlag.isNotBlank()) put(PasscodeType.USER_PROFILE, userProfileFlag)
                if (activationCodeFlag.isNotBlank()) put(
                    PasscodeType.ACTIVATION_CODE,
                    activationCodeFlag
                )
                if (webLinkFlag.isNotBlank()) put(PasscodeType.WEB_LINK, webLinkFlag)
                if (aboutAuthorFlag.isNotBlank()) put(PasscodeType.ABOUT_AUTHOR, aboutAuthorFlag)
                if (generateActivationCodeFlag.isNotBlank()) {
                    put(PasscodeType.GENERATE_ACTIVATION_CODE, generateActivationCodeFlag)
                }
            }
            return PasscodeConfig(
                prefix = prefix,
                suffix = suffix,
                delimiter = delimiter,
                typeFlags = mergedFlags,
                developerUserId = developerUserId.trim(),
            )
        }
        
        internal fun parseFormatTemplate(template: String): Triple<String, String, String> {
            val firstIdx = template.indexOf("%s")
            val secondIdx =
                if (firstIdx >= 0) template.indexOf("%s", startIndex = firstIdx + 2) else -1
            if (firstIdx <= 0 || secondIdx <= firstIdx + 2) {
                return Triple(DEFAULT_PREFIX, DEFAULT_DELIMITER, DEFAULT_SUFFIX)
            }
            val prefix = template.substring(0, firstIdx)
            val delimiter = template.substring(firstIdx + 2, secondIdx)
            val suffix = template.substring(secondIdx + 2)
            if (prefix.isEmpty() || delimiter.isEmpty() || suffix.isEmpty()) {
                return Triple(DEFAULT_PREFIX, DEFAULT_DELIMITER, DEFAULT_SUFFIX)
            }
            return Triple(prefix, delimiter, suffix)
        }
    }
}
