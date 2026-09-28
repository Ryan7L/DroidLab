package com.ryan.wanandroid.feature.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.MultiStateUtils
import com.ryan.wanandroid.common.utils.UrlOpenUtils
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.databinding.ActivityOpenBinding
import com.ryan.wanandroid.model.OpenEntity

class OpenActivity : BaseMvvmActivity() {
    override val vb: ActivityOpenBinding by viewBinding(ActivityOpenBinding::inflate)
    override val vm: BaseViewModel by viewModels()

    private lateinit var mAdapter: BaseQuickAdapter<OpenEntity, BaseViewHolder>

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, OpenActivity::class.java))
        }
    }


    override fun initViews() {
        vb.rv.layoutManager = LinearLayoutManager(this)
        mAdapter = object : BaseQuickAdapter<OpenEntity, BaseViewHolder>(R.layout.rv_item_open) {
            override fun convert(helper: BaseViewHolder, item: OpenEntity) {
                helper.setText(R.id.tv_project, item.project)
                if (TextUtils.isEmpty(item.description)) {
                    helper.setGone(R.id.tv_description, false)
                } else {
                    helper.setGone(R.id.tv_description, true)
                    helper.setText(R.id.tv_description, item.description)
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
            OpenEntity(
                "goweii/RxHttp",
                getString(R.string.desc_rxhttp),
                "https://github.com/goweii/RxHttp"
            ),
            OpenEntity(
                "goweii/SwipeBack",
                getString(R.string.desc_swipe_back),
                "https://github.com/goweii/SwipeBack"
            ),
            OpenEntity(
                "goweii/LazyFragment",
                getString(R.string.desc_lazy_fragment),
                "https://github.com/goweii/LazyFragment"
            ),
            OpenEntity(
                "goweii/ActionBarEx",
                getString(R.string.desc_action_bar_ex),
                "https://github.com/goweii/ActionBarEx"
            ),
            OpenEntity(
                "goweii/AnyLayer",
                getString(R.string.desc_any_layer),
                "https://github.com/goweii/AnyLayer"
            ),
            OpenEntity(
                "goweii/AnyDialog",
                getString(R.string.desc_any_dialog),
                "https://github.com/goweii/AnyDialog"
            ),
            OpenEntity(
                "goweii/VisualEffect",
                "Used to achieve visual effects in Android, such as Gaussian blur, mosaic, watermark, etc.",
                "https://github.com/goweii/VisualEffect"
            ),
            OpenEntity(
                "goweii/RevealLayout",
                getString(R.string.desc_reveal_layout),
                "https://github.com/goweii/RevealLayout"
            ),
            OpenEntity(
                "goweii/PercentImageView",
                getString(R.string.desc_percent_image_view),
                "https://github.com/goweii/PercentImageView"
            ),
            OpenEntity("goweii/Blurred", getString(R.string.desc_blurred), "https://github.com/goweii/Blurred"),
            OpenEntity(
                "goweii/AnyPermission",
                getString(R.string.desc_any_permission),
                "https://github.com/goweii/AnyPermission"
            ),
            OpenEntity(
                "goweii/KeyboardCompat",
                getString(R.string.desc_keyboard_compat),
                "https://github.com/goweii/KeyboardCompat"
            ),
            OpenEntity(
                "JakeWharton/butterknife",
                "Bind Android views and callbacks to fields and methods.",
                "https://github.com/JakeWharton/butterknife"
            ),
            OpenEntity(
                "greenrobot/EventBus",
                "Event bus for Android and Java that simplifies communication between Activities, Fragments, Threads, Services, etc. Less code, better quality.",
                "https://github.com/greenrobot/EventBus"
            ),
            OpenEntity(
                "google/gson",
                "A Java serialization/deserialization library to convert Java Objects into JSON and back",
                "https://github.com/google/gson"
            ),
            OpenEntity(
                "franmontiel/PersistentCookieJar",
                "A persistent CookieJar implementation for OkHttp 3 based on SharedPreferences.",
                "https://github.com/franmontiel/PersistentCookieJar"
            ),
            OpenEntity(
                "bumptech/glide",
                "An image loading and caching library for Android focused on smooth scrolling",
                "https://github.com/bumptech/glide"
            ),
            OpenEntity(
                "CymChad/BaseRecyclerViewAdapterHelper",
                "BRVAH:Powerful and flexible RecyclerAdapter",
                "https://github.com/CymChad/BaseRecyclerViewAdapterHelper"
            ),
            OpenEntity(
                "scwang90/SmartRefreshLayout",
                getString(R.string.desc_smart_refresh_layout),
                "https://github.com/scwang90/SmartRefreshLayout"
            ),
            OpenEntity(
                "vinc3m1/RoundedImageView",
                "A fast ImageView that supports rounded corners, ovals, and circles.",
                "https://github.com/vinc3m1/RoundedImageView"
            ),
            OpenEntity(
                "hdodenhof/CircleImageView",
                "A circular ImageView for Android",
                "https://github.com/hdodenhof/CircleImageView"
            ),
            OpenEntity(
                "hackware1993/MagicIndicator",
                "A powerful, customizable and extensible ViewPager indicator framework. As the best alternative of ViewPagerIndicator, TabLayout and PagerSlidingTabStrip —— 强大、可定制、易扩展的 ViewPager 指示器框架。是ViewPagerIndicator、TabLayout、PagerSlidingTabStrip的最佳替代品。支持角标，更支持在非ViewPager场景下使用（使用hide()、show()切换Fragment或使用setVisibility切换FrameLayout里的View等）",
                "https://github.com/hackware1993/MagicIndicator"
            ),
            OpenEntity(
                "chrisbanes/PhotoView",
                "Implementation of ImageView for Android that supports zooming, by various touch gestures.",
                "https://github.com/chrisbanes/PhotoView"
            ),
            OpenEntity(
                "zhanghai/MaterialProgressBar",
                "Material Design ProgressBar with consistent appearance",
                "https://github.com/zhanghai/MaterialProgressBar"
            ),
            OpenEntity(
                "google/flexbox-layout",
                "Flexbox for Android",
                "https://github.com/google/flexbox-layout"
            ),
            OpenEntity(
                "youth5201314/banner",
                getString(R.string.desc_banner),
                "https://github.com/youth5201314/banner"
            ),
            OpenEntity(
                "Kennyc1012/MultiStateView",
                "Android View that displays different content based on its state",
                "https://github.com/Kennyc1012/MultiStateView"
            ),
            OpenEntity(
                "JakeWharton/DiskLruCache",
                "Java implementation of a Disk-based LRU cache which specifically targets Android compatibility.",
                "https://github.com/JakeWharton/DiskLruCache"
            ),
            OpenEntity(
                "daimajia/AndroidSwipeLayout",
                "The Most Powerful Swipe Layout!",
                "https://github.com/daimajia/AndroidSwipeLayout"
            )
        )
        mAdapter.setNewData(list)
        MultiStateUtils.Companion.toContent(vb.msv)
    }
}