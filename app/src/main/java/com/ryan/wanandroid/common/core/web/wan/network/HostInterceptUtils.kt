package com.ryan.wanandroid.common.core.web.wan.network

import android.text.TextUtils
import com.ryan.wanandroid.common.core.web.wan.network.HostInterceptUtils.BLACK_HOST
import com.ryan.wanandroid.common.core.web.wan.network.HostInterceptUtils.TYPE_INTERCEPT_BLACK
import com.ryan.wanandroid.common.core.web.wan.network.HostInterceptUtils.TYPE_NOTHING
import com.ryan.wanandroid.common.core.web.wan.network.HostInterceptUtils.TYPE_ONLY_WHITE
import com.ryan.wanandroid.common.core.web.wan.network.HostInterceptUtils.WHITE_HOST
import com.ryan.wanandroid.common.core.web.wan.network.HostInterceptUtils.WHITE_HOST_SET
import com.ryan.wanandroid.common.core.web.wan.network.HostInterceptUtils.isWhiteHost
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.utils.SettingUtils

/**
 * Host 拦截策略工具类。
 *
 * 用于管理 WebView 加载过程中的域名拦截策略,支持三种模式:
 * 1. 不拦截([TYPE_NOTHING])
 * 2. 仅允许白名单内的域名([TYPE_ONLY_WHITE])
 * 3. 拦截黑名单内的域名([TYPE_INTERCEPT_BLACK])
 *
 * 同时内置了一份默认的白名单/黑名单域名数据,供业务初始化设置项时使用。
 *
 * @author CuiZhen
 * @date 2019/9/4
 * GitHub: https://github.com/goweii
 */
object HostInterceptUtils {
    
    /** 不拦截任何域名 */
    const val TYPE_NOTHING = 0
    
    /** 仅允许加载白名单中的域名,其余全部拦截 */
    const val TYPE_ONLY_WHITE = 1
    
    /** 拦截黑名单中的域名,其余放行 */
    const val TYPE_INTERCEPT_BLACK = 2
    
    /**
     * 根据拦截类型获取对应的展示名称(用于设置页面的文案展示)。
     *
     * 使用 `when` 表达式直接作为返回值,比 Java 中先声明变量再逐个赋值的写法更简洁;
     * 未匹配到任何分支时统一走 `else` 返回空字符串,避免调用方处理 null。
     *
     * @param type 拦截类型,取值为 [TYPE_NOTHING] / [TYPE_ONLY_WHITE] / [TYPE_INTERCEPT_BLACK]
     * @return 对应的本地化展示名称,类型不合法时返回空字符串
     */
    fun getName(type: Int): String {
        return when (type) {
            TYPE_NOTHING -> ResUtils.getString(R.string.do_not_intercept)
            TYPE_ONLY_WHITE -> ResUtils.getString(R.string.whitelist_only)
            TYPE_INTERCEPT_BLACK -> ResUtils.getString(R.string.block_blacklists)
            else -> ""
        }
    }
    
    /**
     * 判断指定 host 是否在白名单中且已启用。
     *
     * 注意:这里查询的是用户在设置中动态维护的白名单列表
     * (来自 [SettingUtils],而非下方的默认静态数组 [WHITE_HOST]),
     * 该列表通常条目不多,直接线性遍历(`find`)即可,无需额外建索引结构。
     *
     * 若该方法被高频调用(例如每次页面跳转都会触发)且列表条目较多,
     * 建议在列表变化时同步维护一个 `Map<String, Boolean>` 缓存,
     * 将查询复杂度从 O(n) 降为 O(1)。
     *
     * @param host 待判断的域名,例如 "www.wanandroid.com"
     * @return true 表示命中白名单且已启用;host 为空或未命中则返回 false
     */
    fun isWhiteHost(host: String?): Boolean {
        if (host.isNullOrEmpty()) return false
        val list = SettingUtils.getInstance().hostWhiteIntercept
        return list.find { TextUtils.equals(it.host, host) }?.isEnable ?: false
    }
    
    /**
     * 判断指定 host 是否在黑名单中且已启用。
     * 逻辑与 [isWhiteHost] 完全对称,详见其注释。
     *
     * @param host 待判断的域名
     * @return true 表示命中黑名单且已启用;host 为空或未命中则返回 false
     */
    fun isBlackHost(host: String?): Boolean {
        if (host.isNullOrEmpty()) return false
        val list = SettingUtils.getInstance().hostBlackIntercept
        return list.find { TextUtils.equals(it.host, host) }?.isEnable ?: false
    }
    
    /**
     * 默认白名单域名数组(应用首次初始化时,用于预置到用户的白名单设置中)。
     *
     * 内容涵盖:技术社区/博客、开发文档、开源托管、图床/工具站、
     * 第三方 SDK 官网(推送/统计/支付/地图等)、常见搜索引擎等。
     *
     * 使用 `arrayOf` 而非 `List`,是为了和原 Java 数组的用法保持一致
     * (通常只在"初始化默认设置"时被遍历一次性写入 SettingUtils,
     * 并非运行时高频查找场景)。若后续有代码需要频繁做 contains() 判断,
     * 建议改为 `Set`(见下方 [WHITE_HOST_SET] 的说明)。
     */
    @JvmField
    val WHITE_HOST = arrayOf(
        "www.wanandroid.com", "study.163.com", "juejin.cn", "www.jianshu.com",
        "mp.weixin.qq.com", "blog.csdn.net", "github.com", "gitee.com",
        "www.oschina.net", "developers.google.cn", "stackoverflow.com",
        "www.androidweekly.cn", "hm.baidu.com", "www.github.com", "www.csdn.net",
        "toutiao.io", "segmentfault.com", "www.androiddevtools.cn",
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
        "cn.bing.com", "weixin.sogou.com", "sug.so.360.cn"
    )
    
    /**
     * 默认黑名单域名数组(应用首次初始化时,用于预置到用户的黑名单设置中)。
     * 主要是一些电商类站点,不适合在 App 内 WebView 中直接打开。
     */
    @JvmField
    val BLACK_HOST = arrayOf(
        "www.taobao.com",
        "www.jd.com",
        "yun.tuisnake.com"
    )
    
    /**
     * [WHITE_HOST] 的 Set 版本,用于运行时需要频繁判断
     * "某个 host 是否属于默认白名单" 的场景。
     *
     * 使用 `by lazy` 实现懒加载 + 线程安全的单次初始化:
     * - 只有第一次被访问时才会执行 `toHashSet()` 转换,避免不必要的启动开销;
     * - `LazyThreadSafetyMode` 默认是 SYNCHRONIZED,多线程下也只会初始化一次。
     *
     * 相比每次都对 [WHITE_HOST] 数组做线性 `contains()` 查找(O(n)),
     * Set 的 `contains()` 是 O(1),当数组条目较多(如本例 140+ 条)时性能提升明显。
     */
    val WHITE_HOST_SET: Set<String> by lazy { WHITE_HOST.toHashSet() }
    
    /** [BLACK_HOST] 的 Set 版本,原理同 [WHITE_HOST_SET]。 */
    val BLACK_HOST_SET: Set<String> by lazy { BLACK_HOST.toHashSet() }
}
