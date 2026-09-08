package com.ryan.wanandroid.module.main.ui.activity

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.ads.AdSize
import com.ryan.devdroid.common.core.cdkey.CDKeyUtils
import com.ryan.devdroid.common.core.router.Router
import com.ryan.devdroid.common.core.web.wan.network.HostInterceptUtils
import com.ryan.devdroid.common.core.web.core.WebViewCallbackManager
import com.ryan.devdroid.common.core.web.core.WebViewPool
import com.ryan.devdroid.common.core.web.wan.WebViewWrapper
import com.ryan.devdroid.common.core.web.wan.cache.ReadingModeManager
import com.ryan.devdroid.common.core.web.core.model.AndroidWebResourceResponseWriter
import com.ryan.devdroid.common.core.web.core.model.WebRequestContext
import com.ryan.devdroid.common.core.web.wan.plugin.ReadingModePlugin
import com.ryan.devdroid.common.core.web.wan.plugin.ResCachePlugin
import com.ryan.devdroid.common.core.web.wan.plugin.CodeHighlightPlugin
import com.ryan.devdroid.common.core.web.core.plugin.WebViewPluginDispatcher
import com.ryan.devdroid.common.ext.collectIn
import com.ryan.devdroid.common.ext.invisible
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.devdroid.common.ext.visible
import com.ryan.wanandroid.module.main.dialog.ImagePreviewDialog
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.devdroid.common.utils.BannerManager
import com.ryan.devdroid.common.utils.ImageLoader
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.devdroid.common.utils.ThemeManager
import com.ryan.devdroid.domain.model.BannerModel
import com.ryan.devdroid.domain.model.WebModel
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.ad.BannerAdProvider
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityArticleBinding
import com.ryan.wanandroid.module.main.dialog.ArticleShareDialog
import com.ryan.wanandroid.module.main.utils.FloatIconTouchListener
import com.ryan.wanandroid.module.main.vm.ArticleViewModel
import com.ryan.wanandroid.utils.GoogleAdUnitIds
import com.ryan.wanandroid.utils.GuideSPUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import per.goweii.anylayer.Layer
import per.goweii.anylayer.guide.GuideLayer
import per.goweii.statusbarcompat.StatusBarCompat
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection
import kotlin.time.Duration.Companion.milliseconds

/**
 * @author CuiZhen
 * @date 2020/2/20
 */
class ArticleActivity : BaseMvvmActivity(), SwipeBackAbility.Direction, SwipeBackAbility.ForceEdge {
    
    override val vb: ActivityArticleBinding by viewBinding(ActivityArticleBinding::inflate)
    override val vm: ArticleViewModel by viewModels()
    
    private data class FloatIcon(
        val container: View,
        val shadow: View,
        val icon: View,
        val tip: View,
        var tipAnim: Animator? = null
    )
    
    companion object {
        fun start(
            context: Context, webModel: WebModel
        ) {
            context.startActivity(Intent(context, ArticleActivity::class.java).apply {
                putExtra("webModel", webModel)
            })
        }
    }
    
    private lateinit var mWebViewWrapper: WebViewWrapper
    private lateinit var mPluginDispatcher: WebViewPluginDispatcher
    private var lastUrlLoadTime = 0L
    private var userTouched = false
    private var isPageLoadFinished = false
    
    private var floatIconsVisible = false
    private var floatIconsAnim: AnimatorSet? = null
    private val floatIcons: List<FloatIcon> by lazy {
        mutableListOf<FloatIcon>().apply {
            add(
                FloatIcon(
                    vb.activityArticleFloatBtn.rlIconCollect,
                    vb.activityArticleFloatBtn.slCollect,
                    vb.activityArticleFloatBtn.cvCollect,
                    vb.activityArticleFloatBtn.tvCollectTip
                )
            )
            add(
                FloatIcon(
                    vb.activityArticleFloatBtn.rlIconReadLater,
                    vb.activityArticleFloatBtn.slReadLater,
                    vb.activityArticleFloatBtn.aivReadLater,
                    vb.activityArticleFloatBtn.tvReadLaterTip
                )
            )
            add(
                FloatIcon(
                    vb.activityArticleFloatBtn.rlIconOpen,
                    vb.activityArticleFloatBtn.slOpen,
                    vb.activityArticleFloatBtn.aivOpen,
                    vb.activityArticleFloatBtn.tvOpenTip
                )
            )
            add(
                FloatIcon(
                    vb.activityArticleFloatBtn.rlIconShare,
                    vb.activityArticleFloatBtn.slShare,
                    vb.activityArticleFloatBtn.aivShare,
                    vb.activityArticleFloatBtn.tvShareTip
                )
            )
        }
    }
    
    
    override fun initViews() {
        StatusBarCompat.setIconMode(this, !ThemeManager.isNightMode(this))
        intent?.let {
            vm.webModel = it.getParcelableExtra<WebModel>("webModel") ?: WebModel()
        }
        
        ViewCompat.setOnApplyWindowInsetsListener(vb.root) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            vb.root.updatePadding(bottom = b)
            insets
        }
        
        switchCollectView(false)
        val icons = mutableListOf<FloatIconTouchListener.Icon>()
        floatIcons.forEach {
            icons.add(FloatIconTouchListener.Icon(it.icon))
        }
        vb.activityArticleFloatBtn.vBack.setOnTouchListener(
            FloatIconTouchListener(
                icons, object : FloatIconTouchListener.OnFloatTouchedListener {
                    override fun onTouched(v: View?) {
                        var floatIcon: FloatIcon? = null
                        floatIcons.forEach {
                            if (it.icon == v) {
                                floatIcon = it
                            }
                        }
                        doFloatTipAnim(floatIcon)
                    }
                })
        )
        vb.activityArticleFloatBtn.vBack.setOnClickListener {
            if (floatIconsVisible) toggleFloatIcons()
            else finish()
        }
        vb.activityArticleFloatBtn.vBack.setOnLongClickListener {
            toggleFloatIcons()
            return@setOnLongClickListener true
        }
        vb.activityArticleFloatBtn.aivShare.setOnClickListener {
            shareQrcode()
            if (floatIconsVisible) toggleFloatIcons()
        }
        vb.activityArticleFloatBtn.aivReadLater.setOnClickListener {
            vm.isReadLater { isReadLater ->
                if (isReadLater) {
                    vm.removeReadLater()
                } else {
                    vm.addReadLater()
                }
            }
            if (floatIconsVisible) toggleFloatIcons()
        }
        vb.activityArticleFloatBtn.aivOpen.setOnClickListener {
            val (url, title, id, authorName, authorId, forceWeb, favorite, favoriteId, bookmark) = vm.webModel
            UrlOpenUtils.with(url).title(title).id(id).favorite(favorite).favoriteId(favoriteId)
                .author(authorName).authorId(authorId).forceWeb().open(this)
            if (floatIconsVisible) toggleFloatIcons()
        }
        vb.activityArticleFloatBtn.cvCollect.setOnClickListener {
            if (vb.activityArticleFloatBtn.cvCollect.isChecked) {
                vm.collect()
            } else {
                vm.uncollect()
            }
            if (floatIconsVisible) toggleFloatIcons()
        }
        vb.wc.setOnTouchDownListener {
            if (floatIconsVisible) toggleFloatIcons()
        }
        mPluginDispatcher = WebViewPluginDispatcher().apply {
            register(ReadingModePlugin())
            register(CodeHighlightPlugin())
            register(ResCachePlugin())
        }
        mWebViewWrapper =
            WebViewPool.instance.obtainHolder(this, vb.wc, vb.activityArticleFloatBtn.pb, true)
                .setPluginDispatcher(mPluginDispatcher)
                .setLoadCacheElseNetwork(true).setAllowOpenOtherApp(false)
                .setAllowOpenDownload(false).setAllowRedirect(false)
                .setOnImageLongClick { imageUrl -> ImagePreviewDialog(this, imageUrl).show() }
                .setUrlHostPolicy { host ->
                    when (SettingUtils.getInstance().urlInterceptType) {
                        HostInterceptUtils.TYPE_ONLY_WHITE -> !HostInterceptUtils.isWhiteHost(host)
                        HostInterceptUtils.TYPE_INTERCEPT_BLACK -> HostInterceptUtils.isBlackHost(host)
                        else -> false
                    }
                }
                .setOverrideUrlInterceptor {
                    if (!isPageLoadFinished) return@setOverrideUrlInterceptor false
                    if (!userTouched) return@setOverrideUrlInterceptor false
                    val currUrlLoadTime = System.currentTimeMillis()
                    val intercept = if (currUrlLoadTime - lastUrlLoadTime > 1000L) {
                        UrlOpenUtils.with(it).open(this)
                        true
                    } else {
                        false
                    }
                    lastUrlLoadTime = currUrlLoadTime
                    return@setOverrideUrlInterceptor intercept
                }.setOnPageLoadCallback(object : WebViewCallbackManager.OnPageLoadCallback {
                    override fun onPageStarted() {
                        vm.addReadRecord(
                            mWebViewWrapper.url,
                            mWebViewWrapper.title,
                            mWebViewWrapper.percent
                        )
                    }
                    
                    override fun onPageFinished() {
                        isPageLoadFinished = true
                        vm.updateReadRecordTitle(mWebViewWrapper.url, mWebViewWrapper.title)
                        showArticleFooter()
                        val uri = mWebViewWrapper.url.toUri()
                        val message = uri.getQueryParameter("scrollToKeywords")
                        if (!message.isNullOrEmpty()) {
                            mWebViewWrapper.scrollToKeywords(message.split(","))
                        }
                    }
                }).setInterceptUrlInterceptor { uri, reqHeaders, reqMethod, isMainFrame ->
                    val pageUri = vm.webModel.url.toUri()
                    val ctx = WebRequestContext(
                        pageUrl = pageUri.toString(),
                        url = uri.toString(),
                        method = reqMethod,
                        requestHeaders = reqHeaders,
                        userAgent = mWebViewWrapper.userAgent,
                        isMainFrame = isMainFrame,
                    )
                    mPluginDispatcher.intercept(ctx)
                        ?.let { AndroidWebResourceResponseWriter.write(it) }
                }.setOnPageTitleCallback {
                    vm.updateReadRecordTitle(mWebViewWrapper.url, it)
                }.setOnPageScrollEndListener {
                    vm.isReadLater { isReadLater ->
                        if (isReadLater) {
                            vm.removeReadLater()
                        }
                    }
                }.setOnPageScrollChangeListener {
                    vm.updateReadRecordPercent(mWebViewWrapper.url, it)
                }
        vb.wc.setOnDoubleClickListener { _, _ ->
            changeRevealLayoutCenterXY(
                vb.activityArticleFloatBtn.rl.width * 0.5F,
                vb.activityArticleFloatBtn.rl.height * 0.5F
            )
            vm.collect()
        }
        
        window.decorView.doOnLayout {
            showGuideDialogIfNeeded()
        }
    }
    
    private fun showArticleFooter() {
        fun setUpFooter(data: BannerModel) {
            vb.llFooter.isVisible = true
            
            vb.tvFooterTitle.isVisible = data.title.isNotBlank()
            vb.tvFooterTitle.text = data.title
            
            vb.ivFooterImage.isVisible = data.imgUrl.isNotBlank()
            if (data.imgUrl.isNotEmpty()) {
                ImageLoader.image(vb.ivFooterImage, data.imgUrl)
                vb.ivFooterImage.setOnClickListener {
                    Router.routeTo(data.route)
                }
            }
        }
        
        if (BannerManager.isLoaded) {
            BannerManager.getFooterBanner()?.let { setUpFooter(it) }
        } else {
            // 还没加载完成，每 30 秒检查一次，直到 isLoaded 变为 true
            lifecycleScope.launch {
                while (isActive && !BannerManager.isLoaded) {
                    delay(30_000L.milliseconds)
                }
                if (isActive) {
                    BannerManager.getFooterBanner()?.let { setUpFooter(it) }
                }
            }
        }
    }
    
    
    private fun shareQrcode() {
        mWebViewWrapper.getShareInfo { url, covers, title, desc ->
            ArticleShareDialog(this, covers, title, desc, url).show()
        }
    }
    
    override fun loadData() {
        lastUrlLoadTime = System.currentTimeMillis()
        mWebViewWrapper.loadUrl(vm.webModel.url)
        vm.isReadLater { switchReadLaterIcon() }
        
        if (!CDKeyUtils.isActive()) {
            vb.flAdContainer.isVisible = false
            vb.llAd.doOnPreDraw {
                val width = (vb.llAd.width / resources.displayMetrics.density).toInt()
                BannerAdProvider(
                    this, this,
                    adUnitId = GoogleAdUnitIds.ARTICLE_DETAILS_BOTTOM_BANNER_AD,
                    adSize = AdSize.getCurrentOrientationInlineAdaptiveBannerAdSize(this, width),
                ).apply {
                    onAdLoaded = {
                        vb.flAdContainer.isVisible = true
                    }
                }.attachToContainer(vb.flAdContainer)
            }
        }
    }
    
    override fun onPause() {
        mWebViewWrapper.onPause()
        super.onPause()
    }
    
    override fun onResume() {
        mWebViewWrapper.onResume()
        super.onResume()
    }
    
    override fun onDestroy() {
        mPluginDispatcher.cancel()
        floatIconsAnim?.cancel()
        floatIcons.forEach {
            it.tipAnim?.cancel()
        }
        WebViewPool.instance.releaseHolder(mWebViewWrapper, false)
        super.onDestroy()
    }
    
    private fun doFloatTipAnim(floatIconOnTouched: FloatIcon?) {
        floatIcons.forEach { floatIcon ->
            floatIcon.tipAnim?.cancel()
            if (floatIconOnTouched == floatIcon) {
                floatIcon.tipAnim = AnimatorSet().apply {
                    duration = 200L
                    interpolator = DecelerateInterpolator()
                    val fromX = if (floatIcon.tip.translationX == 0F) {
                        -floatIcon.icon.width.toFloat()
                    } else {
                        floatIcon.tip.translationX
                    }
                    val fromA = if (floatIcon.tip.alpha == 1F) {
                        0F
                    } else {
                        floatIcon.tip.alpha
                    }
                    playTogether(
                        ObjectAnimator.ofFloat(
                            floatIcon.tip, "translationX", fromX, 0F
                        ), ObjectAnimator.ofFloat(
                            floatIcon.tip, "alpha", fromA, 1F
                        )
                    )
                    addListener(object : Animator.AnimatorListener {
                        override fun onAnimationStart(animation: Animator) {
                            floatIcon.tip.visible()
                        }
                        
                        override fun onAnimationRepeat(animation: Animator) {
                        }
                        
                        override fun onAnimationEnd(animation: Animator) {
                        }
                        
                        override fun onAnimationCancel(animation: Animator) {
                        }
                    })
                }
            } else {
                floatIcon.tipAnim = AnimatorSet().apply {
                    duration = 200L
                    interpolator = DecelerateInterpolator()
                    val fromX = floatIcon.tip.translationX
                    val fromA = floatIcon.tip.alpha
                    playTogether(
                        ObjectAnimator.ofFloat(
                            floatIcon.tip, "translationX", fromX, -floatIcon.icon.width.toFloat()
                        ), ObjectAnimator.ofFloat(
                            floatIcon.tip, "alpha", fromA, 0F
                        )
                    )
                    addListener(object : Animator.AnimatorListener {
                        private var endByCancel = false
                        
                        override fun onAnimationStart(animation: Animator) {
                            floatIcon.tip.visible()
                        }
                        
                        override fun onAnimationRepeat(animation: Animator) {
                        }
                        
                        override fun onAnimationEnd(animation: Animator) {
                            if (endByCancel) return
                            if (floatIcon.tip.translationX != 0F) {
                                floatIcon.tip.invisible()
                            }
                        }
                        
                        override fun onAnimationCancel(animation: Animator) {
                            endByCancel = true
                        }
                    })
                }
            }
            floatIcon.tipAnim?.start()
        }
    }
    
    private fun toggleFloatIcons() {
        floatIconsVisible = !floatIconsVisible
        if (!floatIconsVisible) {
            doFloatTipAnim(null)
        }
        floatIconsAnim?.cancel()
        floatIconsAnim = AnimatorSet().apply {
            val anims = mutableListOf<Animator>()
            anims.add(
                ObjectAnimator.ofFloat(
                    vb.activityArticleFloatBtn.flBack,
                    "rotation",
                    vb.activityArticleFloatBtn.flBack.rotation,
                    if (floatIconsVisible) 360F else 0F
                ).apply {
                    duration = 300L
                    addUpdateListener {
                        if (it.animatedFraction > 0.5F) {
                            if (floatIconsVisible) vb.activityArticleFloatBtn.ivClose.visible()
                            else vb.activityArticleFloatBtn.ivClose.invisible()
                        }
                    }
                })
            floatIcons.filterIndexed { index, floatIconModel ->
                anims.add(AnimatorSet().apply {
                    duration = 300L
                    val isBegin = floatIconModel.container.translationY == 0F
                    playTogether(
                        ObjectAnimator.ofFloat(
                            floatIconModel.container,
                            "translationY",
                            if (isBegin) 0F else floatIconModel.container.translationY,
                            if (floatIconsVisible) -floatIconModel.container.height.toFloat() * (index + 1) else 0F
                        ), ObjectAnimator.ofFloat(
                            floatIconModel.shadow,
                            "alpha",
                            if (isBegin) 0F else floatIconModel.shadow.alpha,
                            if (floatIconsVisible) 1F else 0F
                        )
                    )
                })
            }
            playTogether(anims)
            interpolator = DecelerateInterpolator()
        }
        floatIconsAnim?.apply {
            addListener(object : Animator.AnimatorListener {
                override fun onAnimationStart(animation: Animator) {
                    floatIcons.forEach { it.container.visible() }
                }
                
                override fun onAnimationRepeat(animation: Animator) {
                }
                
                override fun onAnimationEnd(animation: Animator) {
                    floatIcons.forEach {
                        if (it.container.translationY == 0F) it.container.invisible()
                    }
                }
                
                override fun onAnimationCancel(animation: Animator) {
                }
            })
        }?.start()
    }
    
    @SwipeBackDirection
    override fun swipeBackDirection(): Int {
        return SwipeBackDirection.RIGHT
    }
    
    override fun swipeBackForceEdge(): Boolean {
        return true
    }
    
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        userTouched = true
        return super.dispatchTouchEvent(ev)
    }
    
    private fun changeRevealLayoutCenterXY(x: Float, y: Float) {
        vb.activityArticleFloatBtn.rl.setCenter(x, y)
        vb.activityArticleFloatBtn.cvCollect.setCenter(x, y)
    }
    
    private fun switchCollectView(anim: Boolean = true) {
        vb.activityArticleFloatBtn.rl.setChecked(vm.webModel.favorite, anim)
        vb.activityArticleFloatBtn.cvCollect.setChecked(vm.webModel.favorite, anim)
    }
    
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.collectEvent.collectIn(scope) {
            it.onSuccess {
                collectSuccess()
            }.onFailure {
                collectFailed(it.message ?: "")
            }
        }
        vm.unCollectEvent.collectIn(scope) {
            it.onSuccess {
                uncollectSuccess()
            }.onFailure {
                uncollectFailed(it.message ?: "")
            }
        }
        vm.addReadLaterEvent.collectIn(scope) {
            it.onSuccess {
                addReadLaterSuccess()
            }.onFailure {
                addReadLaterFailed()
            }
        }
        vm.removeReadLaterEvent.collectIn(scope) {
            it.onSuccess {
                removeReadLaterSuccess()
            }.onFailure {
                removeReadLaterFailed()
            }
        }
    }
    
    private fun collectSuccess() {
        switchCollectView()
    }
    
    private fun collectFailed(msg: String) {
        switchCollectView()
        ToastMaker.showShort(msg)
    }
    
    private fun uncollectSuccess() {
        switchCollectView()
    }
    
    private fun uncollectFailed(msg: String) {
        switchCollectView()
        ToastMaker.showShort(msg)
    }
    
    private fun addReadLaterSuccess() {
        switchReadLaterIcon()
        ToastMaker.showShort(getString(R.string.added_to_my_bookmarks))
    }
    
    private fun addReadLaterFailed() {
        switchReadLaterIcon()
        ToastMaker.showShort(getString(R.string.failed_to_add_my_bookmarks))
    }
    
    private fun removeReadLaterSuccess() {
        switchReadLaterIcon()
        ToastMaker.showShort(getString(R.string.moved_out_of_my_bookmarks))
    }
    
    private fun removeReadLaterFailed() {
        switchReadLaterIcon()
        ToastMaker.showShort(getString(R.string.failed_to_move_out_of_my_bookmarks))
    }
    
    private fun switchReadLaterIcon() {
        if (vm.webModel.bookmark) {
            vb.activityArticleFloatBtn.aivReadLater.setImageResource(R.drawable.ic_read_later_added)
            vb.activityArticleFloatBtn.aivReadLater.setColorFilter(
                ResUtils.getThemeColor(
                    vb.activityArticleFloatBtn.aivReadLater, R.attr.colorIconMain
                )
            )
        } else {
            vb.activityArticleFloatBtn.aivReadLater.setImageResource(R.drawable.ic_read_later)
            vb.activityArticleFloatBtn.aivReadLater.setColorFilter(
                ResUtils.getThemeColor(
                    vb.activityArticleFloatBtn.aivReadLater, R.attr.colorIconSurface
                )
            )
        }
    }
    
    private fun showGuideDialogIfNeeded() {
        if (GuideSPUtils.getInstance().isArticleGuideShown) {
            return
        }
        window?.decorView?.post {
            showGuideBackBtnDialog {
                showGuideDoubleTapDialog {
                    showGuidePreviewImageDialog {
                        GuideSPUtils.getInstance().setArticleGuideShown()
                    }
                }
            }
        }
    }
    
    private fun showGuideBackBtnDialog(onDismiss: () -> Unit) {
        GuideLayer(this@ArticleActivity).setBackgroundColorInt(
            ResUtils.getThemeColor(
                vb.activityArticleFloatBtn.aivReadLater, R.attr.colorDialogBg
            )
        ).addMapping(GuideLayer.Mapping().apply {
            setTargetView(vb.activityArticleFloatBtn.ivClose)
            cornerRadius = 9999F
            guideView = LayoutInflater.from(this@ArticleActivity)
                .inflate(R.layout.dialog_guide_tip, null, false).apply {
                    findViewById<TextView>(R.id.dialog_guide_tv_tip).apply {
                        text =
                            getString(R.string.long_press_the_back_button_to_have_more_shortcut_menus)
                    }
                }
            marginLeft = ResUtils.getDimen(R.dimen.margin_def).toInt()
            horizontalAlign = GuideLayer.Align.Horizontal.TO_RIGHT
            verticalAlign = GuideLayer.Align.Vertical.CENTER
        }).addMapping(GuideLayer.Mapping().apply {
            val cx = window?.decorView?.width ?: (0 / 2)
            val cy = window?.decorView?.height ?: (0 / 2)
            targetRect = Rect(cx, cy, cx, cy)
            guideView = LayoutInflater.from(this@ArticleActivity)
                .inflate(R.layout.dialog_guide_btn, null, false).apply {
                    findViewById<TextView>(R.id.dialog_guide_tv_btn).apply {
                        text = getString(R.string.next)
                    }
                }
            marginBottom = ResUtils.getDimen(R.dimen.margin_big).toInt()
            setHorizontalAlign(GuideLayer.Align.Horizontal.CENTER)
            setVerticalAlign(GuideLayer.Align.Vertical.CENTER)
            addOnClickListener({ layer, _ ->
                layer.dismiss()
            }, R.id.dialog_guide_tv_btn)
        }).addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
            override fun onShow(layer: Layer) {
            }
            
            override fun onDismiss(layer: Layer) {
                onDismiss.invoke()
            }
        }).show()
    }
    
    @SuppressLint("InflateParams")
    private fun showGuideDoubleTapDialog(onDismiss: () -> Unit) {
        GuideLayer(this@ArticleActivity).setBackgroundColorInt(
            ResUtils.getThemeColor(
                vb.activityArticleFloatBtn.aivReadLater, R.attr.colorDialogBg
            )
        ).addMapping(GuideLayer.Mapping().apply {
            val cx = window?.decorView?.width ?: (0 / 2)
            val cy = window?.decorView?.height ?: (0 / 2)
            targetRect = Rect(cx, cy, cx, cy)
            guideView = LayoutInflater.from(this@ArticleActivity)
                .inflate(R.layout.dialog_guide_tip, null, false).apply {
                    findViewById<TextView>(R.id.dialog_guide_tv_tip).apply {
                        text = getString(R.string.double_click_anywhere_to_quickly_bookmark)
                    }
                }
            horizontalAlign = GuideLayer.Align.Horizontal.CENTER
            verticalAlign = GuideLayer.Align.Vertical.CENTER
        }).addMapping(GuideLayer.Mapping().apply {
            val cx = window?.decorView?.width ?: (0 / 2)
            val cy = window?.decorView?.height ?: (0 / 2)
            targetRect = Rect(cx, cy, cx, cy)
            guideView = LayoutInflater.from(this@ArticleActivity)
                .inflate(R.layout.dialog_guide_btn, null, false).apply {
                    findViewById<TextView>(R.id.dialog_guide_tv_btn).apply {
                        text = getString(R.string.next)
                    }
                }
            horizontalAlign = GuideLayer.Align.Horizontal.CENTER
            verticalAlign = GuideLayer.Align.Vertical.ALIGN_PARENT_BOTTOM
            marginBottom = ResUtils.getDimen(R.dimen.margin_big).toInt()
            addOnClickListener(Layer.OnClickListener { layer, _ ->
                layer.dismiss()
            }, R.id.dialog_guide_tv_btn)
        }).addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
            override fun onShow(layer: Layer) {
            }
            
            override fun onDismiss(layer: Layer) {
                onDismiss.invoke()
            }
        }).show()
    }
    
    private fun showGuidePreviewImageDialog(onDismiss: () -> Unit) {
        GuideLayer(this@ArticleActivity).setBackgroundColorInt(
            ResUtils.getThemeColor(
                vb.activityArticleFloatBtn.aivReadLater, R.attr.colorDialogBg
            )
        ).addMapping(GuideLayer.Mapping().apply {
            val cx = window?.decorView?.width ?: (0 / 2)
            val cy = window?.decorView?.height ?: (0 / 2)
            targetRect = Rect(cx, cy, cx, cy)
            guideView = LayoutInflater.from(this@ArticleActivity)
                .inflate(R.layout.dialog_guide_tip, null, false).apply {
                    findViewById<TextView>(R.id.dialog_guide_tv_tip).apply {
                        text =
                            getString(R.string.long_press_the_web_image_to_preview_a_larger_image)
                    }
                }
            horizontalAlign = GuideLayer.Align.Horizontal.CENTER
            verticalAlign = GuideLayer.Align.Vertical.CENTER
        }).addMapping(GuideLayer.Mapping().apply {
            val cx = window?.decorView?.width ?: (0 / 2)
            val cy = window?.decorView?.height ?: (0 / 2)
            targetRect = Rect(cx, cy, cx, cy)
            guideView = LayoutInflater.from(this@ArticleActivity)
                .inflate(R.layout.dialog_guide_btn, null, false).apply {
                    findViewById<TextView>(R.id.dialog_guide_tv_btn).apply {
                        text = getString(R.string.i_know)
                    }
                }
            horizontalAlign = GuideLayer.Align.Horizontal.CENTER
            verticalAlign = GuideLayer.Align.Vertical.ALIGN_PARENT_BOTTOM
            marginBottom = ResUtils.getDimen(R.dimen.margin_big).toInt()
            addOnClickListener({ layer, _ ->
                layer.dismiss()
            }, R.id.dialog_guide_tv_btn)
        }).addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
            override fun onShow(layer: Layer) {
            }
            
            override fun onDismiss(layer: Layer) {
                onDismiss.invoke()
            }
        }).show()
    }
}