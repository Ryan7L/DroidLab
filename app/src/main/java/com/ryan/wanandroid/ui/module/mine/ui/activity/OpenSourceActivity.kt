package com.ryan.wanandroid.ui.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityOpenBinding
import com.ryan.wanandroid.model.model.OpenSourceModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils

/**
 * 开源项目页面
 *
 */
class OpenSourceActivity : BaseMvvmActivity() {
    override val vb: ActivityOpenBinding by viewBinding(ActivityOpenBinding::inflate)
    override val vm: BaseViewModel by viewModels()

    private lateinit var mAdapter: BaseQuickAdapter<OpenSourceModel, BaseViewHolder>

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, OpenSourceActivity::class.java))
        }
    }


    override fun initViews() {
        vb.rv.layoutManager = LinearLayoutManager(this)
        mAdapter = object : BaseQuickAdapter<OpenSourceModel, BaseViewHolder>(R.layout.rv_item_open) {
            override fun convert(helper: BaseViewHolder, item: OpenSourceModel) {
                helper.setText(R.id.tv_project, item.project)
                if (TextUtils.isEmpty(item.desc)) {
                    helper.setGone(R.id.tv_description, false)
                } else {
                    helper.setGone(R.id.tv_description, true)
                    helper.setText(R.id.tv_description, item.desc)
                }
            }
        }
        mAdapter.setOnItemClickListener { _, _, position ->
            mAdapter.getItem(position)?.let { item ->
                UrlOpenUtils.Companion.with(item.link).title(item.project).open(this)
            }
        }
        vb.rv.adapter = mAdapter
    }

    override fun loadData() {
        MultiStateUtils.Companion.toLoading(vb.msv)
        val list = listOf(
            OpenSourceModel(
                "goweii/RxHttp",
                "对RxJava2+Retrofit2+OkHttp3的封装",
                "https://github.com/goweii/RxHttp"
            ),
            OpenSourceModel(
                "goweii/SwipeBack",
                "Android Activity滑动返回。支持4个方向，支持下层Activity联动和自定义动效",
                "https://github.com/goweii/SwipeBack"
            ),
            OpenSourceModel(
                "goweii/LazyFragment",
                "懒加载Fragment，提供可见和隐藏的回调，支持在ViewPager中多重嵌套，支持support和androidx",
                "https://github.com/goweii/LazyFragment"
            ),
            OpenSourceModel(
                "goweii/ActionBarEx",
                "高拓展高自定义性ActionBar，完美替代Android系统默认",
                "https://github.com/goweii/ActionBarEx"
            ),
            OpenSourceModel(
                "goweii/AnyLayer",
                "用于替代Android自带Dialog和PopupWindow",
                "https://github.com/goweii/AnyLayer"
            ),
            OpenSourceModel(
                "goweii/AnyDialog",
                "Android高定制性，高易用性Dialog。",
                "https://github.com/goweii/AnyDialog"
            ),
            OpenSourceModel(
                "goweii/VisualEffect",
                "Used to achieve visual effects in Android, such as Gaussian blur, mosaic, watermark, etc.",
                "https://github.com/goweii/VisualEffect"
            ),
            OpenSourceModel(
                "goweii/RevealLayout",
                "揭示效果布局，可以指定2个子布局，以圆形揭示效果切换选中状态",
                "https://github.com/goweii/RevealLayout"
            ),
            OpenSourceModel(
                "goweii/PercentImageView",
                "自由指定宽高比的ImageView",
                "https://github.com/goweii/PercentImageView"
            ),
            OpenSourceModel(
                "goweii/Blurred",
                "Android高斯模糊库",
                "https://github.com/goweii/Blurred"
            ),
            OpenSourceModel(
                "goweii/AnyPermission",
                "Android权限申请（运行时权限、未知应用安装权限、悬浮窗权限、显示通知和访问通知权限）",
                "https://github.com/goweii/AnyPermission"
            ),
            OpenSourceModel(
                "goweii/KeyboardCompat",
                "Android软键盘兼容库，支持开启关闭监听和EditText获取焦点时布局上移",
                "https://github.com/goweii/KeyboardCompat"
            ),
            OpenSourceModel(
                "JakeWharton/butterknife",
                "Bind Android views and callbacks to fields and methods.",
                "https://github.com/JakeWharton/butterknife"
            ),
            OpenSourceModel(
                "greenrobot/EventBus",
                "Event bus for Android and Java that simplifies communication between Activities, Fragments, Threads, Services, etc. Less code, better quality.",
                "https://github.com/greenrobot/EventBus"
            ),
            OpenSourceModel(
                "google/gson",
                "A Java serialization/deserialization library to convert Java Objects into JSON and back",
                "https://github.com/google/gson"
            ),
            OpenSourceModel(
                "franmontiel/PersistentCookieJar",
                "A persistent CookieJar implementation for OkHttp 3 based on SharedPreferences.",
                "https://github.com/franmontiel/PersistentCookieJar"
            ),
            OpenSourceModel(
                "bumptech/glide",
                "An image loading and caching library for Android focused on smooth scrolling",
                "https://github.com/bumptech/glide"
            ),
            OpenSourceModel(
                "CymChad/BaseRecyclerViewAdapterHelper",
                "BRVAH:Powerful and flexible RecyclerAdapter",
                "https://github.com/CymChad/BaseRecyclerViewAdapterHelper"
            ),
            OpenSourceModel(
                "scwang90/SmartRefreshLayout",
                "下拉刷新、上拉加载、二级刷新、淘宝二楼、RefreshLayout、OverScroll，Android智能下拉刷新框架，支持越界回弹、越界拖动，具有极强的扩展性，集成了几十种炫酷的Header和 Footer。",
                "https://github.com/scwang90/SmartRefreshLayout"
            ),
            OpenSourceModel(
                "vinc3m1/RoundedImageView",
                "A fast ImageView that supports rounded corners, ovals, and circles.",
                "https://github.com/vinc3m1/RoundedImageView"
            ),
            OpenSourceModel(
                "hdodenhof/CircleImageView",
                "A circular ImageView for Android",
                "https://github.com/hdodenhof/CircleImageView"
            ),
            OpenSourceModel(
                "hackware1993/MagicIndicator",
                "A powerful, customizable and extensible ViewPager indicator framework. As the best alternative of ViewPagerIndicator, TabLayout and PagerSlidingTabStrip —— 强大、可定制、易扩展的 ViewPager 指示器框架。是ViewPagerIndicator、TabLayout、PagerSlidingTabStrip的最佳替代品。支持角标，更支持在非ViewPager场景下使用（使用hide()、show()切换Fragment或使用setVisibility切换FrameLayout里的View等）",
                "https://github.com/hackware1993/MagicIndicator"
            ),
            OpenSourceModel(
                "chrisbanes/PhotoView",
                "Implementation of ImageView for Android that supports zooming, by various touch gestures.",
                "https://github.com/chrisbanes/PhotoView"
            ),
            OpenSourceModel(
                "zhanghai/MaterialProgressBar",
                "Material Design ProgressBar with consistent appearance",
                "https://github.com/zhanghai/MaterialProgressBar"
            ),
            OpenSourceModel(
                "google/flexbox-layout",
                "Flexbox for Android",
                "https://github.com/google/flexbox-layout"
            ),
            OpenSourceModel(
                "youth5201314/banner",
                "Android广告图片轮播控件，支持无限循环和多种主题，可以灵活设置轮播样式、动画、轮播和切换时间、位置、图片加载框架等！",
                "https://github.com/youth5201314/banner"
            ),
            OpenSourceModel(
                "Kennyc1012/MultiStateView",
                "Android View that displays different content based on its state",
                "https://github.com/Kennyc1012/MultiStateView"
            ),
            OpenSourceModel(
                "JakeWharton/DiskLruCache",
                "Java implementation of a Disk-based LRU cache which specifically targets Android compatibility.",
                "https://github.com/JakeWharton/DiskLruCache"
            ),
            OpenSourceModel(
                "daimajia/AndroidSwipeLayout",
                "The Most Powerful Swipe Layout!",
                "https://github.com/daimajia/AndroidSwipeLayout"
            )
        )
        mAdapter.setNewData(list)
        MultiStateUtils.Companion.toContent(vb.msv)
    }
}