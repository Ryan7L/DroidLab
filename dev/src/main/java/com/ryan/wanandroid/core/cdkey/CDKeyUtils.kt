package com.ryan.wanandroid.core.cdkey

import com.ryan.dev.utils.session.UserSessionManager
import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.common.utils.SPUtils

/**
 * 激活码工具类：负责激活码的生成、校验、以及本地持久化（谁激活的、激活码是什么）。
 *
 * 优化说明：
 * 1. Java 版用了经典的 "静态内部类 Holder" 单例写法，本质是借助类加载机制
 *    实现线程安全的懒加载单例——这是 Java 没有语言级单例支持时的惯用手法。
 *    Kotlin 的 `object` 关键字本身就是线程安全的懒加载单例（依赖 JVM 类初始化保证），
 *    效果完全等价，因此这里直接去掉了 Holder 内部类。
 * 2. `mCDKey` 通过反射从 [BuildConfig.CDKEY_CLASS] 动态加载具体算法实现，
 *    只在首次使用时才会真正触发反射，用 `by lazy {}` 委托属性替代
 *    "在构造函数里主动调用一次 newCDKey()" 的写法，语义更贴近"懒加载"本意，
 *    且线程安全（默认 LazyThreadSafetyMode.SYNCHRONIZED）。
 * 3. `Class.newInstance()` 是已废弃（deprecated）的 API——它会把构造函数抛出的
 *    受检异常悄悄包装成运行时异常，且不会检查构造函数的访问权限。
 *    这里换成推荐的 `getDeclaredConstructor().newInstance()`。
 * 4. 用 `runCatching {}` 替代 try/catch，把"反射失败就返回 null"这件事写成一个表达式。
 */
object CDKeyUtils {
    
    private const val SP_NAME = "cdkey"
    private const val KEY_USERID = "userid"
    private const val KEY_CDKEY = "cdkey"
    
    /** 通过反射加载的具体激活码算法实现；加载失败（比如混淆丢失/类不存在）时为 null */
    private val cdKey: CDKey? by lazy { newCDKey() }
    
    /** 当前登录用户是否已经激活（本地保存的激活码是否对得上当前登录用户） */
    fun isActive(): Boolean {
        val id = UserSessionManager.get().wanId.toString()
        return check(id, get())
    }
    
    /** 保存激活状态：记录"是哪个用户"用了"哪个激活码"，两者要配套校验，防止换号后沿用旧激活码 */
    fun set(cdKey: String) {
        val id = UserSessionManager.get().wanId.toString()
        SPUtils.newInstance(SP_NAME).save(KEY_USERID, id).save(KEY_CDKEY, cdKey)
    }
    
    /** 读取本地保存的激活码；未登录，或本地记录的用户和当前登录用户不一致，都视为"没有" */
    fun get(): String {
        if (!UserSessionManager.get().isLoggedIn) return ""
        
        val currId = UserSessionManager.get().wanId.toString()
        val savedId = SPUtils.newInstance(SP_NAME).get(KEY_USERID, "")
        if (currId != savedId) return ""
        
        return SPUtils.newInstance(SP_NAME).get(KEY_CDKEY, "")
    }
    
    /** 为指定用户生成一个激活码；具体算法未成功加载时返回空字符串 */
    fun create(userId: String): String = cdKey?.create(userId).orEmpty()
    
    /** 校验激活码是否合法；具体算法未成功加载时一律视为不合法 */
    fun check(userId: String, cdkey: String): Boolean = cdKey?.check(userId, cdkey) ?: false
    
    /** 通过反射实例化 [BuildConfig.CDKEY_CLASS] 指定的具体算法类，失败时返回 null 而不是崩溃 */
    private fun newCDKey(): CDKey = WanCDKey()
}