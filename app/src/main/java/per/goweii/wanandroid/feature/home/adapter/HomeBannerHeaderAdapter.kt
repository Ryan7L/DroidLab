package per.goweii.wanandroid.feature.home.adapter

import android.content.Context
import android.graphics.Color
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.youth.banner.Banner
import com.youth.banner.adapter.BannerImageAdapter
import com.youth.banner.holder.BannerImageHolder
import com.youth.banner.indicator.CircleIndicator
import com.youth.banner.listener.OnPageChangeListener
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.util.display.DisplayInfoUtils
import per.goweii.wanandroid.domain.model.wan.BannerModel
import per.goweii.wanandroid.ui.widget.NestedScrollableHost
import kotlin.math.min

/**
 * 首页轮播图 Header 适配器（搭配 `ConcatAdapter` 与 BRVAH 4 `ArticleListAdapter` 组合）。
 *
 * Banner 2.x（`io.github.youth5201314:banner`）版：保留原版 16:9 尺寸、底部半透明标题栏 +
 * 右侧圆点指示器与 5 秒自动轮播样式（对应旧版 `CIRCLE_INDICATOR_TITLE_INSIDE`），
 * 并通过 [NestedScrollableHost] 解决与外层 `ViewPager2` 的同向滑动冲突。
 */
class HomeBannerHeaderAdapter(
    private val onBannerClick: (BannerModel) -> Unit,
) : RecyclerView.Adapter<HomeBannerHeaderAdapter.BannerViewHolder>() {

    private var banners: List<BannerModel> = emptyList()
    private var visible: Boolean = false
    private var autoPlayEnabled: Boolean = true
    private var bannerView: Banner<BannerModel, BannerModelAdapter>? = null
    private var bannerTitleView: TextView? = null

    fun submitBanners(items: List<BannerModel>, show: Boolean) {
        val wasVisible = itemCount > 0
        val willBeVisible = show && items.isNotEmpty()
        val dataChanged = banners != items
        banners = items
        visible = show

        when {
            !wasVisible && willBeVisible -> notifyItemInserted(0)
            wasVisible && !willBeVisible -> {
                bannerView?.stop()
                notifyItemRemoved(0)
            }

            wasVisible && dataChanged -> {
                bannerView?.let(::bindBannerData) ?: notifyItemChanged(0)
            }
        }
    }

    fun setAutoPlay(enabled: Boolean) {
        autoPlayEnabled = enabled
        val banner = bannerView ?: return
        banner.isAutoLoop(enabled)
        if (enabled && itemCount > 0) {
            banner.start()
        } else {
            banner.stop()
        }
    }

    fun release() {
        bannerView?.stop()
        bannerView = null
        bannerTitleView = null
    }

    override fun getItemCount(): Int = if (visible && banners.isNotEmpty()) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BannerViewHolder {
        val context = parent.context
        val screenWidth = DisplayInfoUtils.getInstance().widthPixels
        val screenHeight = DisplayInfoUtils.getInstance().heightPixels
        val height = (min(screenWidth, screenHeight) * (9f / 16f)).toInt()

        // 对齐旧 Banner 1.4.10 的 CIRCLE_INDICATOR_TITLE_INSIDE 样式：
        // 底部 40dp 半透明标题栏（#44000000）+ 左侧白色标题 + 右侧圆点指示器。
        val indicator = CircleIndicator(context).also { indicator ->
            indicator.indicatorConfig.apply {
                normalWidth = screenWidth / 80
                selectedWidth = screenWidth / 80
                normalColor = 0x88FFFFFF.toInt()
                selectedColor = 0x77000000.toInt()
                indicatorSpace = dp(context, 10f)
            }
        }
        val titleView = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 10f), 0, 0, 0)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.MARQUEE
            isFocusable = true
            isFocusableInTouchMode = true
            marqueeRepeatLimit = -1
        }
        val titleBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0x44000000)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 40f),
                Gravity.BOTTOM,
            )
            addView(titleView)
            addView(
                indicator,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setMargins(dp(context, 10f), 0, dp(context, 10f), 0)
                },
            )
        }

        val bannerAdapter = BannerModelAdapter()
        val banner = Banner<BannerModel, BannerModelAdapter>(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setAdapter(bannerAdapter)
            setIndicator(indicator, false)
            setLoopTime(5000)
            setOnBannerListener { data, _ -> data?.let(onBannerClick) }
            addOnPageChangeListener(object : OnPageChangeListener {
                override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
                }

                override fun onPageSelected(position: Int) {
                    bannerTitleView?.text = banners.getOrNull(position)?.title ?: ""
                }

                override fun onPageScrollStateChanged(state: Int) {
                }
            })
        }
        bannerView = banner
        bannerTitleView = titleView
        val host = NestedScrollableHost(context).apply {
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)
            addView(banner)
            addView(titleBar)
        }
        return BannerViewHolder(host, banner)
    }

    override fun onBindViewHolder(holder: BannerViewHolder, position: Int) {
        bannerView = holder.banner
        bindBannerData(holder.banner)
    }

    private fun bindBannerData(banner: Banner<BannerModel, BannerModelAdapter>) {
        if (banners.isEmpty()) return
        bannerTitleView?.text = banners.first().title
        banner.isAutoLoop(autoPlayEnabled)
        banner.setDatas(banners)
        if (!autoPlayEnabled) {
            banner.stop()
        }
    }

    class BannerViewHolder(
        itemView: NestedScrollableHost,
        val banner: Banner<BannerModel, BannerModelAdapter>,
    ) : RecyclerView.ViewHolder(itemView)

    class BannerModelAdapter : BannerImageAdapter<BannerModel>(emptyList()) {
        override fun onBindView(holder: BannerImageHolder, data: BannerModel, position: Int, size: Int) {
            holder.imageView.scaleType = ImageView.ScaleType.FIT_XY
            ImageLoader.banner(holder.imageView, data.imgUrl)
        }
    }

    private companion object {
        fun dp(context: Context, value: Float): Int =
            (context.resources.displayMetrics.density * value + 0.5f).toInt()
    }
}