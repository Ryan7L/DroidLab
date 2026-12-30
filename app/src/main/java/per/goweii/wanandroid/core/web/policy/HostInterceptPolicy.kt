package per.goweii.wanandroid.core.web.policy

import android.content.Context
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.runtime.AppManager
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * 网页域名拦截规则条目。
 *
 * @property host 域名主机名（匹配时会自动去空白并转小写）。
 * @property enabled 是否在当前运行快照中生效。
 */
data class HostRule(
    val host: String,
    val enabled: Boolean = true,
)

/**
 * Host 拦截策略工具类（线程安全）。
 *
 * 支持三种模式：
 * - [TYPE_NOTHING]：不拦截任何域名；
 * - [TYPE_ONLY_WHITE]：仅允许已启用的白名单域名，其余全部拦截；
 * - [TYPE_INTERCEPT_BLACK]：拦截已启用的黑名单域名，其余放行。
 *
 * 运行时通过不可变 Set 快照提供 O(1)、大小写不敏感查询；未调用 [updateRules] 前默认使用内置名单。
 */
object HostInterceptPolicy {

    /** 不拦截任何域名 */
    const val TYPE_NOTHING = 0

    /** 仅允许加载白名单中的域名，其余全部拦截 */
    const val TYPE_ONLY_WHITE = 1

    /** 拦截黑名单中的域名，其余放行 */
    const val TYPE_INTERCEPT_BLACK = 2

    private val interceptType = AtomicInteger(TYPE_NOTHING)

    /** 仅存储已启用且小写化后的运行时名单；为 `null` 时回退到内置默认名单。 */
    private val enabledWhiteHosts = AtomicReference<Set<String>?>(null)
    private val enabledBlackHosts = AtomicReference<Set<String>?>(null)

    /** 获取拦截模式对应的本地化展示名称，未知模式返回空串。 */
    @JvmStatic
    @JvmOverloads
    fun getName(type: Int, context: Context = AppManager.app): String = when (type) {
        TYPE_NOTHING -> context.getString(R.string.do_not_intercept)
        TYPE_ONLY_WHITE -> context.getString(R.string.whitelist_only)
        TYPE_INTERCEPT_BLACK -> context.getString(R.string.block_blacklists)
        else -> ""
    }

    /** 返回当前生效的拦截模式常量（[TYPE_NOTHING] / [TYPE_ONLY_WHITE] / [TYPE_INTERCEPT_BLACK]）。 */
    @JvmStatic
    fun getInterceptType(): Int = interceptType.get()

    /** 切换当前生效的拦截模式，立即对后续导航生效。 */
    @JvmStatic
    fun setInterceptType(type: Int) {
        interceptType.set(type)
    }

    /**
     * 更新运行时生效的域名白名单/黑名单快照（仅保留已启用条目并统一小写化）。
     * 传入 `null` 表示保持对应名单不变。
     */
    @JvmStatic
    @JvmOverloads
    fun updateRules(
        whiteRules: List<HostRule>? = null,
        blackRules: List<HostRule>? = null,
    ) {
        whiteRules?.let { rules ->
            enabledWhiteHosts.set(
                rules.asSequence()
                    .filter { it.enabled && it.host.isNotBlank() }
                    .map { it.host.trim().lowercase() }
                    .toSet(),
            )
        }
        blackRules?.let { rules ->
            enabledBlackHosts.set(
                rules.asSequence()
                    .filter { it.enabled && it.host.isNotBlank() }
                    .map { it.host.trim().lowercase() }
                    .toSet(),
            )
        }
    }

    /**
     * 根据当前拦截模式判断指定 [host] 是否应当被拦截。
     */
    @JvmStatic
    fun shouldIntercept(host: String?): Boolean = when (interceptType.get()) {
        TYPE_ONLY_WHITE -> !isWhiteHost(host)
        TYPE_INTERCEPT_BLACK -> isBlackHost(host)
        else -> false
    }

    /** 判断 [host] 是否命中当前生效的白名单（空白或 `null` 视为未命中）。 */
    @JvmStatic
    fun isWhiteHost(host: String?): Boolean {
        val normalizedHost = host?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        val activeHosts = enabledWhiteHosts.get() ?: WHITE_HOST_SET
        return normalizedHost in activeHosts
    }

    /** 判断 [host] 是否命中当前生效的黑名单（空白或 `null` 视为未命中）。 */
    @JvmStatic
    fun isBlackHost(host: String?): Boolean {
        val normalizedHost = host?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return false
        val activeHosts = enabledBlackHosts.get() ?: BLACK_HOST_SET
        return normalizedHost in activeHosts
    }

    /** 默认白名单域名数组（初始化设置项时使用） */
    @JvmField
    val WHITE_HOST = arrayOf(
        "wanandroid.com", "www.wanandroid.com", "study.163.com", "juejin.cn", "www.jianshu.com",
        "mp.weixin.qq.com", "blog.csdn.net", "github.com", "gitee.com",
        "www.oschina.net", "developers.google.cn", "developer.android.com",
        "stackoverflow.com", "www.androidweekly.cn", "hm.baidu.com", "www.github.com",
        "www.csdn.net", "toutiao.io", "segmentfault.com", "www.androiddevtools.cn",
        "developers.googleblog.cn", "gank.io", "a.codekk.com", "xiaozhuanlan.com",
        "www.androidos.net.cn", "design.1sters.com", "leetcode.com", "dl.google.com",
        "jcenter.bintray.com", "mvnrepository.com", "maven.aliyun.com",
        "tech.meituan.com", "joyrun.github.io", "kaolamobile.github.io",
        "tech.youzan.com", "zhuanlan.zhihu.com", "www.apkbus.com",
        "www.chinagdg.com", "www.v2ex.com", "bbs.51cto.com", "www.cnblogs.com",
        "www.ruanyifeng.com", "hukai.me", "droidyue.com", "kymjs.com",
        "weishu.me", "gityuan.com", "www.gcssloop.com", "www.wjdiankong.cn",
        "hencoder.com", "www.jowanxu.top", "guolei1130.github.io", "yifeng.studio",
        "prototypez.github.io", "www.androidperformance.com", "toughcoder.net",
        "wl9739.github.io", "www.androidblog.cn", "yrom.net", "kaedea.com",
        "yifeiyuan.me", "pqpo.me", "yutiantina.github.io", "blog.imallen.wang",
        "wossoneri.github.io", "www.iconfont.cn", "tinypng.com",
        "translate.google.cn", "www.pdfpai.com", "ezgif.com", "www.aigei.com",
        "www.imooc.com", "www.jikexueyuan.com", "ke.qq.com", "www.maiziedu.com",
        "mooc.study.163.com", "www.nowcoder.com", "luo.apkbus.com",
        "mars.apkbus.com", "gitbook.cn", "androidxref.com", "www.upyun.com",
        "www.bmob.cn", "fir.im", "www.rongcloud.cn", "www.easemob.com",
        "www.xfyun.cn", "www.faceplusplus.com.cn", "www.qiniu.com",
        "www.pgyer.com", "bugly.qq.com", "developer.baidu.com", "www.juhe.cn",
        "dev.mi.com", "www.jiguang.cn", "tutucloud.com", "xg.qq.com",
        "www.umeng.com", "readhub.me", "wwv.cyzone.cn", "36kr.com",
        "www.pingwest.com", "sspai.com", "www.pmtown.com", "www.zhaopin.com",
        "www.lagou.com", "cn.100offer.com", "www.neitui.me", "www.zhipin.com",
        "jiagu.360.cn", "dun.163.com", "www.ijiami.cn", "pay.weixin.qq.com",
        "open.alipay.com", "developer.huawei.com", "push.baidu.com",
        "sharesdk.mob.com", "mobile.umeng.com", "lbs.amap.com", "lbsyun.baidu.com",
        "lbs.qq.com", "cloud.tencent.com", "cloud.baidu.com",
        "baichuan.taobao.com", "leancloud.cn", "x5.tencent.com",
        "baozoumanhua.com", "www.chuangkit.com", "unsplash.com", "iconstore.co",
        "www.uplabs.com", "www.lottiefiles.com", "cn.data.cmcm.com",
        "mtj.baidu.com", "qmuiteam.com", "dev.360.cn", "tucao.qq.com",
        "docs.qq.com", "yuque.com", "flutter.link", "www.beian.miit.gov.cn",
        "www.baidu.com", "www.google.com", "www.sogou.com", "www.so.com",
        "cn.bing.com", "weixin.sogou.com", "sug.so.360.cn",
    )

    /** 默认黑名单域名数组 */
    @JvmField
    val BLACK_HOST = arrayOf(
        "www.taobao.com",
        "www.jd.com",
        "yun.tuisnake.com",
    )

    val WHITE_HOST_SET: Set<String> by lazy { WHITE_HOST.map { it.lowercase() }.toHashSet() }
    val BLACK_HOST_SET: Set<String> by lazy { BLACK_HOST.map { it.lowercase() }.toHashSet() }
}
