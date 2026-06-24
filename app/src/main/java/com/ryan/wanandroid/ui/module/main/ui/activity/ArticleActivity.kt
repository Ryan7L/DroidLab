package com.ryan.wanandroid.ui.module.main.ui.activity

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.activity.viewModels
import androidx.annotation.LayoutRes
import androidx.core.animation.doOnEnd
import androidx.core.animation.doOnStart
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.google.android.gms.ads.AdSize
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.devdroid.core.ad.BannerAdProvider
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityArticleBinding
import com.ryan.wanandroid.model.entity.ReadingType
import com.ryan.wanandroid.ui.dialog.ArticleShareDialog
import com.ryan.wanandroid.ui.module.main.vm.ArticleViewModel
import com.ryan.wanandroid.utils.DarkModeUtils
import com.ryan.wanandroid.utils.FloatIconTouchListener
import com.ryan.wanandroid.utils.GoogleAdUnitIds
import com.ryan.wanandroid.utils.GuideSPUtils
import com.ryan.wanandroid.utils.ImageLoader
import com.ryan.wanandroid.utils.RecommendManager
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.cdkey.CDKeyUtils
import com.ryan.wanandroid.utils.router.Router
import com.ryan.wanandroid.utils.utils.ext.invisible
import com.ryan.wanandroid.utils.utils.ext.visible
import com.ryan.wanandroid.utils.web.WebHolder
import com.ryan.wanandroid.utils.web.WebHolder.with
import com.ryan.wanandroid.utils.web.cache.ReadingModeManager
import com.ryan.wanandroid.utils.web.interceptor.WebReadingModeInterceptor
import com.ryan.wanandroid.utils.web.interceptor.WebResUrlInterceptor
import kotlinx.coroutines.CoroutineScope
import per.goweii.anylayer.Layer
import per.goweii.anylayer.guide.GuideLayer
import per.goweii.statusbarcompat.StatusBarCompat
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection

/**
 * 文章详细页面
 */
class ArticleActivity : BaseMvvmActivity(), SwipeBackAbility.Direction, SwipeBackAbility.ForceEdge {
    
    override val vb: ActivityArticleBinding by viewBinding(ActivityArticleBinding::inflate)
    override val vm: ArticleViewModel by viewModels{
        ArticleViewModel.Factory
    }
    
    private var isArticleType = true
    // ────────────────────────────────────────────
    // 常量
    // ────────────────────────────────────────────
    
    companion object {
        private const val ANIM_DURATION_TIP    = 200L
        private const val ANIM_DURATION_TOGGLE = 300L
        
        fun start(
            context: Context,
            url: String,
            title: String,
            articleId: Int,
            collected: Boolean,
            userName: String,
            userId: Int,
            readingType: ReadingType = ReadingType.ARTICLE
        ) {
            context.startActivity(Intent(context, ArticleActivity::class.java).apply {
                putExtra("url", url)
                putExtra("title", title)
                putExtra("articleId", articleId)
                putExtra("collected", collected)
                putExtra("user_name", userName)
                putExtra("user_id", userId)
                putExtra("readingType",readingType.code)
            })
        }
    }
    
    // ────────────────────────────────────────────
    // AnimatorListener Adapter
    // ────────────────────────────────────────────
    
    private open class SimpleAnimatorListener : Animator.AnimatorListener {
        override fun onAnimationStart(animation: Animator)  = Unit
        override fun onAnimationEnd(animation: Animator)    = Unit
        override fun onAnimationRepeat(animation: Animator) = Unit
        override fun onAnimationCancel(animation: Animator) = Unit
    }
    
    // ────────────────────────────────────────────
    // FloatIcon
    // ────────────────────────────────────────────
    
    private data class FloatIcon(
        val container: View,
        val shadow: View,
        val icon: View,
        val tip: View,
        var tipAnim: Animator? = null
    )
    
    private val floatIcons: List<FloatIcon> by lazy {
        with(vb.activityArticleFloatBtn) {
            listOf(
                FloatIcon(rlIconCollect,   slCollect,   cvCollect,    tvCollectTip),
                FloatIcon(rlIconReadLater, slReadLater, aivReadLater, tvReadLaterTip),
                FloatIcon(rlIconOpen,      slOpen,      aivOpen,      tvOpenTip),
                FloatIcon(rlIconShare,     slShare,     aivShare,     tvShareTip)
            )
        }
    }
    
    // ────────────────────────────────────────────
    // Web / 页面状态
    // ────────────────────────────────────────────
    
    private lateinit var mWebHolder: WebHolder
    private var lastUrlLoadTime   = 0L
    private var userTouched       = false
    private var isPageLoadFinished = false
    
    private var floatIconsVisible = false
    private var floatIconsAnim: AnimatorSet? = null
    
    // ────────────────────────────────────────────
    // initViews
    // ────────────────────────────────────────────
    private val fab get() = vb.activityArticleFloatBtn
    override fun initViews() {
        StatusBarCompat.setIconMode(this, !DarkModeUtils.isDarkMode(this))
        intent?.let {
            vm.articleUrl   = it.getStringExtra("url")      ?: ""
            vm.articleTitle = it.getStringExtra("title")    ?: ""
            vm.articleId    = it.getIntExtra("articleId", 0)
            vm.collected    = it.getBooleanExtra("collected", false)
            vm.userName     = it.getStringExtra("user_name") ?: ""
            vm.userId       = it.getIntExtra("user_id", 0)
            vm.readingType  = ReadingType.fromCode(it.getIntExtra("readingType", 1)) ?: ReadingType.ARTICLE
            
        }
        
        ViewCompat.setOnApplyWindowInsetsListener(vb.root) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            vb.root.updatePadding(bottom = b)
            insets
        }
        
        switchCollectView(false)
        
        vb.activityArticleFloatBtn.vBack.setOnTouchListener(
            FloatIconTouchListener(
                floatIcons.map { FloatIconTouchListener.Icon(it.icon) },
                object : FloatIconTouchListener.OnFloatTouchedListener {
                    override fun onTouched(v: View?) {
                        doFloatTipAnim(floatIcons.find { it.icon == v })
                    }
                }
            )
        )
        
        vb.activityArticleFloatBtn.vBack.setOnClickListener {
            if (floatIconsVisible) toggleFloatIcons() else finish()
        }
        vb.activityArticleFloatBtn.vBack.setOnLongClickListener {
            toggleFloatIcons()
            true
        }
        fab.aivShare.setOnClickListener {
            withFloatCollapse { shareQrcode() }
        }
        fab.aivReadLater.setOnClickListener {
            withFloatCollapse {
                vm.isReadLater { if (it) vm.removeReadLater() else vm.addReadLater() }
            }
        }
        fab.aivOpen.setOnClickListener {
            withFloatCollapse {
                UrlOpenUtils.with(vm.articleUrl).title(vm.articleTitle).articleId(vm.articleId)
                    .collected(vm.collected).collectId(vm.collectId)
                    .author(vm.userName).userId(vm.userId).forceWeb().open(this)
            }
        }
        fab.cvCollect.setOnClickListener {
            withFloatCollapse {
                if (fab.cvCollect.isChecked) vm.collect() else vm.uncollect()
            }
        }
        vb.wc.setOnTouchDownListener {
            if (floatIconsVisible) toggleFloatIcons()
        }
        mWebHolder = buildWebHolder()
        vb.wc.setOnDoubleClickListener { _, _ ->
            changeRevealLayoutCenterXY(
                vb.activityArticleFloatBtn.rl.width  * 0.5F,
                vb.activityArticleFloatBtn.rl.height * 0.5F
            )
            vm.collect()
        }
        window.decorView.doOnLayout {
            showGuideDialogIfNeeded()
        }
    }
    private fun buildWebHolder() =
        with(this, vb.wc, fab.pb)
            .setLoadCacheElseNetwork(true)
            .setUseInstanceCache(true)
            .setAllowOpenOtherApp(false)
            .setAllowOpenDownload(false)
            .setAllowRedirect(false)
            .setOverrideUrlInterceptor { handleUrlOverride(it) }
            .setOnPageLoadCallback(object : WebHolder.OnPageLoadCallback {
                override fun onPageStarted() {
                    vm.addReadRecord(mWebHolder.url, mWebHolder.title, mWebHolder.percent)
                }
                override fun onPageFinished() {
                    isPageLoadFinished = true
                    vm.updateReadRecordTitle(mWebHolder.url, mWebHolder.title)
                    showArticleFooter()
                    mWebHolder.url.toUri().getQueryParameter("scrollToKeywords")
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { mWebHolder.scrollToKeywords(it.split(",")) }
                }
            })
            .setInterceptUrlInterceptor { uri, reqHeaders, reqMethod ->
                val pageUri = vm.articleUrl.toUri()
                ReadingModeManager.getUrlRegexBeanForHost(pageUri.host) ?: return@setInterceptUrlInterceptor null
                WebReadingModeInterceptor.intercept(pageUri, uri, mWebHolder.userAgent, reqHeaders, reqMethod)
                    ?: WebResUrlInterceptor.intercept(pageUri, uri, mWebHolder.userAgent, reqHeaders, reqMethod)
            }
            .setOnPageTitleCallback { vm.updateReadRecordTitle(mWebHolder.url, it) }
            .setOnPageScrollEndListener {
                vm.isReadLater { if (it) vm.removeReadLater() }
            }
            .setOnPageScrollChangeListener {
                vm.updateReadRecordPercent(mWebHolder.url, it)
            }
    
    private fun handleUrlOverride(url: String): Boolean {
        if (!isPageLoadFinished || !userTouched) return false
        val now = System.currentTimeMillis()
        if (now - lastUrlLoadTime <= 1000L) return false
        lastUrlLoadTime = now
        UrlOpenUtils.with(url).open(this)
        return true
    }
    // 执行 action 后自动收起浮层
    private inline fun withFloatCollapse(action: () -> Unit) {
        action()
        if (floatIconsVisible) toggleFloatIcons()
    }
    // ────────────────────────────────────────────
    // loadData / 生命周期
    // ────────────────────────────────────────────
    
    override fun loadData() {
        lastUrlLoadTime = System.currentTimeMillis()
        mWebHolder.loadUrl(vm.articleUrl)
        vm.isReadLater { switchReadLaterIcon() }
        
        if (!CDKeyUtils.getInstance().isActive) {
            vb.flAdContainer.isVisible = false
            vb.llAd.doOnPreDraw {
                val width = (vb.llAd.width / resources.displayMetrics.density).toInt()
                BannerAdProvider(
                    this, this,
                    adUnitId = GoogleAdUnitIds.ARTICLE_DETAILS_BOTTOM_BANNER_AD,
                    adSize   = AdSize.getCurrentOrientationInlineAdaptiveBannerAdSize(this, width),
                ).apply {
                    onAdLoaded = { vb.flAdContainer.isVisible = true }
                }.attachToContainer(vb.flAdContainer)
            }
        }
    }
    
    override fun onPause() {
        mWebHolder.onPause()
        super.onPause()
    }
    
    override fun onResume() {
        mWebHolder.onResume()
        super.onResume()
    }
    
    override fun onDestroy() {
        WebResUrlInterceptor.cancel()
        WebReadingModeInterceptor.cancel()
        floatIconsAnim?.cancel()
        floatIcons.forEach { it.tipAnim?.cancel() }
        mWebHolder.onDestroy(false)
        super.onDestroy()
    }
    
    // ────────────────────────────────────────────
    // FloatIcon 动画
    // ────────────────────────────────────────────
    
    private fun doFloatTipAnim(target: FloatIcon?) {
        floatIcons.forEach { icon ->
            icon.tipAnim?.cancel()
            
            val tip       = icon.tip
            val isTarget  = icon == target
            val toX       = if (isTarget) 0f else -icon.icon.width.toFloat()
            val toAlpha   = if (isTarget) 1f else 0f
            val fromX     = if (isTarget && tip.translationX == 0f) -icon.icon.width.toFloat()
            else tip.translationX
            val fromAlpha = if (isTarget && tip.alpha == 1f) 0f else tip.alpha
            
            icon.tipAnim = AnimatorSet().apply {
                duration     = ANIM_DURATION_TIP
                interpolator = DecelerateInterpolator()
                playTogether(
                    ObjectAnimator.ofFloat(tip, "translationX", fromX, toX),
                    ObjectAnimator.ofFloat(tip, "alpha", fromAlpha, toAlpha)
                )
                doOnStart { tip.visible() }
                doOnEnd   { if (!isTarget && tip.translationX != 0f) tip.invisible() }
            }
            icon.tipAnim?.start()
        }
    }
    
    private fun toggleFloatIcons() {
        floatIconsVisible = !floatIconsVisible
        if (!floatIconsVisible) doFloatTipAnim(null)
        
        floatIconsAnim?.cancel()
        floatIconsAnim = AnimatorSet().apply {
            val anims = mutableListOf<Animator>()
            
            anims += ObjectAnimator.ofFloat(
                vb.activityArticleFloatBtn.flBack,
                "rotation",
                vb.activityArticleFloatBtn.flBack.rotation,
                if (floatIconsVisible) 360F else 0F
            ).apply {
                duration = ANIM_DURATION_TOGGLE
                addUpdateListener {
                    if (it.animatedFraction > 0.5F) {
                        if (floatIconsVisible) vb.activityArticleFloatBtn.ivClose.visible()
                        else vb.activityArticleFloatBtn.ivClose.invisible()
                    }
                }
            }
            
            floatIcons.forEachIndexed { index, floatIcon ->
                anims += AnimatorSet().apply {
                    duration = ANIM_DURATION_TOGGLE
                    val isBegin = floatIcon.container.translationY == 0F
                    playTogether(
                        ObjectAnimator.ofFloat(
                            floatIcon.container, "translationY",
                            if (isBegin) 0F else floatIcon.container.translationY,
                            if (floatIconsVisible) -floatIcon.container.height.toFloat() * (index + 1) else 0F
                        ),
                        ObjectAnimator.ofFloat(
                            floatIcon.shadow, "alpha",
                            if (isBegin) 0F else floatIcon.shadow.alpha,
                            if (floatIconsVisible) 1F else 0F
                        )
                    )
                }
            }
            
            playTogether(anims)
            interpolator = DecelerateInterpolator()
            
            addListener(object : SimpleAnimatorListener() {
                override fun onAnimationStart(animation: Animator) {
                    floatIcons.forEach { it.container.visible() }
                }
                override fun onAnimationEnd(animation: Animator) {
                    floatIcons.forEach {
                        if (it.container.translationY == 0F) it.container.invisible()
                    }
                }
            })
        }
        floatIconsAnim?.start()
    }
    
    // ────────────────────────────────────────────
    // SwipeBack / Touch
    // ────────────────────────────────────────────
    
    @SwipeBackDirection
    override fun swipeBackDirection(): Int = SwipeBackDirection.RIGHT
    
    override fun swipeBackForceEdge(): Boolean = true
    
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        userTouched = true
        return super.dispatchTouchEvent(ev)
    }
    
    // ────────────────────────────────────────────
    // Collect / ReadLater 视图切换
    // ────────────────────────────────────────────
    
    private fun changeRevealLayoutCenterXY(x: Float, y: Float) {
        vb.activityArticleFloatBtn.rl.setCenter(x, y)
        vb.activityArticleFloatBtn.cvCollect.setCenter(x, y)
    }
    
    private fun switchCollectView(anim: Boolean = true) {
        vb.activityArticleFloatBtn.rl.setChecked(vm.collected, anim)
        vb.activityArticleFloatBtn.cvCollect.setChecked(vm.collected, anim)
    }
    
    private fun switchReadLaterIcon() {
        val (iconRes, colorAttr) = if (vm.readLater) {
            R.drawable.ic_read_later_added to R.attr.colorIconMain
        } else {
            R.drawable.ic_read_later to R.attr.colorIconSurface
        }
        fab.aivReadLater.setImageResource(iconRes)
        fab.aivReadLater.setColorFilter(ResUtils.getThemeColor(fab.aivReadLater, colorAttr))
    }
    
    // ────────────────────────────────────────────
    // Observer
    // ────────────────────────────────────────────
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.collectEvent.collectIn(scope) {
            switchCollectView()
            it.onFailure { e -> ToastMaker.showShort(e.message ?: "") }
        }
        vm.unCollectEvent.collectIn(scope) {
            switchCollectView()
            it.onFailure { e -> ToastMaker.showShort(e.message ?: "") }
        }
        vm.addReadLaterEvent.collectIn(scope) {
            switchReadLaterIcon()
            ToastMaker.showShort(
                getString(if (it.isSuccess) R.string.added_to_my_bookmarks
                else R.string.failed_to_add_my_bookmarks)
            )
        }
        vm.removeReadLaterEvent.collectIn(scope) {
            switchReadLaterIcon()
            ToastMaker.showShort(
                getString(if (it.isSuccess) R.string.moved_out_of_my_bookmarks
                else R.string.failed_to_move_out_of_my_bookmarks)
            )
        }
    }
    // ────────────────────────────────────────────
    // 页脚 / 分享
    // ────────────────────────────────────────────
    
    private fun showArticleFooter() {
        RecommendManager.getInstance().getBannerList { banners ->
            val footer = banners?.find { it.isFooter } ?: return@getBannerList
            vb.llFooter.isVisible = true
            
            vb.tvFooterTitle.isVisible = footer.title.isNotBlank()
            vb.tvFooterTitle.text      = footer.title
            
            vb.ivFooterImage.isVisible = footer.imgUrl.isNotBlank()
            if (footer.imgUrl.isNotEmpty()) {
                ImageLoader.image(vb.ivFooterImage, footer.imgUrl)
                vb.ivFooterImage.setOnClickListener { Router.routeTo(footer.route) }
            }
        }
    }
    
    private fun shareQrcode() {
        mWebHolder.getShareInfo { url, covers, title, desc ->
            ArticleShareDialog(this, covers, title, desc, url).show()
        }
    }
    
    // ────────────────────────────────────────────
    // Guide 相关
    // ────────────────────────────────────────────
    
    private fun showGuideDialogIfNeeded() {
        if (GuideSPUtils.isArticleGuideShown) return
        window?.decorView?.post {
            showGuideStepsSequentially(
                steps = listOf(
                    GuideStep(
                        tipText            = getString(R.string.long_press_the_back_button_to_have_more_shortcut_menus),
                        btnText            = getString(R.string.next),
                        targetView         = vb.activityArticleFloatBtn.ivClose,
                        tipHorizontalAlign = GuideLayer.Align.Horizontal.TO_RIGHT,
                        tipVerticalAlign   = GuideLayer.Align.Vertical.CENTER,
                        tipMarginLeft      = ResUtils.getDimenPx(R.dimen.margin_def)
                    ),
                    GuideStep(
                        tipText = getString(R.string.double_click_anywhere_to_quickly_bookmark),
                        btnText = getString(R.string.next)
                    ),
                    GuideStep(
                        tipText = getString(R.string.long_press_the_web_image_to_preview_a_larger_image),
                        btnText = getString(R.string.i_know)
                    )
                ),
                onAllDismissed = {
                    GuideSPUtils.isArticleGuideShown = true
                }
            )
        }
    }
    
    /**
     * 按顺序逐步展示引导弹层，每一步关闭后自动展示下一步。
     */
    private fun showGuideStepsSequentially(steps: List<GuideStep>, onAllDismissed: () -> Unit) {
        if (steps.isEmpty()) {
            onAllDismissed()
            return
        }
        buildGuideLayer(steps.first()) {
            showGuideStepsSequentially(steps.drop(1), onAllDismissed)
        }.show()
    }
    
    /**
     * 单条引导的配置数据。
     * [targetView] 为空时，提示气泡居中显示在屏幕中央。
     */
    private data class GuideStep(
        val tipText: String,
        val btnText: String,
        val targetView: View? = null,
        val tipHorizontalAlign: GuideLayer.Align.Horizontal = GuideLayer.Align.Horizontal.CENTER,
        val tipVerticalAlign: GuideLayer.Align.Vertical     = GuideLayer.Align.Vertical.CENTER,
        val tipMarginLeft: Int = 0
    )
    
    /**
     * 根据 [step] 配置构建 GuideLayer，在按钮点击关闭后回调 [onDismiss]。
     */
    private fun buildGuideLayer(step: GuideStep, onDismiss: () -> Unit): GuideLayer {
        val decorView = window.decorView as ViewGroup
        val bgColor   = ResUtils.getThemeColor(vb.activityArticleFloatBtn.aivReadLater, R.attr.colorDialogBg)
        
        fun centerRect(): Rect {
            val cx = window?.decorView?.width  ?: 0
            val cy = window?.decorView?.height ?: 0
            return Rect(cx, cy, cx, cy)
        }
        
        fun inflate(@LayoutRes layoutId: Int): View =
            LayoutInflater.from(this).inflate(layoutId, decorView, false)
        
        return GuideLayer(this).setBackgroundColorInt(bgColor).apply {
            
            // 提示气泡
            addMapping(GuideLayer.Mapping().apply {
                if (step.targetView != null) {
                    setTargetView(step.targetView)
                    cornerRadius = 9999F
                } else {
                    targetRect = centerRect()
                }
                guideView     = inflate(R.layout.dialog_guide_tip).apply {
                    findViewById<TextView>(R.id.dialog_guide_tv_tip).text = step.tipText
                }
                marginLeft      = step.tipMarginLeft
                horizontalAlign = step.tipHorizontalAlign
                verticalAlign   = step.tipVerticalAlign
            })
            
            // 确认按钮
            addMapping(GuideLayer.Mapping().apply {
                targetRect = centerRect()
                guideView  = inflate(R.layout.dialog_guide_btn).apply {
                    findViewById<TextView>(R.id.dialog_guide_tv_btn).text = step.btnText
                }
                marginBottom    = ResUtils.getDimenPx(R.dimen.margin_big)
                horizontalAlign = GuideLayer.Align.Horizontal.CENTER
                verticalAlign   = if (step.targetView != null)
                    GuideLayer.Align.Vertical.CENTER
                else
                    GuideLayer.Align.Vertical.ALIGN_PARENT_BOTTOM
                addOnClickListener({ layer, _ -> layer.dismiss() }, R.id.dialog_guide_tv_btn)
            })
            
            addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                override fun onShow(layer: Layer)    = Unit
                override fun onDismiss(layer: Layer) = onDismiss()
            })
        }
    }
}