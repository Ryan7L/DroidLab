package com.ryan.wanandroid.common.core.cdkey

/**
 * 激活码（CD-Key）算法契约。
 *
 * 具体的生成/校验算法通过反射动态加载（见 [CDKeyUtils]），
 * 这样可以把"算法长什么样"从主 APK 里抽离，起到一定的混淆/热替换效果——
 * 接口本身只关心"给定 userId 能生成一个 key"以及"给定 userId + key 能校验是否匹配"。
 */
interface CDKey {
    /** 根据用户 id 生成一个激活码 */
    fun create(userId: String): String

    /** 校验某个激活码是否是该用户合法的激活码 */
    fun check(userId: String, cdkey: String): Boolean
}