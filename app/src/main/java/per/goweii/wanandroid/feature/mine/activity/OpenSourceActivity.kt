package per.goweii.wanandroid.feature.mine.activity

import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import android.content.Context
import androidx.recyclerview.widget.LinearLayoutManager
import android.content.Intent
import android.os.Bundle
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ActivityListPageBinding
import per.goweii.wanandroid.feature.mine.adapter.OpenSourceAdapter
import per.goweii.wanandroid.feature.mine.adapter.OpenProjectItem
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.util.configurePureScroll
import per.goweii.wanandroid.ui.util.setupLinearList

/**
 * 开源项目致谢列表页（M3 设计对齐版：同步当前真实依赖与版本号/协议元数据）。
 */
class OpenSourceActivity :
    BaseBindingActivity<ActivityListPageBinding>(ActivityListPageBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    override fun initView(savedInstanceState: Bundle?) {
        binding.tvTitle.setText(R.string.open_title)
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.srl.configurePureScroll()

        val adapter = OpenSourceAdapter { item ->
            UrlOpener.with(item.link)
                .title(item.project)
                .open(this)
        }
        binding.rv.setupLinearList(adapter)
        adapter.submitList(OPEN_PROJECTS)
        MultiStateHelper.toContent(binding.msv)
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, OpenSourceActivity::class.java))
        }

        private val OPEN_PROJECTS = listOf(
            OpenProjectItem(
                project = "Material Components for Android",
                description = "Google 官方 Material 3 组件库，提供 ColorScheme 动态语义色板与自适应控件。",
                link = "https://github.com/material-components/material-components-android",
                artifact = "com.google.android.material:material",
                version = "v1.14.0",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "Kotlinx Coroutines",
                description = "Kotlin 官方协程与 Flow 响应式流框架，驱动结构化并发与状态流管理。",
                link = "https://github.com/Kotlin/kotlinx.coroutines",
                artifact = "org.jetbrains.kotlinx:kotlinx-coroutines",
                version = "v1.11.0",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "Kotlinx Serialization",
                description = "Kotlin 官方编译期无反射 JSON 序列化与反序列化库。",
                link = "https://github.com/Kotlin/kotlinx.serialization",
                artifact = "org.jetbrains.kotlinx:kotlinx-serialization-json",
                version = "v1.13.0",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "AndroidX Room",
                description = "官方 SQLite 对象映射持久层，支撑本地搜索历史、稍后阅读与阅读记录存储。",
                link = "https://developer.android.com/jetpack/androidx/releases/room",
                artifact = "androidx.room:room-runtime",
                version = "v2.8.5",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "Retrofit 3",
                description = "类型安全的 Android / JVM RESTful 网络请求客户端，结合 kotlinx.serialization 转换器。",
                link = "https://github.com/square/retrofit",
                artifact = "com.squareup.retrofit2:retrofit",
                version = "v3.0.0",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "OkHttp 5",
                description = "高性能 HTTP / SSE 网络传输引擎与持久化 Cookie 会话管理基础。",
                link = "https://github.com/square/okhttp",
                artifact = "com.squareup.okhttp3:okhttp",
                version = "v5.5.1",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "Coil 3",
                description = "Kotlin-first 异步图片加载库，支持 OkHttp 网络层与 GIF 动图解码。",
                link = "https://github.com/coil-kt/coil",
                artifact = "io.coil-kt.coil3:coil",
                version = "v3.6.3",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "BaseRecyclerViewAdapterHelper 4",
                description = "高效 RecyclerView 列表适配器框架，内置 DiffUtil 增量更新与多类型视图分发。",
                link = "https://github.com/CymChad/BaseRecyclerViewAdapterHelper",
                artifact = "io.github.cymchad:BaseRecyclerViewAdapterHelper4",
                version = "v4.4.2",
                license = "MIT",
            ),
            OpenProjectItem(
                project = "SmartRefreshLayout",
                description = "支持自定义古诗词下拉刷新头与二楼联动效果的 Android 弹性滚动刷新框架。",
                link = "https://github.com/scwang90/SmartRefreshLayout",
                artifact = "com.scwang.smart:refresh-layout",
                version = "local",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "XXPermissions",
                description = "全版本适配的 Android 运行时权限与特殊权限申请框架。",
                link = "https://github.com/getActivity/XXPermissions",
                artifact = "com.github.getActivity:XXPermissions",
                version = "v28.3",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "FlexboxLayout",
                description = "Google 开源的弹性流式布局，用于搜索热词与知识体系分类标签展示。",
                link = "https://github.com/google/flexbox-layout",
                artifact = "com.google.android.flexbox:flexbox",
                version = "v3.0.0",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "Banner",
                description = "基于 ViewPager2 的 Android 轮播图控件。",
                link = "https://github.com/youth5201314/banner",
                artifact = "io.github.youth5201314:banner",
                version = "v2.2.3",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "jsoup",
                description = "HTML 解析与正文清洗引擎，支撑站内沉浸式阅读器模式。",
                link = "https://github.com/jhy/jsoup",
                artifact = "org.jsoup:jsoup",
                version = "v1.24.1",
                license = "MIT",
            ),
            OpenProjectItem(
                project = "XLog",
                description = "轻量、可扩展的 Android 分级日志输出框架。",
                link = "https://github.com/elvishew/xLog",
                artifact = "com.elvishew:xlog",
                version = "v1.11.1",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "RoundedImageView",
                description = "支持圆角、椭圆与圆形裁剪的高性能 ImageView。",
                link = "https://github.com/vinc3m1/RoundedImageView",
                artifact = "com.makeramen:roundedimageview",
                version = "v2.3.0",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "RevealLayout & HeartView",
                description = "圆形揭示动画切换布局与收藏心形微交互控件。",
                link = "https://github.com/goweii/RevealLayout",
                artifact = "com.github.goweii:RevealLayout",
                version = "v1.3.4",
                license = "Apache-2.0",
            ),
            OpenProjectItem(
                project = "Codex & Ponyo",
                description = "二维码扫描编解码组件与本地崩溃捕获工具集。",
                link = "https://github.com/goweii",
                artifact = "per.goweii.codex / ponyo",
                version = "v1.0.0",
                license = "Apache-2.0",
            ),
        )
    }
}
