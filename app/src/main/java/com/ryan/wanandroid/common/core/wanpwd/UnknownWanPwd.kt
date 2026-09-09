package com.ryan.wanandroid.common.core.wanpwd

import com.ryan.wanandroid.common.core.router.RouterMap
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.R

/**
 * 无法识别的口令，兜底跳转到设置页。
 *
 * 与 [AboutMeWanPwd] 同理，无状态，用 object 单例避免重复创建实例。
 */
object UnknownWanPwd : IWanPwd {

    override val action: () -> Unit = { RouterMap.SETTING.navigation() }

    override val showText: String
        get() = ResUtils.getString(R.string.you_ve_discovered_a_mysterious_password)

    override val btnText: String
        get() = ResUtils.getString(R.string.go_to_update)
}