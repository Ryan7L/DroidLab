package com.ryan.wanandroid.common.core.wanpwd

import com.ryan.wanandroid.common.core.router.Param
import com.ryan.wanandroid.common.core.router.RouterMap
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.R

/**
 * 用户主页口令：内容中提取出纯数字的用户 id，点击后跳转到该用户的个人主页。
 *
 * 优化说明：
 * - Java 版专门写了一个 parse() 方法，把 mShowText / mBtnText / mRunnable
 *   三个可变字段挨个赋值，本质是在用命令式代码模拟"计算属性"。
 *   Kotlin 用主构造函数 + 属性初始化表达式，去掉了这层样板代码，
 *   userId 解析失败也不需要 try/catch，用 toIntOrNull() 一步到位。
 */
class UserPageWanPwd(content: String) : IWanPwd {

    /** 解析失败时保持和原逻辑一致，回退为 -1 */
    private val userId: Int = content.filter { it.isDigit() }.toIntOrNull() ?: -1

    override val action: () -> Unit = {
        RouterMap.USER_PAGE.navigation(Param("id", userId.toString()))
    }

    override val showText: String
        get() = ResUtils.getString(R.string.you_ve_discovered_a_mystery_user)

    override val btnText: String
        get() = ResUtils.getString(R.string.go_to_the_homepage)
}