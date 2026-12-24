package per.goweii.wanandroid.feature.home.adapter

import android.content.Context
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.youth.banner.Banner
import com.youth.banner.BannerConfig
import com.youth.banner.Transformer
import com.youth.banner.loader.ImageLoaderInterface
import per.goweii.wanandroid.domain.model.wan.BannerModel
import per.goweii.wanandroid.core.util.display.DisplayInfoUtils
import per.goweii.wanandroid.core.image.ImageLoader
import kotlin.math.min

/**
 * 首页轮播图 Header 适配器（搭配 `ConcatAdapter` 与 BRVAH 4 `ArticleListAdapter` 组合，
 * 100% 保留原版 16:9 尺寸、`CIRCLE_INDICATOR_TITLE_INSIDE` 与 5 秒自动轮播样式）。
 */
class HomeBannerHeaderAdapter(
    private val onBannerClick: (BannerModel) -> Unit,
) : RecyclerView.Adapter<HomeBannerHeaderAdapter.BannerViewHolder>() {

    private var banners: List<BannerModel> = emptyList()
    private var visible: Boolean = false
    private var autoPlayEnabled: Boolean = true
    private var bannerView: Banner? = null

    fun submitBanners(items: List<BannerModel>, show: Boolean) {
        val wasVisible = itemCount > 0
        val willBeVisible = show && items.isNotEmpty()
        val dataChanged = banners != items
        banners = items
        visible = show

        when {
            !wasVisible && willBeVisible -> notifyItemInserted(0)
            wasVisible && !willBeVisible -> {
                bannerView?.stopAutoPlay()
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
        banner.isAutoPlay(enabled)
        if (enabled && itemCount > 0) {
            banner.startAutoPlay()
        } else {
            banner.stopAutoPlay()
        }
    }

    fun release() {
        bannerView?.stopAutoPlay()
        bannerView = null
    }

    override fun getItemCount(): Int = if (visible && banners.isNotEmpty()) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BannerViewHolder {
        val context = parent.context
        val banner = Banner(context).apply {
            val screenWidth = DisplayInfoUtils.getInstance().widthPixels
            val screenHeight = DisplayInfoUtils.getInstance().heightPixels
            val height = (min(screenWidth, screenHeight) * (9f / 16f)).toInt()
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)
            setImageLoader(object : ImageLoaderInterface<ImageView> {
                override fun createImageView(ctx: Context): ImageView = ImageView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }

                override fun displayImage(ctx: Context, path: Any, imageView: ImageView) {
                    imageView.scaleType = ImageView.ScaleType.FIT_XY
                    if (path is BannerModel) {
                        ImageLoader.banner(imageView, path.imgUrl)
                    }
                }
            })
            setIndicatorGravity(BannerConfig.CENTER)
            setBannerStyle(BannerConfig.CIRCLE_INDICATOR_TITLE_INSIDE)
            setBannerAnimation(Transformer.Default)
            setDelayTime(5000)
            setOnBannerListener { position ->
                banners.getOrNull(position)?.let(onBannerClick)
            }
        }
        bannerView = banner
        return BannerViewHolder(banner)
    }

    override fun onBindViewHolder(holder: BannerViewHolder, position: Int) {
        bannerView = holder.banner
        bindBannerData(holder.banner)
    }

    private fun bindBannerData(banner: Banner) {
        if (banners.isEmpty()) return
        banner.setImages(banners)
        banner.setBannerTitles(banners.map { it.title })
        banner.isAutoPlay(autoPlayEnabled)
        banner.start()
        if (!autoPlayEnabled) {
            banner.stopAutoPlay()
        }
    }

    class BannerViewHolder(val banner: Banner) : RecyclerView.ViewHolder(banner)
}
