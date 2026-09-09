package com.ryan.wanandroid.common.core.wanpwd

import com.ryan.wanandroid.common.core.router.RouterMap
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.R

/**
 * "关于作者"口令。
 *
 * 优化说明：该实现没有任何构造参数、也没有内部状态，Java 版每次解析到这种口令
 * 都会 `new` 一个新实例，属于不必要的对象分配。Kotlin 用 `object` 声明为单例，
 * 全局只创建一次，后续复用即可。
 */
object AboutMeWanPwd : IWanPwd {

    override val action: () -> Unit = { RouterMap.ABOUT_ME.navigation() }

    // 用 get() 计算属性而不是在构造时就求值，保证每次取到的都是当前语言环境下的最新文案
    override val showText: String
        get() = ResUtils.getString(R.string.let_s_have_a_cup_of_coffee)

    override val btnText: String
        get() = ResUtils.getString(R.string.go_for_a_treat)
}