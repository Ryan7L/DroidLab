package per.goweii.wanandroid.feature.mine.activity

import per.goweii.wanandroid.ui.adapter.FixedFragmentPagerAdapter
import android.content.Context
import android.view.View
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.core.config.SettingStore
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.web.policy.InterceptHost
import per.goweii.wanandroid.databinding.ActivityHostInterceptBinding
import per.goweii.wanandroid.feature.mine.adapter.HostInterceptAdapter
import per.goweii.wanandroid.feature.mine.adapter.HostInterruptFooterAdapter
import per.goweii.wanandroid.feature.mine.dialog.AddHostDialog
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.util.ScrollTopHelper

/**
 * 网页域名拦截白名单/黑名单管理页（纯 Activity + ViewPager2 视图分页：零 Fragment，保留完整左右跟手滑动切换）。
 */
class HostInterceptActivity :
    BaseBindingActivity<ActivityHostInterceptBinding>(ActivityHostInterceptBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private lateinit var whiteAdapter: HostInterceptAdapter
    private lateinit var blackAdapter: HostInterceptAdapter
    private val pageRecyclerViews = arrayOfNulls<RecyclerView>(2)

    private var tabMediator: TabLayoutMediator? = null
    private var lastClickTime: Long = 0L
    private var lastClickPos: Int = TAB_WHITE

    override fun initView(savedInstanceState: Bundle?) {
        supportFragmentManager.setFragmentResultListener(AddHostDialog.RESULT_KEY, this) { _, result ->
            val host = result.getString(AddHostDialog.ARG_RESULT_HOST).orEmpty().trim()
            if (host.isNotEmpty()) {
                val tab = result.getInt(AddHostDialog.ARG_TAB, TAB_WHITE)
                val target = if (tab == TAB_BLACK) blackAdapter else whiteAdapter
                target.add(InterceptHost(host, true))
            }
        }
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.btnAction.setOnClickListener { openAddHostDialog(binding.vp.currentItem) }

        whiteAdapter = createHostAdapter { whiteAdapter }.apply {
            submitList(SettingStore.getInstance().hostWhiteIntercept.toMutableList())
        }
        blackAdapter = createHostAdapter { blackAdapter }.apply {
            submitList(SettingStore.getInstance().hostBlackIntercept.toMutableList())
        }

        val whiteConcat = ConcatAdapter(whiteAdapter, HostInterruptFooterAdapter { openAddHostDialog(TAB_WHITE) })
        val blackConcat = ConcatAdapter(blackAdapter, HostInterruptFooterAdapter { openAddHostDialog(TAB_BLACK) })

        binding.vp.configureStandard()
        binding.vp.offscreenPageLimit = 1
        binding.vp.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemCount(): Int = 2
            override fun getItemViewType(position: Int): Int = position

            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val density = parent.resources.displayMetrics.density
                val hPad = (14f * density).toInt()
                val topPad = (12f * density).toInt()
                val bottomPad = (24f * density).toInt()
                val rv = RecyclerView(parent.context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    clipToPadding = false
                    overScrollMode = RecyclerView.OVER_SCROLL_NEVER
                    isVerticalScrollBarEnabled = false
                    setPadding(hPad, topPad, hPad, bottomPad)
                    layoutManager = LinearLayoutManager(context)
                    adapter = if (viewType == TAB_WHITE) whiteConcat else blackConcat
                }
                EdgeToEdgeUtils.applyContentInsets(rv)
                pageRecyclerViews[viewType] = rv
                return object : RecyclerView.ViewHolder(rv) {}
            }

            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = Unit
        }

        val titles = listOf(getString(R.string.whitelist), getString(R.string.blacklist))
        tabMediator = TabLayoutMediator(binding.tabLayout, binding.vp, true, UiMotion(this).enabled) { tab, position ->
            tab.text = titles[position]
        }.apply { attach() }

        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = Unit
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) {
                val now = System.currentTimeMillis()
                if (lastClickPos == tab.position && now - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                    pageRecyclerViews.getOrNull(tab.position)?.let(ScrollTopHelper::smoothScrollTop)
                }
                lastClickPos = tab.position
                lastClickTime = now
            }
        })
    }

    override fun onPause() {
        super.onPause()
        if (::whiteAdapter.isInitialized) {
            SettingStore.getInstance().hostWhiteIntercept = whiteAdapter.items.toList()
        }
        if (::blackAdapter.isInitialized) {
            SettingStore.getInstance().hostBlackIntercept = blackAdapter.items.toList()
        }
    }

    override fun onDestroy() {
        tabMediator?.detach()
        tabMediator = null
        pageRecyclerViews.fill(null)
        super.onDestroy()
    }

    private fun createHostAdapter(adapterProvider: () -> HostInterceptAdapter): HostInterceptAdapter =
        HostInterceptAdapter(
            onToggleEnable = { pos, enabled ->
                val target = adapterProvider()
                if (pos in target.items.indices) {
                    target.getItem(pos).enable = enabled
                }
            },
            onDelete = { pos ->
                val target = adapterProvider()
                if (pos in target.items.indices) {
                    target.removeAt(pos)
                }
            },
        )

    private fun openAddHostDialog(tabPosition: Int) {
        AddHostDialog.show(this, tabPosition)
    }

    companion object {
        private const val TAB_WHITE = 0
        private const val TAB_BLACK = 1

        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, HostInterceptActivity::class.java))
        }
    }
}
