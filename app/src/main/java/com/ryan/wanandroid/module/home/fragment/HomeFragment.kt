package com.ryan.wanandroid.module.home.fragment

import android.animation.Animator
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.toColorInt
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseViewHolder
import com.chad.library.adapter.base.entity.MultiItemEntity
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.glide.GlideHelper
import com.ryan.droidlab.core.glide.transformation.BlurTransformation
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.ColorUtils
import com.ryan.droidlab.utils.ResUtils
import com.ryan.droidlab.utils.display.DisplayInfoUtils
import com.ryan.droidlab.utils.listener.OnClickListener2
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentHomeBinding
import com.ryan.wanandroid.event.BannerAutoSwitchEnableEvent
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.HomeActionBarEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.SettingChangeEvent
import com.ryan.wanandroid.module.book.fragment.BookFragment
import com.ryan.wanandroid.module.home.activity.SearchActivity
import com.ryan.wanandroid.module.home.model.BannerBean
import com.ryan.wanandroid.module.home.presenter.HomePresenter
import com.ryan.wanandroid.module.home.view.HomeView
import com.ryan.wanandroid.module.main.activity.ScanActivity
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.dialog.WebDialog
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.ConfigBean
import com.ryan.wanandroid.module.main.model.RecommendBean
import com.ryan.wanandroid.module.main.utils.BottomDrawerViewOutlineProvider
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.DarkModeUtils
import com.ryan.wanandroid.utils.ImageLoader
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RecommendManager
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.router.Router
import com.ryan.wanandroid.widget.CollectView
import com.ryan.wanandroid.widget.refresh.ShiciRefreshHeader
import com.ryan.wanandroid.widget.refresh.SimpleOnMultiListener
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.youth.banner.Banner
import com.youth.banner.BannerConfig
import com.youth.banner.Transformer
import com.youth.banner.loader.ImageLoaderInterface
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import per.goweii.anylayer.Layer
import per.goweii.cropimageview.CropImageView
import per.goweii.statusbarcompat.utils.LuminanceUtils

class HomeFragment : BaseFragment<HomePresenter, FragmentHomeBinding>(), RvScrollTopUtils.ScrollTop,
    HomeView {

    companion object {
        private const val PAGE_START = 0

        @JvmStatic
        fun create() = HomeFragment()
    }

    private var mBanner: Banner? = null
    private lateinit var mAdapter: ArticleAdapter

    private var currPage = PAGE_START
    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private var mBannerDatas: MutableList<Any> = mutableListOf()
    private var mWebDialog: WebDialog? = null

    private var bookFragment: BookFragment? = null
    private var onBackPressedCallback: OnBackPressedCallback? = null
    private var secondFloorOutlineProvider: BottomDrawerViewOutlineProvider? = null
    private var abcAnim: Animator? = null

    // region EventBus
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (isDetached) return
        if (event.articleId == -1) return
        mAdapter.forEach(object : ArticleAdapter.ArticleForEach {
            override fun forEach(dataPos: Int, adapterPos: Int, bean: ArticleBean): Boolean {
                if (bean.id == event.articleId) {
                    if (bean.isCollect != event.isCollect) {
                        bean.isCollect = event.isCollect
                        mAdapter.notifyItemChanged(adapterPos)
                    }
                    if (mWebDialog != null) {
                        mAdapter.notifyItemChanged(adapterPos)
                    }
                    return true
                }
                return false
            }
        })
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onSettingChangeEvent(event: SettingChangeEvent) {
        if (isDetached) return
        if (event.isShowTopChanged) {
            if (SettingUtils.getInstance().isShowTop) {
                presenter.getTopArticleList(true)
            } else {
                removeTopItems()
            }
        }
        if (event.isShowBannerChanged) {
            createHeaderBanner()
            if (SettingUtils.getInstance().isShowBanner) {
                presenter.getBanner()
            }
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onLoginEvent(event: LoginEvent) {
        if (isDetached) return
        if (event.isLogin) {
            if (SettingUtils.getInstance().isShowTop) {
                presenter.getTopArticleList(true)
            }
            currPage = PAGE_START
            presenter.getArticleList(currPage, true)
        } else {
            mAdapter.notifyAllUnCollect()
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    fun onHomeActionBarEvent(event: HomeActionBarEvent) {
        event.removeSticky()
        updateActionBarByConfig(event)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCloseSecondFloorEvent(event: CloseSecondFloorEvent) {
        binding.dl.open(300)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onBannerAutoSwitchEnableEvent(event: BannerAutoSwitchEnableEvent) {
        val banner = mBanner ?: return
        if (event.isEnable) {
            if (binding.dl.isOpened()) {
                banner.isAutoPlay(true)
                banner.startAutoPlay()
            }
        } else {
            banner.isAutoPlay(false)
            banner.stopAutoPlay()
        }
    }

    // endregion

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentHomeBinding.inflate(inflater, container, false)

    override fun initPresenter() = HomePresenter()

    override fun initView() {
        binding.abc.setOnRightIconClickListener { _ ->
            SearchActivity.start(requireContext())
        }
        binding.abc.setOnLeftIconClickListener { _ ->
            activity?.let { ScanActivity.start(it) }
        }

        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener {
                currPage = PAGE_START
                if (SettingUtils.getInstance().isShowBanner) presenter.getBanner()
                if (SettingUtils.getInstance().isShowTop) presenter.getTopArticleList(true)
                presenter.getArticleList(currPage, true)
            }
        }

        initSecondFloor()

        binding.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener({
                presenter.getArticleList(currPage, false)
            }, binding.rv)
            setOnItemChildViewClickListener(object : ArticleAdapter.OnItemChildViewClickListener {
                override fun onCollectClick(helper: BaseViewHolder, v: CollectView, position: Int) {
                    val item = mAdapter.getArticleItem(position) ?: return
                    if (v.isChecked) {
                        presenter.collect(item, v)
                    } else {
                        presenter.uncollect(item, v)
                    }
                }
            })
        }

        createHeaderBanner()
        binding.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) { loadData() }
    }

    private fun initSecondFloor() {
        val activity = activity ?: return
        val shiciRefreshHeader = binding.srl.refreshHeader as? ShiciRefreshHeader
        shiciRefreshHeader?.setColor(ResUtils.getThemeColor(activity, R.attr.colorOnMainOrSurface))

        val existingFragment = childFragmentManager.findFragmentByTag(BookFragment::class.java.name)
        bookFragment = if (existingFragment == null) {
            BookFragment().also { bf ->
                childFragmentManager.beginTransaction()
                    .add(R.id.fl_dl_second_floor, bf, BookFragment::class.java.name)
                    .commitAllowingStateLoss()
            }
        } else {
            existingFragment as BookFragment
        }

        onBackPressedCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                binding.dl.open(300)
            }
        }
        activity.onBackPressedDispatcher.addCallback(onBackPressedCallback!!)

        val bottomBar = activity.window.decorView.findViewById<View>(R.id.fl_bottom_bar)

        binding.flDlSecondFloor.setPadding(0, 0, 0, binding.dl.getCloseHeight())
        binding.ivSecondFloorBackground.apply {
            autoMoveDuration = 20_000
            smoothMoveAnimDuration = 0
            cropScale = 1.3f
            cropType = CropImageView.CropType.CENTER
        }

        binding.vDlContentMask.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                binding.dl.open(300)
            }
        })

        binding.dl.apply {
            setEnable(true)
            setDraggable(false)
            onClosed {
                onBackPressedCallback?.isEnabled = true
                binding.vDlContentMask.isClickable = true
                setDraggable(true)
                binding.ivSecondFloorBackground.setAutoMove(true)
                mBanner?.apply { isAutoPlay(false); stopAutoPlay() }
            }
            onOpened {
                onBackPressedCallback?.isEnabled = false
                binding.vDlContentMask.isClickable = false
                setDraggable(false)
                bookFragment?.let {
                    childFragmentManager.beginTransaction().hide(it).commitAllowingStateLoss()
                }
                binding.ivSecondFloorBackground.setAutoMove(false)
                mBanner?.apply { isAutoPlay(true); startAutoPlay() }
            }
            onDragStart {
                mBanner?.apply { isAutoPlay(false); stopAutoPlay() }
            }
            onDragEnd { }
        }

        secondFloorOutlineProvider = BottomDrawerViewOutlineProvider(
            ResUtils.getDimens(R.dimen.round_radius)
        ).also { it.setToView(binding.flDlContent) }

        binding.dl.onDragging { f ->
            bottomBar.translationY = bottomBar.height * f
            binding.flDlSecondFloor.alpha = f
            val minScale = 0.95f
            val s = minScale + f * (1f - minScale)
            binding.flDlSecondFloor.apply {
                pivotX = width * 0.5f
                pivotY = height * 0f
                scaleX = s
                scaleY = s
            }
            secondFloorOutlineProvider?.updateFaction(f)
            binding.ivSecondFloorBackground.cropScale = 1.3f + (1f - f) * (1f - 1.3f)
            if (abcAnim?.isRunning != true) {
                binding.abc.translationY = -binding.abc.height * f
            }
            val fromFaction = 0.6f
            if (f < fromFaction) {
                binding.srl.alpha = 1f
                binding.vDlContentMask.alpha = 0f
                binding.vDlContentHandle.alpha = 0f
            } else {
                val fa = (f - fromFaction) / (1 - fromFaction)
                binding.vDlContentMask.alpha = fa
                binding.vDlContentHandle.alpha = fa
            }
            binding.srl.visibility = if (f == 1f) View.INVISIBLE else View.VISIBLE
        }

        binding.srl.setOnMultiListener(object : SimpleOnMultiListener() {
            private var isSecondFloor = false

            override fun onHeaderMoving(
                header: RefreshHeader,
                isDragging: Boolean,
                percent: Float,
                offset: Int,
                headerHeight: Int,
                maxDragHeight: Int
            ) {
                super.onHeaderMoving(
                    header, isDragging, percent, offset, headerHeight, maxDragHeight
                )
                val secondPercent = 1.5f
                if (!isDragging) return
                if (percent > secondPercent) {
                    if (!isSecondFloor) {
                        isSecondFloor = true
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            binding.srl.performHapticFeedback(HapticFeedbackConstants.GESTURE_START)
                        } else {
                            binding.srl.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        }
                        abcAnim?.cancel()
                        abcAnim = ObjectAnimator.ofFloat(
                            binding.abc,
                            "translationY",
                            binding.abc.translationY,
                            -binding.abc.height.toFloat()
                        ).also { it.start() }
                        shiciRefreshHeader?.setTextAndHideIcon(getString(R.string.release_into_the_book_tutorial))
                    }
                } else {
                    if (isSecondFloor) {
                        isSecondFloor = false
                        abcAnim?.cancel()
                        abcAnim = ObjectAnimator.ofFloat(
                            binding.abc, "translationY", binding.abc.translationY, 0f
                        ).also { it.start() }
                        shiciRefreshHeader?.restoreToCurrState()
                    }
                }
            }

            override fun onHeaderReleased(
                header: RefreshHeader, headerHeight: Int, maxDragHeight: Int
            ) {
                super.onHeaderReleased(header, headerHeight, maxDragHeight)
                if (!isSecondFloor) return
                isSecondFloor = false
                abcAnim?.cancel()
                abcAnim = ObjectAnimator.ofFloat(
                    binding.abc,
                    "translationY",
                    binding.abc.translationY,
                    -binding.abc.height.toFloat()
                ).apply {
                    duration = 300
                    start()
                }
                binding.srl.apply {
                    closeHeaderOrFooter()
                    finishRefresh()
                }
                binding.dl.close(300)
                bookFragment?.let {
                    childFragmentManager.beginTransaction().show(it).commitAllowingStateLoss()
                }
            }

            override fun onStateChanged(
                refreshLayout: RefreshLayout, oldState: RefreshState, newState: RefreshState
            ) {
            }
        })
    }

    private fun showWebDialog(position: Int) {
        mWebDialog = WebDialog.create(context, null, mAdapter.articleData, position).apply {
            setOnPageChangedListener(object : WebDialog.OnPageChangedListener {
                override fun onPageChanged(pos: Int, data: ArticleBean) {
                    val headerCount = mAdapter.headerLayoutCount
                    var currItemPos =
                        mAdapter.data.indexOfFirst { it is ArticleBean && it.id == data.id }
                            .takeIf { it >= 0 }?.let { it + headerCount } ?: 0
                    currItemPos = currItemPos.coerceIn(0, mAdapter.itemCount - 1)
                    binding.rv.smoothScrollToPosition(currItemPos)
                }
            })
            addOnDismissListener(object : Layer.OnDismissListener {
                override fun onPreDismiss(layer: Layer) {}
                override fun onPostDismiss(layer: Layer) {
                    mWebDialog = null
                }
            })
            show()
        }
    }

    override fun loadData() {
        val configBean: ConfigBean = ConfigUtils.getInstance().config
        val event = if (configBean.isEnableAtNow) {
            HomeActionBarEvent(
                configBean.homeTitle,
                configBean.actionBarBgColor,
                configBean.actionBarBgImageUrl,
                configBean.secondFloorBgImageUrl,
                configBean.secondFloorBgImageBlurPercent
            )
        } else {
            HomeActionBarEvent()
        }
        updateActionBarByConfig(event)
        MultiStateUtils.toLoading(binding.msv)
        if (SettingUtils.getInstance().isShowBanner) presenter.getBanner()
        if (SettingUtils.getInstance().isShowTop) presenter.getTopArticleList(false)
        currPage = PAGE_START
        presenter.getArticleList(currPage, false)
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (!isFirstVisible) binding.abc.refreshStatusBarMode()
        if (mBanner != null && binding.dl.isOpened()) {
            mBanner?.apply { isAutoPlay(true); startAutoPlay() }
        }
    }

    override fun onStop() {
        super.onStop()
        binding.dl.open(0)
    }

    override fun onInvisible() {
        super.onInvisible()
        mBanner?.apply { isAutoPlay(false); stopAutoPlay() }
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    private fun createHeaderBanner() {
        if (mBanner == null && context != null) {
            mBanner = Banner(context).apply {
                val screenWidth = DisplayInfoUtils.getInstance().widthPixels
                val screenHeight = DisplayInfoUtils.getInstance().heightPixels
                val height = (minOf(screenWidth, screenHeight) * (9f / 16f)).toInt()
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height)
                setImageLoader(object : ImageLoaderInterface<ImageView> {
                    override fun createImageView(context: Context) = ImageView(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }

                    override fun displayImage(context: Context, data: Any, imageView: ImageView) {
                        imageView.scaleType = ImageView.ScaleType.FIT_XY
                        when (data) {
                            is BannerBean -> ImageLoader.banner(imageView, data.imagePath)
                            is RecommendBean.BannerBean -> ImageLoader.banner(imageView, data.url)
                        }
                    }
                })
                setIndicatorGravity(BannerConfig.CENTER)
                setBannerStyle(BannerConfig.CIRCLE_INDICATOR_TITLE_INSIDE)
                setBannerAnimation(Transformer.Default)
                startAutoPlay()
                setDelayTime(5000)
                setOnBannerListener { position ->
                    when (val obj = mBannerDatas[position]) {
                        is BannerBean -> UrlOpenUtils.with(obj.url).title(obj.title).open(context)
                        is RecommendBean.BannerBean -> Router.routeTo(obj.route)
                    }
                }
            }
            mAdapter.addHeaderView(mBanner, 0)
        }
        mBanner?.visibility =
            if (SettingUtils.getInstance().isShowBanner) View.VISIBLE else View.GONE
    }

    private fun removeTopItems() {
        val list = mAdapter.articleData
        var from = -1
        var count = 0
        for (i in list.indices) {
            val bean = list[i]
            if (from < 0) {
                if (bean.isTop) from = i
            }
            if (from >= 0) {
                if (!bean.isTop) break
                count++
            }
        }
        if (from >= 0) {
            repeat(count) { mAdapter.remove(from) }
        }
    }

    // region HomeView callbacks

    override fun getBannerSuccess(code: Int, data: List<BannerBean>) {
        mBannerDatas.clear()
        val recommendBean = RecommendManager.getInstance().bean
        recommendBean?.bannerList?.let { mBannerDatas.addAll(it) }
        mBannerDatas.addAll(data)
        mBanner?.setImages(mBannerDatas)
        refreshBannerTitles()
        mBanner?.start()
        MultiStateUtils.toContent(binding.msv)

        if (recommendBean == null) {
            RecommendManager.getInstance().getBean(object : RecommendManager.Callback {
                override fun onResult(bean: RecommendBean?) {
                    mBannerDatas.clear()
                    bean?.bannerList?.let { mBannerDatas.addAll(it) }
                    mBannerDatas.addAll(data)
                    mBanner?.setImages(mBannerDatas)
                    refreshBannerTitles()
                    mBanner?.start()
                    MultiStateUtils.toContent(binding.msv)
                }
            })
        }
    }

    override fun getBannerFail(code: Int, msg: String) {
        RecommendManager.getInstance().getBean(object : RecommendManager.Callback {
            override fun onResult(bean: RecommendBean?) {
                mBannerDatas.clear()
                bean?.bannerList?.let { mBannerDatas.addAll(it) }
                mBanner?.setImages(mBannerDatas)
                refreshBannerTitles()
                mBanner?.start()
                MultiStateUtils.toContent(binding.msv)
            }
        })
    }

    private fun refreshBannerTitles() {
        val titles = mBannerDatas.map { bean ->
            when (bean) {
                is BannerBean -> bean.title
                is RecommendBean.BannerBean -> bean.title
                else -> ""
            }
        }
        mBanner?.setBannerTitles(titles)
    }

    override fun getArticleListSuccess(code: Int, data: ArticleListBean) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            MultiStateUtils.toContent(binding.msv)
            val topItems = mAdapter.data
                .filterIsInstance<ArticleBean>()
                .filter { it.isTop }
            val adItems = mAdapter.data.filter { it !is ArticleBean }
            val newList = mutableListOf<MultiItemEntity>()
            newList.addAll(topItems)
            newList.addAll(data.datas)
            newList.addAll(adItems)
            mAdapter.setNewData(newList)
            mAdapter.setNewData(newList)
        } else {
            mAdapter.addData(data.datas)
            mWebDialog?.notifyDataSetChanged()
            mAdapter.loadMoreComplete()
        }
        if (data.isOver) {
            mAdapter.loadMoreEnd()
        } else {
            if (!mAdapter.isLoadMoreEnable) mAdapter.setEnableLoadMore(true)
        }
        mSmartRefreshUtils.success()
    }

    override fun getArticleListFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
    }

    override fun getTopArticleListSuccess(code: Int, data: List<ArticleBean>) {
        MultiStateUtils.toContent(binding.msv)
        data.forEach { it.isTop = true }
        val oldNonTop = mAdapter.data.filter {
            it !is ArticleBean || !it.isTop
        }
        val newList = (data + oldNonTop).toMutableList<MultiItemEntity>()
        mAdapter.setNewData(newList)
    }

    override fun getTopArticleListFailed(code: Int, msg: String) {}

    override fun allFail() {
        MultiStateUtils.toError(binding.msv)
    }

    // endregion

    // region ActionBar helpers

    private fun updateActionBarByConfig(event: HomeActionBarEvent) {
        if (event.homeTitle == null) {
            binding.abc.titleTextView.setText(R.string.homepage)
        } else {
            binding.abc.titleTextView.text = event.homeTitle
        }
        clearActionBarIconMode()
        changeActionBarBgColor(event.actionBarBgColor)
        if (!event.actionBarBgImageUrl.isNullOrEmpty()) {
            GlideHelper.with(context).asBitmap().load(event.actionBarBgImageUrl).getBitmap {
                    binding.abc.background = BitmapDrawable(it)
                }
        }
        if (!event.secondFloorBgImageUrl.isNullOrEmpty()) {
            GlideHelper.with(context).asBitmap().load(event.secondFloorBgImageUrl)
                .transformation(BlurTransformation(event.secondFloorBgImageBlurPercent))
                .into(binding.ivSecondFloorBackground)
        } else {
            setSecondFloorDefBgColor()
        }
    }

    private fun changeActionBarBgColor(colorStr: String?) {
        if (!colorStr.isNullOrEmpty()) {
            try {
                val color = colorStr.toColorInt()
                binding.abc.setBackgroundColor(color)
                changeActionBarMode(isColorLight(color))
                return
            } catch (_: IllegalArgumentException) {
            }
        }
        val color = ResUtils.getThemeColor(binding.abc, R.attr.colorMainOrSurface)
        binding.abc.setBackgroundColor(color)
    }

    private fun setSecondFloorDefBgColor() {
        var color = ResUtils.getThemeColor(binding.ivSecondFloorBackground, R.attr.colorMain)
        color = ColorUtils.changingColor(color, Color.BLACK, 0.5f)
        binding.ivSecondFloorBackground.setImageDrawable(color.toDrawable())
    }

    private fun isColorLight(color: Int): Boolean {
        val lumi = LuminanceUtils.calcLuminance(color)
        val ctx = context
        if (ctx != null && DarkModeUtils.isDarkMode(ctx)) {
            return lumi > 0.1f
        }
        return LuminanceUtils.isLight(lumi)
    }

    private fun clearActionBarIconMode() {
        val color = ResUtils.getThemeColor(binding.abc, R.attr.colorOnMainOrSurface)
        binding.abc.apply {
            titleTextView.setTextColor(color)
            leftTextView.setTextColor(color)
            rightTextView.setTextColor(color)
            rightIconView.setColorFilter(color)
            leftIconView.setColorFilter(color)
        }
    }

    private fun changeActionBarMode(darkIcon: Boolean) {
        val color = if (darkIcon) {
            ResUtils.getThemeColor(binding.abc, R.attr.colorIconDark)
        } else {
            ResUtils.getThemeColor(binding.abc, R.attr.colorIconLight)
        }
        binding.abc.apply {
            titleTextView.setTextColor(color)
            leftTextView.setTextColor(color)
            rightTextView.setTextColor(color)
            rightIconView.setColorFilter(color)
            leftIconView.setColorFilter(color)
        }
    }
    // endregion
}