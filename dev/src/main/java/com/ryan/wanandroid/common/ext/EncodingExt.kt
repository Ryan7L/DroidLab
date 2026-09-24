package com.ryan.wanandroid.common.ext

import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * 计算字符串的 MD5 值（32位小写十六进制）。
 *
 * 空字符串返回空字符串。
 *
 * 示例：
 * ```
 * "hello".md5()
 * // 5d41402abc4b2a76b9719d911017c592
 * ```
 */
fun String.md5(): String {
    if (isEmpty()) {
        return ""
    }
    
    return MessageDigest.getInstance("MD5").digest(toByteArray())
        .joinToString("") { "%02x".format(it) }
}


// -----------------------------------------------------------------------
// ByteArray 扩展
// -----------------------------------------------------------------------

/**
 * 将 [ByteArray] 进行 Base64 编码，返回编码后的 [ByteArray]。
 * 使用 [Base64.NO_WRAP] 标志，编码结果不含换行符。
 * 若原数组为空，则直接返回空数组，避免无意义编码。
 */
fun ByteArray.encodeBase64ToBytes(): ByteArray {
    if (isEmpty()) return ByteArray(0)
    return Base64.encode(this, Base64.NO_WRAP)
}

/**
 * 将 [ByteArray] 进行 Base64 编码，返回编码后的 UTF-8 字符串。
 * 内部调用 [encodeBase64ToBytes]，再将结果转为字符串。
 */
fun ByteArray.encodeBase64ToString(): String =
    encodeBase64ToBytes().toString(StandardCharsets.UTF_8)

/**
 * 将 Base64 编码的 [ByteArray] 解码，返回解码后的原始 [ByteArray]。
 * 使用 [Base64.NO_WRAP] 标志与编码保持一致。
 * 若原数组为空，则直接返回空数组。
 */
fun ByteArray.decodeBase64ToBytes(): ByteArray {
    if (isEmpty()) return ByteArray(0)
    return Base64.decode(this, Base64.NO_WRAP)
}

/**
 * 将 Base64 编码的 [ByteArray] 解码，返回解码后的 UTF-8 字符串。
 * 内部调用 [decodeBase64ToBytes]，再将结果转为字符串。
 */
fun ByteArray.decodeBase64ToString(): String =
    decodeBase64ToBytes().toString(StandardCharsets.UTF_8)

// -----------------------------------------------------------------------
// String 扩展
// -----------------------------------------------------------------------

/**
 * 将 [String] 进行 Base64 编码，返回编码后的 [ByteArray]。
 * 先将字符串以 UTF-8 转为字节数组，再委托给 [ByteArray.encodeBase64ToBytes]。
 */
fun String.encodeBase64ToBytes(): ByteArray =
    toByteArray(StandardCharsets.UTF_8).encodeBase64ToBytes()

/**
 * 将 [String] 进行 Base64 编码，返回编码后的字符串。
 * 先将字符串以 UTF-8 转为字节数组，再委托给 [ByteArray.encodeBase64ToString]。
 */
fun String.encodeBase64ToString(): String =
    toByteArray(StandardCharsets.UTF_8).encodeBase64ToString()

/**
 * 将 Base64 编码的 [String] 解码，返回解码后的原始 [ByteArray]。
 * 先将字符串以 UTF-8 转为字节数组，再委托给 [ByteArray.decodeBase64ToBytes]。
 */
fun String.decodeBase64ToBytes(): ByteArray =
    toByteArray(StandardCharsets.UTF_8).decodeBase64ToBytes()

/**
 * 将 Base64 编码的 [String] 解码，返回解码后的 UTF-8 字符串。
 * 先将字符串以 UTF-8 转为字节数组，再委托给 [ByteArray.decodeBase64ToString]。
 */
fun String.decodeBase64ToString(): String =
    toByteArray(StandardCharsets.UTF_8).decodeBase64ToString()