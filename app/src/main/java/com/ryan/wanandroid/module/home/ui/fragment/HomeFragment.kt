package com.ryan.wanandroid.module.home.ui.fragment

import android.animation.Animator
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.toColorInt
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseViewHolder
import com.chad.library.adapter.base.entity.MultiItemEntity
import com.ryan.devdroid.common.core.glide.GlideHelper
import com.ryan.devdroid.common.core.glide.transformation.BlurTransformation
import com.ryan.devdroid.common.core.router.Router
import com.ryan.devdroid.common.ext.collectIn
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.devdroid.common.utils.ImageLoader
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.devdroid.common.utils.ScrollTop
import com.ryan.devdroid.common.utils.smoothScrollTop
import com.ryan.devdroid.common.widget.CollectView
import com.ryan.devdroid.common.widget.refresh.ShiciRefreshHeader
import com.ryan.devdroid.common.widget.refresh.SimpleOnMultiListener
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.databinding.FragmentHomeBinding
import com.ryan.wanandroid.event.BannerAutoSwitchEnableEvent
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.HomeActionBarEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.SettingChangeEvent
import com.ryan.wanandroid.module.book.ui.fragment.BookFragment
import com.ryan.wanandroid.module.home.model.BannerBean
import com.ryan.wanandroid.module.home.ui.activity.SearchActivity
import com.ryan.wanandroid.module.home.vm.HomeViewModel
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.dialog.WebDialog
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.ConfigBean
import com.ryan.wanandroid.module.main.model.RecommendBean
import com.ryan.wanandroid.module.main.ui.activity.ScanActivity
import com.ryan.wanandroid.module.main.utils.BottomDrawerViewOutlineProvider
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.DarkModeUtils
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RecommendManager
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.display.DisplayInfoUtils
import com.ryan.wanandroid.utils.listener.OnClickListener2
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.youth.banner.Banner
import com.youth.banner.BannerConfig
import com.youth.banner.Transformer
import com.youth.banner.loader.ImageLoaderInterface
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import per.goweii.anylayer.Layer
import per.goweii.cropimageview.CropImageView
import per.goweii.statusbarcompat.utils.LuminanceUtils

class HomeFragment : BaseMvvmFragment(), ScrollTop {
    override val vb: FragmentHomeBinding by viewBinding(FragmentHomeBinding::inflate)
    override val vm: HomeViewModel by viewModels()
    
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
                vm.getTopArticleList(true)
            } else {
                removeTopItems()
            }
        }
        if (event.isShowBannerChanged) {
            createHeaderBanner()
            if (SettingUtils.getInstance().isShowBanner) {
                vm.getBanner()
            }
        }
    }
    
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onLoginEvent(event: LoginEvent) {
        if (isDetached) return
        if (event.isLogin) {
            if (SettingUtils.getInstance().isShowTop) {
                vm.getTopArticleList(true)
            }
            currPage = PAGE_START
            vm.getArticleList(currPage, true)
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
        vb.dl.open(300)
    }
    
    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onBannerAutoSwitchEnableEvent(event: BannerAutoSwitchEnableEvent) {
        val banner = mBanner ?: return
        if (event.isEnable) {
            if (vb.dl.isOpened()) {
                banner.isAutoPlay(true)
                banner.startAutoPlay()
            }
        } else {
            banner.isAutoPlay(false)
            banner.stopAutoPlay()
        }
    }
    
    // endregion
    
    override val isRegisterEventBus: Boolean
        get() = true
    
    override fun initViews() {
        vb.abc.setOnRightIconClickListener { _ ->
            SearchActivity.start(requireContext())
        }
        vb.abc.setOnLeftIconClickListener { _ ->
            activity?.let { ScanActivity.start(it) }
        }
        vb.abc.refreshStatusBarMode()
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener {
                currPage = PAGE_START
                if (SettingUtils.getInstance().isShowBanner) vm.getBanner()
                if (SettingUtils.getInstance().isShowTop) vm.getTopArticleList(true)
                vm.getArticleList(currPage, true)
            }
        }
        
        initSecondFloor()
        
        vb.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener({
                vm.getArticleList(currPage, false)
            }, vb.rv)
            setOnItemChildViewClickListener(object : ArticleAdapter.OnItemChildViewClickListener {
                override fun onCollectClick(helper: BaseViewHolder, v: CollectView, position: Int) {
                    val item = mAdapter.getArticleItem(position) ?: return
                    if (v.isChecked) {
                        vm.collect(item, v)
                    } else {
                        vm.uncollect(item, v)
                    }
                }
            })
        }
        
        createHeaderBanner()
        vb.rv.adapter = mAdapter
        
        MultiStateUtils.setEmptyAndErrorClick(vb.msv) { loadData() }
    }
    
    private fun initSecondFloor() {
        val activity = activity ?: return
        val shiciRefreshHeader = vb.srl.refreshHeader as? ShiciRefreshHeader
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
                vb.dl.open(300)
            }
        }
        activity.onBackPressedDispatcher.addCallback(onBackPressedCallback!!)
        
        val bottomBar = activity.window.decorView.findViewById<View>(R.id.fl_bottom_bar)
        
        vb.flDlSecondFloor.setPadding(0, 0, 0, vb.dl.getCloseHeight())
        vb.ivSecondFloorBackground.apply {
            autoMoveDuration = 20_000
            smoothMoveAnimDuration = 0
            cropScale = 1.3f
            cropType = CropImageView.CropType.CENTER
        }
        
        vb.vDlContentMask.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                vb.dl.open(300)
            }
        })
        
        vb.dl.apply {
            setEnable(true)
            setDraggable(false)
            onClosed {
                onBackPressedCallback?.isEnabled = true
                vb.vDlContentMask.isClickable = true
                setDraggable(true)
                vb.ivSecondFloorBackground.setAutoMove(true)
                mBanner?.apply { isAutoPlay(false); stopAutoPlay() }
            }
            onOpened {
                onBackPressedCallback?.isEnabled = false
                vb.vDlContentMask.isClickable = false
                setDraggable(false)
                bookFragment?.let {
                    childFragmentManager.beginTransaction().hide(it).commitAllowingStateLoss()
                }
                vb.ivSecondFloorBackground.setAutoMove(false)
                mBanner?.apply { isAutoPlay(true); startAutoPlay() }
            }
            onDragStart {
                mBanner?.apply { isAutoPlay(false); stopAutoPlay() }
            }
            onDragEnd { }
        }
        
        secondFloorOutlineProvider = BottomDrawerViewOutlineProvider(
            ResUtils.getDimen(R.dimen.round_radius)
        ).also { it.setToView(vb.flDlContent) }
        
        vb.dl.onDragging { f ->
            bottomBar.translationY = bottomBar.height * f
            vb.flDlSecondFloor.alpha = f
            val minScale = 0.95f
            val s = minScale + f * (1f - minScale)
            vb.flDlSecondFloor.apply {
                pivotX = width * 0.5f
                pivotY = height * 0f
                scaleX = s
                scaleY = s
            }
            secondFloorOutlineProvider?.updateFaction(f)
            vb.ivSecondFloorBackground.cropScale = 1.3f + (1f - f) * (1f - 1.3f)
            if (abcAnim?.isRunning != true) {
                vb.abc.translationY = -vb.abc.height * f
            }
            val fromFaction = 0.6f
            if (f < fromFaction) {
                vb.srl.alpha = 1f
                vb.vDlContentMask.alpha = 0f
                vb.vDlContentHandle.alpha = 0f
            } else {
                val fa = (f - fromFaction) / (1 - fromFaction)
                vb.vDlContentMask.alpha = fa
                vb.vDlContentHandle.alpha = fa
            }
            vb.srl.visibility = if (f == 1f) View.INVISIBLE else View.VISIBLE
        }
        
        vb.srl.setOnMultiListener(object : SimpleOnMultiListener() {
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
                            vb.srl.performHapticFeedback(HapticFeedbackConstants.GESTURE_START)
                        } else {
                            vb.srl.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        }
                        abcAnim?.cancel()
                        abcAnim = ObjectAnimator.ofFloat(
                            vb.abc, "translationY", vb.abc.translationY, -vb.abc.height.toFloat()
                        ).also { it.start() }
                        shiciRefreshHeader?.setTextAndHideIcon(getString(R.string.release_into_the_book_tutorial))
                    }
                } else {
                    if (isSecondFloor) {
                        isSecondFloor = false
                        abcAnim?.cancel()
                        abcAnim = ObjectAnimator.ofFloat(
                            vb.abc, "translationY", vb.abc.translationY, 0f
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
                    vb.abc, "translationY", vb.abc.translationY, -vb.abc.height.toFloat()
                ).apply {
                    duration = 300
                    start()
                }
                vb.srl.apply {
                    closeHeaderOrFooter()
                    finishRefresh()
                }
                vb.dl.close(300)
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
                    vb.rv.smoothScrollToPosition(currItemPos)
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
        MultiStateUtils.toLoading(vb.msv)
        if (SettingUtils.getInstance().isShowBanner) vm.getBanner()
        if (SettingUtils.getInstance().isShowTop) vm.getTopArticleList(false)
        currPage = PAGE_START
        vm.getArticleList(currPage, false)
        if (mBanner != null && vb.dl.isOpened()) {
            mBanner?.apply { isAutoPlay(true); startAutoPlay() }
        }
    }
    
    override fun onStop() {
        super.onStop()
        vb.dl.open(0)
    }
    
    override fun onPause() {
        super.onPause()
        mBanner?.apply { isAutoPlay(false); stopAutoPlay() }
    }
    
    override fun scrollTop() {
        if (isAdded && !isDetached) {
            vb.rv.smoothScrollTop()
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
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.allFail.collectIn(scope) {
            allFail()
        }
        vm.bannerState.collectIn(scope) {
            it?.onSuccess { data ->
                getBannerSuccess(data)
            }?.onFailure { e ->
                getBannerFail(e.message ?: "未知错误")
            }
        }
        vm.articleState.collectIn(scope) {
            it?.onSuccess { data ->
                getArticleListSuccess(data)
            }?.onFailure { e ->
                getArticleListFailed(e.message ?: "未知错误")
            }
        }
        vm.topArticleState.collectIn(scope) {
            it?.onSuccess { data ->
                getTopArticleListSuccess(data)
            }?.onFailure { e ->
                getTopArticleListFailed(e.message ?: "未知错误")
            }
        }
    }
    
    // region HomeView callbacks
    
    private fun getBannerSuccess(data: List<BannerBean>) {
        mBannerDatas.clear()
        val recommendBean = RecommendManager.getInstance().bean
        recommendBean?.bannerList?.let { mBannerDatas.addAll(it) }
        mBannerDatas.addAll(data)
        mBanner?.setImages(mBannerDatas)
        refreshBannerTitles()
        mBanner?.start()
        MultiStateUtils.toContent(vb.msv)
        
        if (recommendBean == null) {
            RecommendManager.getInstance().getBean(object : RecommendManager.Callback {
                override fun onResult(bean: RecommendBean?) {
                    mBannerDatas.clear()
                    bean?.bannerList?.let { mBannerDatas.addAll(it) }
                    mBannerDatas.addAll(data)
                    mBanner?.setImages(mBannerDatas)
                    refreshBannerTitles()
                    mBanner?.start()
                    MultiStateUtils.toContent(vb.msv)
                }
            })
        }
    }
    
    private fun getBannerFail(msg: String) {
        RecommendManager.getInstance().getBean(object : RecommendManager.Callback {
            override fun onResult(bean: RecommendBean?) {
                mBannerDatas.clear()
                bean?.bannerList?.let { mBannerDatas.addAll(it) }
                mBanner?.setImages(mBannerDatas)
                refreshBannerTitles()
                mBanner?.start()
                MultiStateUtils.toContent(vb.msv)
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
    
    private fun getArticleListSuccess(data: ArticleListBean) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            MultiStateUtils.toContent(vb.msv)
            val topItems = mAdapter.data.filterIsInstance<ArticleBean>().filter { it.isTop }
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
    
    private fun getArticleListFailed(msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
    }
    
    private fun getTopArticleListSuccess(data: List<ArticleBean>) {
        MultiStateUtils.toContent(vb.msv)
        data.forEach { it.isTop = true }
        val oldNonTop = mAdapter.data.filter {
            it !is ArticleBean || !it.isTop
        }
        val newList = (data + oldNonTop).toMutableList<MultiItemEntity>()
        mAdapter.setNewData(newList)
    }
    
    private fun getTopArticleListFailed(msg: String) {}
    
    private fun allFail() {
        MultiStateUtils.toError(vb.msv)
    }
    
    // endregion
    
    // region ActionBar helpers
    
    private fun updateActionBarByConfig(event: HomeActionBarEvent) {
        if (event.homeTitle == null) {
            vb.abc.titleTextView.setText(R.string.homepage)
        } else {
            vb.abc.titleTextView.text = event.homeTitle
        }
        clearActionBarIconMode()
        changeActionBarBgColor(event.actionBarBgColor)
        if (!event.actionBarBgImageUrl.isNullOrEmpty()) {
            GlideHelper.with(context).asBitmap().load(event.actionBarBgImageUrl)
                .getBitmap(onSuccess = {
                    vb.abc.background = BitmapDrawable(it)
                })
        }
        if (!event.secondFloorBgImageUrl.isNullOrEmpty()) {
            GlideHelper.with(context).asBitmap().load(event.secondFloorBgImageUrl)
                .transformation(BlurTransformation(event.secondFloorBgImageBlurPercent))
                .into(vb.ivSecondFloorBackground)
        } else {
            setSecondFloorDefBgColor()
        }
    }
    
    private fun changeActionBarBgColor(colorStr: String?) {
        if (!colorStr.isNullOrEmpty()) {
            try {
                val color = colorStr.toColorInt()
                vb.abc.setBackgroundColor(color)
                changeActionBarMode(isColorLight(color))
                return
            } catch (_: IllegalArgumentException) {
            }
        }
        val color = ResUtils.getThemeColor(vb.abc, R.attr.colorMainOrSurface)
        vb.abc.setBackgroundColor(color)
    }
    
    private fun setSecondFloorDefBgColor() {
        var color = ResUtils.getThemeColor(vb.ivSecondFloorBackground, R.attr.colorMain)
        color = ResUtils.changingColor(color, Color.BLACK, 0.5f)
        vb.ivSecondFloorBackground.setImageDrawable(color.toDrawable())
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
        val color = ResUtils.getThemeColor(vb.abc, R.attr.colorOnMainOrSurface)
        vb.abc.apply {
            titleTextView.setTextColor(color)
            leftTextView.setTextColor(color)
            rightTextView.setTextColor(color)
            rightIconView.setColorFilter(color)
            leftIconView.setColorFilter(color)
        }
    }
    
    private fun changeActionBarMode(darkIcon: Boolean) {
        val color = if (darkIcon) {
            ResUtils.getThemeColor(vb.abc, R.attr.colorIconDark)
        } else {
            ResUtils.getThemeColor(vb.abc, R.attr.colorIconLight)
        }
        vb.abc.apply {
            titleTextView.setTextColor(color)
            leftTextView.setTextColor(color)
            rightTextView.setTextColor(color)
            rightIconView.setColorFilter(color)
            leftIconView.setColorFilter(color)
        }
    }
    // endregion
}