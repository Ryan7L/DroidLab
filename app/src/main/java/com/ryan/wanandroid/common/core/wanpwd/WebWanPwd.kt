package com.ryan.wanandroid.common.core.wanpwd

import com.ryan.wanandroid.common.core.router.Router
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.R
import java.net.URLDecoder

/**
 * 网页链接口令：内容是 URL-encode 后的链接，点击后打开该网页。
 *
 * 优化说明：Java 版调用的 `URLDecoder.decode(content)` 是不带字符集参数的
 * 过时（deprecated）重载，行为依赖平台默认编码，存在跨平台不一致的隐患。
 * 这里顺手改为显式传入 "UTF-8"，修复这个潜在问题。
 */
class WebWanPwd(content: String) : IWanPwd {

    private val url: String = URLDecoder.decode(content, "UTF-8")

    override val action: () -> Unit = { Router.routeTo(url) }

    override val showText: String
        get() = ResUtils.getString(R.string.you_ve_found_a_link_to_a_web_page)

    override val btnText: String
        get() = ResUtils.getString(R.string.open)
}