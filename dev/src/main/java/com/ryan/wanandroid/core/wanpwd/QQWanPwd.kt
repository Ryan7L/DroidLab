package com.ryan.wanandroid.core.wanpwd

import com.ryan.wanandroid.common.utils.AppContextHolder
import com.ryan.wanandroid.common.utils.AppManager
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.utils.AppOpenUtils

/**
 * QQ 号口令：内容中混杂着非数字字符，需要先提取出纯数字的 QQ 号，
 * 点击按钮后打开 QQ 会话窗口。
 *
 * 优化说明：
 * - QQ 号在构造时就能确定，直接用 `private val` 常量属性保存，
 *   不必像 Java 那样每次调用 getRunnable() 时都重新过滤一遍字符串。
 * - 用 `content.filter { it.isDigit() }` 替代手写 for 循环 + StringBuilder，
 *   一行表达清楚"保留所有数字字符"的意图。
 */
class QQWanPwd(content: String) : IWanPwd {

    /** 从原始内容中提取出的纯数字 QQ 号 */
    private val qq: String = content.filter { it.isDigit() }

    override val action: () -> Unit = {
        if (AppManager.isInstall("com.tencent.mobileqq")) {
            AppOpenUtils.openQQChat(AppContextHolder.applicationContext, qq)
        }
    }

    override val showText: String
        get() =  String.format(ResUtils.getString(R.string.you_have_found_a_qq_number), qq)

    override val btnText: String
        get() = ResUtils.getString(R.string.add_friends)
}