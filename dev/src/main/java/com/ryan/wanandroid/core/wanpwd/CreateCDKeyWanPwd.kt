package com.ryan.wanandroid.core.wanpwd

import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.copy
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.core.cdkey.CDKeyUtils
import com.ryan.dev.utils.session.UserSessionManager

/**
 * 生成激活码口令：仅限开发者账号使用，生成后自动复制到剪贴板。
 *
 * 优化说明：
 * - 三个互斥的前置条件（未登录 / 非开发者 / 正常流程）用 `when` 表达式
 *   一次性表达，比 Java 里三段 if + return 更紧凑，也更容易看出这是"三选一"。
 * - 用 `buildString {}` 替代手动 new StringBuilder().append()，
 *   本质上都是构建字符串，但 buildString 是表达式，可以直接赋值。
 */
class CreateCDKeyWanPwd(private val content: String) : IWanPwd {

    override val action: () -> Unit = {
        val id = UserSessionManager.get().wanId
        when {
            !UserSessionManager.get().isLoggedIn ->
                ToastMaker.showShort(ResUtils.getString(R.string.please_sign_in_to_use_this_feature))

            id.toString() != BuildConfig.DEVELOPER_ID ->
                ToastMaker.showShort(ResUtils.getString(R.string.this_feature_is_only_available_to_developer_accounts))

            else -> {
                val cdkey = CDKeyUtils.create(content)
                val text = buildString {
                    append(ResUtils.getString(R.string.this_is_an_activation_code_passcode))
                    append(BuildConfig.WANPWD_FORMAT.format(BuildConfig.WANPWD_TYPE_CDKEY, cdkey))
                    append(ResUtils.getString(R.string.open_the_most_beautiful_android_client_to_activate))
                }
                text.copy() // 复制到系统剪贴板（StringExtKt.copy 的 Kotlin 扩展函数写法）
                ToastMaker.showShort(ResUtils.getString(R.string.copied))
            }
        }
    }

    override val showText: String
        get() = ResUtils.getString(R.string.activation_code_generation_warning)

    override val btnText: String
        get() = ResUtils.getString(R.string.copy)
}