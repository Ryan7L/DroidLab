package com.ryan.wanandroid.core.wanpwd

import com.ryan.dev.utils.session.UserSessionManager
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.core.cdkey.CDKeyUtils

/**
 * 激活码口令：校验内容是否为合法激活码，合法则写入本地并提示成功。
 *
 * 优化说明：用 `if/else` 表达式替代 Java 里"提前 return + 逐层 if"的写法，
 * 逻辑结构不变，但少了一次方法级别的提前退出，阅读时更容易看清所有分支。
 */
class CDKeyWanPwd(private val content: String) : IWanPwd {

    override val action: () -> Unit = {
        if (!UserSessionManager.get().isLoggedIn) {
            ToastMaker.showShort(ResUtils.getString(R.string.please_sign_in_first))
        } else {
            val id = UserSessionManager.get().wanId
            if (CDKeyUtils.check(id.toString(), content)) {
                CDKeyUtils.set(content)
                ToastMaker.showShort(ResUtils.getString(R.string.the_activation_was_successful))
            } else {
                ToastMaker.showShort(ResUtils.getString(R.string.the_activation_code_is_invalid))
            }
        }
    }

    override val showText: String
        get() = ResUtils.getString(R.string.you_ve_found_an_activation_code)

    override val btnText: String
        get() = ResUtils.getString(R.string.activate)
}