package com.ryan.devdroid.core.wanpwd

import android.text.TextUtils
import com.ryan.wanandroid.utils.utils.coder.MD5Coder

/**
 * WanAndroid CDKey 实现
 * 通过对 userId 加盐 MD5 生成 CDKey，并提供校验功能
 *
 * @author CuiZhen
 * @date 2020/1/1
 * GitHub: https://github.com/goweii
 */
class WanCDKey : CDKey {

    /**
     * 生成 CDKey
     * 将 userId 与固定盐值 "wan" 进行 MD5 编码
     *
     * @param userId 用户ID，不能为空
     * @return 生成的 CDKey，若 userId 为空或编码失败则返回空字符串
     */
    override fun create(userId: String): String {
        if (TextUtils.isEmpty(userId)) return ""
        val encoded = MD5Coder.encode(userId, "wan")
        if (TextUtils.isEmpty(encoded)) return ""
        return encoded
    }

    /**
     * 校验 CDKey 是否合法
     * 对 userId 重新生成 CDKey 后与传入的 cdkey 比对
     *
     * @param userId 用户ID，不能为空
     * @param cdkey  待校验的 CDKey
     * @return true=校验通过，false=校验失败
     */
    override fun check(userId: String, cdkey: String): Boolean {
        if (TextUtils.isEmpty(userId)) return false
        val generated = create(userId)
        if (TextUtils.isEmpty(generated)) return false
        return TextUtils.equals(generated, cdkey)
    }
}