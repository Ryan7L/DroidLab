package per.goweii.wanandroid.domain.activation

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 激活码编解码与校验算法契约（替代原 `CDKey`）。
 *
 * 采用无状态可重算设计：给定同一 `userId`，[generate] 始终产生一致的激活码，
 * [verify] 重新计算后进行常量时间比对，无需服务端维护映射表。
 */
interface ActivationCodeCodec {
    
    /** 根据用户 ID 生成激活码；[userId] 为空时返回空串。 */
    fun generate(userId: String): String
    
    /**
     * 校验 [code] 是否为 [userId] 对应的合法激活码。
     *
     * 实现应忽略首尾空白与字母大小写，并避免非常量时间字符串比较导致的时序泄露。
     */
    fun verify(userId: String, code: String): Boolean
}

/**
 * 基于 HMAC-SHA256 的默认激活码算法实现。
 *
 * - 使用 HMAC-SHA256 计算摘要并截断前 16 字节（输出 32 位大写十六进制）；
 * - 校验时统一去空白与转大写，并通过 [MessageDigest.isEqual] 常量时间比对防止时序侧信道。
 */
class HmacActivationCodeCodec(
    private val secret: String = DEFAULT_SECRET,
) : ActivationCodeCodec {
    
    override fun generate(userId: String): String {
        val normalizedUserId = userId.trim()
        if (normalizedUserId.isEmpty() || secret.isEmpty()) return ""
        
        return runCatching {
            val mac = Mac.getInstance(HMAC_ALGORITHM)
            mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), HMAC_ALGORITHM))
            val hmacDigest = mac.doFinal(normalizedUserId.toByteArray(Charsets.UTF_8))
            hmacDigest.copyOf(OUTPUT_BYTE_LENGTH).toUpperHex()
        }.getOrDefault("")
    }
    
    override fun verify(userId: String, code: String): Boolean {
        val normalizedUserId = userId.trim()
        val normalizedCode = code.trim().uppercase()
        if (normalizedUserId.isEmpty() || normalizedCode.isEmpty()) return false
        
        val expectedCode = generate(normalizedUserId)
        return expectedCode.isNotEmpty() && MessageDigest.isEqual(
            expectedCode.toByteArray(Charsets.UTF_8),
            normalizedCode.toByteArray(Charsets.UTF_8),
        )
    }
    
    private fun ByteArray.toUpperHex(): String {
        val hexChars = CharArray(size * 2)
        for (index in indices) {
            val unsignedByte = this[index].toInt() and 0xFF
            hexChars[index * 2] = HEX_DIGITS[unsignedByte ushr 4]
            hexChars[index * 2 + 1] = HEX_DIGITS[unsignedByte and 0x0F]
        }
        return String(hexChars)
    }
    
    companion object {
        private const val HMAC_ALGORITHM = "HmacSHA256"
        private const val OUTPUT_BYTE_LENGTH = 16
        private const val DEFAULT_SECRET = "wanandroid_activation_hmac_v1"
        private val HEX_DIGITS = "0123456789ABCDEF".toCharArray()
    }
}
