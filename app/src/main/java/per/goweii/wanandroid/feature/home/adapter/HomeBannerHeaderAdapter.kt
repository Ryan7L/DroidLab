package per.goweii.wanandroid.feature.home.adapter

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.youth.banner.Banner
import com.youth.banner.adapter.BannerImageAdapter
import com.youth.banner.holder.BannerImageHolder
import com.youth.banner.indicator.CircleIndicator
import com.youth.banner.listener.OnPageChangeListener
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.domain.model.wan.BannerModel
import per.goweii.wanandroid.ui.widget.NestedScrollableHost
import kotlin.math.min

/**
 * 首页轮播图 Header 适配器（M3 16dp 圆角卡片版，搭配 `ConcatAdapter` 与共享 [per.goweii.wanandroid.ui.adapter.ArticleAdapter] 组合）。
 *
 * 保留 16:9 比例、5 秒自动轮播与双源轮播点击路由，采用 M3 描边圆角卡片 + 底部渐变遮罩标题栏 +
 * 右侧圆点指示器，并通过 [NestedScrollableHost] 避免与外层 `ViewPager2` 的同向滑动冲突。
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
        val dm = context.resources.displayMetrics
        val screenWidth = dm.widthPixels
        val screenHeight = dm.heightPixels
        val horizontalMargin = dp(context, 14f)
        val cardWidth = (min(screenWidth, screenHeight) - horizontalMargin * 2).coerceAtLeast(1)
        val height = (cardWidth * (9f / 16f)).toInt()
        
        val indicator = CircleIndicator(context)
        val titleView = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        val titleBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            background = ContextCompat.getDrawable(context, R.drawable.bg_banner_scrim)
            setPadding(dp(context, 14f), dp(context, 18f), dp(context, 14f), dp(context, 10f))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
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
                    setMargins(dp(context, 10f), 0, 0, 0)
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
            setIndicatorNormalColor(0x88FFFFFF.toInt())
            setIndicatorSelectedColor(Color.WHITE)
            setIndicatorNormalWidth(dp(context, 6f))
            setIndicatorSelectedWidth(dp(context, 8f))
            setIndicatorSpace(dp(context, 6f))
            setLoopTime(5000)
            setOnBannerListener { data, _ -> data?.let(onBannerClick) }
            addOnPageChangeListener(object : OnPageChangeListener {
                override fun onPageScrolled(
                    position: Int,
                    positionOffset: Float,
                    positionOffsetPixels: Int
                ) = Unit
                
                override fun onPageSelected(position: Int) {
                    bannerTitleView?.text = banners.getOrNull(position)?.title.orEmpty()
                }
                
                override fun onPageScrollStateChanged(state: Int) = Unit
            })
        }
        bannerView = banner
        bannerTitleView = titleView
        
        val host = NestedScrollableHost(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            addView(banner)
            addView(titleBar)
        }
        
        val card = MaterialCardView(context).apply {
            layoutParams =
                RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height).apply {
                    setMargins(horizontalMargin, dp(context, 6f), horizontalMargin, dp(context, 6f))
                }
            radius = dp(context, 16f).toFloat()
            cardElevation = 0f
            strokeWidth = dp(context, 1f).coerceAtLeast(1)
            strokeColor = context.themeColor(com.google.android.material.R.attr.colorOutlineVariant)
            setCardBackgroundColor(context.themeColor(com.google.android.material.R.attr.colorSurfaceContainerHigh))
            addView(host)
        }
        
        return BannerViewHolder(card, banner)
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
        itemView: MaterialCardView,
        val banner: Banner<BannerModel, BannerModelAdapter>,
    ) : RecyclerView.ViewHolder(itemView)
    
    class BannerModelAdapter : BannerImageAdapter<BannerModel>(emptyList()) {
        override fun onBindView(
            holder: BannerImageHolder,
            data: BannerModel,
            position: Int,
            size: Int
        ) {
            holder.imageView.scaleType = ImageView.ScaleType.CENTER_CROP
            ImageLoader.banner(holder.imageView, data.imgUrl)
        }
    }
    
    private companion object {
        fun dp(context: Context, value: Float): Int =
            (context.resources.displayMetrics.density * value + 0.5f).toInt()
    }
}
