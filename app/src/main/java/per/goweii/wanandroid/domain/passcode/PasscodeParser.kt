package per.goweii.wanandroid.domain.passcode

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * 口令解析器与格式化器（替代原 `WanPwdParser`）。
 *
 * - 使用 `split(delimiter, limit = 2)` 避免 URL 等内容内含分隔符时截断；
 * - 容错解码 URL 负载，遇到非法 `%` 转义序列不崩溃；
 * - 提供对称 [format] 方法，保证生成口令与解析口令共用同一套 [PasscodeConfig] 协议。
 */
class PasscodeParser(
    val config: PasscodeConfig = PasscodeConfig.DEFAULT,
) {
    
    /**
     * 从文本中提取**唯一**匹配的口令。
     *
     * 若文本中不存在口令，或包含多个候选口令（无法唯一确定用户意图），返回 `null`。
     */
    fun parse(text: String): Passcode? {
        if (text.isBlank()) return null
        val matches = config.pattern.findAll(text).toList()
        if (matches.size != 1) return null
        return decodeBody(matches.first().groupValues[1])
    }
    
    /**
     * 提取文本中所有匹配的口令列表（按出现顺序返回）。
     */
    fun parseAll(text: String): List<Passcode> {
        if (text.isBlank()) return emptyList()
        return config.pattern.findAll(text).map { decodeBody(it.groupValues[1]) }.toList()
    }
    
    /**
     * 将 [type] 与 [content] 格式化为标准口令字符串。
     *
     * @param urlEncode 是否对内容做 UTF-8 URL 编码（对 [PasscodeType.WEB_LINK] 默认开启）
     */
    fun format(
        type: PasscodeType,
        content: String = "",
        urlEncode: Boolean = (type == PasscodeType.WEB_LINK),
    ): String {
        val flag = requireNotNull(config.flagOf(type)) {
            "No passcode flag configured for type $type"
        }
        val encodedContent = if (urlEncode) {
            URLEncoder.encode(content, Charsets.UTF_8.name())
        } else {
            content
        }
        return "${config.prefix}$flag${config.delimiter}$encodedContent${config.suffix}"
    }
    
    private fun decodeBody(body: String): Passcode {
        val segments = body.split(config.delimiter, limit = 2)
        if (segments.size != 2) {
            return Passcode.Unknown(rawType = body.trim())
        }
        
        val rawType = segments[0].trim()
        val rawContent = segments[1].trim()
        return when (config.resolveType(rawType)) {
            PasscodeType.WEB_LINK -> Passcode.WebLink(url = safeUrlDecode(rawContent))
            PasscodeType.USER_PROFILE -> Passcode.UserProfile(
                userId = rawContent.filter { it.isDigit() }.toIntOrNull()
                    ?: Passcode.UserProfile.INVALID_USER_ID,
            )
            
            PasscodeType.QQ_CONTACT -> Passcode.QqContact(
                qqNumber = rawContent.filter { it.isDigit() },
            )
            
            PasscodeType.ABOUT_AUTHOR -> Passcode.AboutAuthor
            PasscodeType.ACTIVATION_CODE -> Passcode.RedeemActivationCode(code = rawContent)
            PasscodeType.GENERATE_ACTIVATION_CODE -> Passcode.GenerateActivationCode(
                targetUserId = rawContent,
            )
            
            PasscodeType.UNKNOWN -> Passcode.Unknown(rawType = rawType, rawContent = rawContent)
        }
    }
    
    private fun safeUrlDecode(rawValue: String): String =
        runCatching { URLDecoder.decode(rawValue, Charsets.UTF_8.name()) }.getOrDefault(rawValue)
    
    companion object {
        /** 默认配置的共享解析器实例。 */
        val Default: PasscodeParser = PasscodeParser()
    }
}
