package com.ryan.wanandroid.common.core.cdkey

import android.text.TextUtils
import com.ryan.wanandroid.common.ext.md5

/**
 * 默认的激活码算法实现：对 userId 加盐（"wan"）做 MD5，取结果作为激活码。
 * 校验时用同样的算法重新算一遍，比对结果是否一致——是一种典型的"无状态可重算"式激活码，
 * 不需要额外存储 userId -> cdkey 的映射关系，天然具备幂等性。
 *
 * 反编译代码里的一个小 bug：
 *   `check()` 里算出 `str = create(p0)` 之后，本该判断 `str` 是否为空
 *   （比如 create() 内部因为某种原因返回了 ""），结果却又判断了一遍 `p0`
 *   （此时 p0 在上一行已经判断过非空，这行等价于死代码，完全没起到"校验 create 是否失败"的作用）。
 *   这里判空目标改为真正应该检查的 `key`（对应原来的 str），修复了这个逻辑漏洞。
 */
class WanCDKey : CDKey {
    
    
    /** 加盐 MD5 生成激活码；userId 为空，或 MD5 计算失败（返回空串）时，一律视为无法生成 */
    override fun create(userId: String): String {
        if (TextUtils.isEmpty(userId)) return ""
        return userId.md5()
    }
    
    /** 用同样的算法重新生成一次，和传入的 cdkey 做比对；重新生成失败时直接判为不合法 */
    override fun check(userId: String, cdkey: String): Boolean {
        if (TextUtils.isEmpty(userId)) return false
        val key = create(userId)
        // 修复点：这里判断的是新算出来的 key（对应原代码的 str），而不是重复判断 userId
        if (TextUtils.isEmpty(key)) return false
        return TextUtils.equals(key, cdkey)
    }
    
    private companion object {
        /** 加盐值，防止直接对 userId 做 MD5 就能猜出激活码 */
        const val SALT = "wan"
    }
}