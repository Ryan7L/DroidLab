package per.goweii.wanandroid.feature.main.dialog

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.core.graphics.toColorInt
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.core.auth.LoginGate
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.DialogWebBinding
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.feature.main.adapter.WebDialogPagerAdapter
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.motion.applyOverlayMotion
import per.goweii.wanandroid.ui.toast.ToastMaker

/**
 * 站内网页快速预览悬浮弹窗（对齐 m3_webdialog：24dp 圆角卡片 + 域名与全屏阅读顶栏 + Expressive 悬浮胶囊坞 + 独立关闭圆钮）。
 */
class WebDialog :
    BaseBindingDialogFragment<DialogWebBinding>(DialogWebBinding::inflate) {
    
    override val fullScreenEdgeToEdge: Boolean = true
    
    private var topArticles: List<ArticleModel>? = null
    private var articles: List<ArticleModel>? = null
    private var currPos: Int = 0
    private var singleTipMode: Boolean = false
    private var onPageChangedListener: OnPageChangedListener? = null
    private var pendingHostContext: Context? = null
    private var adapter: WebDialogPagerAdapter? = null
    private var readLaterQuery: Job? = null
    private val changingReadLater = mutableSetOf<String>()
    private val changingCollect = mutableSetOf<Int>()
    private var collectPulse: ValueAnimator? = null
    private var laterPulse: ValueAnimator? = null
    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null
    
    @android.annotation.SuppressLint("NotifyDataSetChanged")
    fun notifyDataSetChanged() {
        adapter?.notifyDataSetChanged()
    }
    
    fun setOnPageChangedListener(listener: OnPageChangedListener?) {
        onPageChangedListener = listener
    }
    
    fun show() {
        val hostContext = pendingHostContext ?: return
        pendingHostContext = null
        showSafely(hostContext, TAG)
    }
    
    override fun applyInsets() {
        binding.dialogWebVp.applySystemBarsPadding(left = true, top = true, right = true)
        binding.dialogWebRlBottomBar.applySystemBarsPadding(
            left = true,
            right = true,
            bottom = true
        )
    }
    
    override fun initView(savedInstanceState: Bundle?) {
        applyOverlayMotion(savedInstanceState)
        if (topArticles == null && articles == null) {
            dismissAllowingStateLoss()
            return
        }
        val pagerAdapter = WebDialogPagerAdapter(
            activity = requireActivity(),
            topArticles = topArticles,
            articles = articles,
            onOpenFullscreen = { article ->
                val hostActivity = activity
                dismissAllowingStateLoss()
                if (hostActivity != null) {
                    UrlOpener.with(article).open(hostActivity)
                }
            },
        )
        adapter = pagerAdapter
        
        binding.dialogWebIvClose.setOnClickListener {
            dismissAllowingStateLoss()
        }
        
        binding.dialogWebActionPill.isVisible = !singleTipMode
        if (!singleTipMode) {
            binding.dialogWebIvReadLater.setOnClickListener {
                val data = pagerAdapter.getArticle(binding.dialogWebVp.currentItem)
                    ?: return@setOnClickListener
                toggleReadLater(data)
            }
            binding.dialogWebBtnCollect.setOnClickListener {
                val pos = binding.dialogWebVp.currentItem
                val data = pagerAdapter.getArticle(pos) ?: return@setOnClickListener
                toggleCollect(pos, data, targetCollect = !data.isCollect)
            }
        }
        
        binding.dialogWebVp.configureStandard()
        val animatePages = UiMotion(requireContext()).enabled
        binding.dialogWebVp.setPageTransformer { page, position ->
            val distance = if (animatePages) kotlin.math.abs(position).coerceAtMost(1f) else 0f
            page.scaleX = 1f - distance * 0.025f
            page.scaleY = page.scaleX
            page.alpha = 1f - distance * 0.15f
        }
        (binding.dialogWebVp.getChildAt(0) as? RecyclerView)?.apply {
            clipToPadding = false
            clipChildren = false
        }
        
        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val data = pagerAdapter.getArticle(position) ?: return
                renderCollectState(data.isCollect, animate = false)
                refreshReadLaterState(data.url)
                onPageChangedListener?.onPageChanged(position, data)
            }
        }
        pageChangeCallback = callback
        binding.dialogWebVp.registerOnPageChangeCallback(callback)
        
        pagerAdapter.setOnDoubleClickListener { pos, data ->
            if (!singleTipMode && !data.isCollect) {
                toggleCollect(pos, data, targetCollect = true)
            }
        }
        
        binding.dialogWebVp.adapter = pagerAdapter
        binding.dialogWebVp.setCurrentItem(currPos, false)
        pagerAdapter.getArticle(currPos)?.let { data ->
            renderCollectState(data.isCollect, animate = false)
            refreshReadLaterState(data.url)
        }
    }
    
    override fun onResume() {
        super.onResume()
        adapter?.resumeAllWeb()
    }
    
    override fun onPause() {
        super.onPause()
        adapter?.pauseAllWeb()
    }
    
    override fun onDestroyView() {
        readLaterQuery?.cancel()
        readLaterQuery = null
        changingReadLater.clear()
        changingCollect.clear()
        collectPulse?.cancel()
        laterPulse?.cancel()
        collectPulse = null
        laterPulse = null
        binding.dialogWebVp.setPageTransformer(null)
        pageChangeCallback?.let { binding.dialogWebVp.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        binding.dialogWebVp.adapter = null
        adapter?.destroyAllWeb()
        adapter = null
        super.onDestroyView()
    }
    
    private fun currentLink() = adapter?.getArticle(binding.dialogWebVp.currentItem)?.url
    
    private fun refreshReadLaterState(link: String?) {
        readLaterQuery?.cancel()
        if (singleTipMode) return
        renderReadLaterState(false)
        if (link.isNullOrBlank() || link in changingReadLater) return
        val repo = requireContext().appContainer.readLaterRepository
        readLaterQuery = viewLifecycleOwner.lifecycleScope.launch {
            val exists = try {
                repo.exists(link)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return@launch
            }
            if (link == currentLink()) renderReadLaterState(exists)
        }
    }
    
    private fun toggleReadLater(data: ArticleModel) {
        val link = data.url
        if (link.isBlank() || !changingReadLater.add(link)) return
        readLaterQuery?.cancel()
        val repo = requireContext().appContainer.readLaterRepository
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val exists = repo.exists(link)
                if (exists) repo.remove(link) else repo.add(data.title, link)
                if (link == currentLink()) {
                    renderReadLaterState(!exists)
                    laterPulse = pulse(binding.dialogWebIvReadLaterIcon)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ToastMaker.showShort(getString(R.string.how_did_it_go_wrong_again))
            } finally {
                changingReadLater.remove(link)
            }
        }
    }
    
    private fun toggleCollect(pos: Int, data: ArticleModel, targetCollect: Boolean) {
        val hostActivity = activity ?: return
        if (!LoginGate.requireLogin(hostActivity)) {
            renderCollectState(data.isCollect, animate = false)
            return
        }
        if (!changingCollect.add(pos)) return
        val repo = hostActivity.appContainer.articleRepository
        viewLifecycleOwner.lifecycleScope.launch {
            val result = if (targetCollect) {
                if (data.id > 0) {
                    repo.collectArticle(data.id)
                } else {
                    when (val r = repo.collectWebsite(data.title, data.url)) {
                        is AppResult.Success -> AppResult.Success(Unit)
                        is AppResult.Error -> r
                    }
                }
            } else {
                repo.uncollectArticle(data.id)
            }
            if (view == null) return@launch
            val isCurrent = pos == binding.dialogWebVp.currentItem
            when (result) {
                is AppResult.Success -> {
                    adapter?.updateCollect(pos, targetCollect)
                    if (isCurrent) renderCollectState(targetCollect, animate = true)
                }
                
                is AppResult.Error -> {
                    if (isCurrent) renderCollectState(data.isCollect, animate = false)
                    ToastMaker.showShort(result.message)
                }
            }
        }.invokeOnCompletion { changingCollect.remove(pos) }
    }
    
    private fun renderReadLaterState(checked: Boolean) {
        laterPulse?.cancel()
        binding.dialogWebIvReadLaterIcon.scaleX = 1f
        binding.dialogWebIvReadLaterIcon.scaleY = 1f
        binding.dialogWebIvReadLater.setBackgroundResource(
            if (checked) R.drawable.bg_pill_primary_container_ripple else R.drawable.bg_web_dialog_pill_idle,
        )
        val tintColor = binding.dialogWebIvReadLater.themeColor(
            if (checked) {
                com.google.android.material.R.attr.colorOnPrimaryContainer
            } else {
                com.google.android.material.R.attr.colorOnSurfaceVariant
            },
        )
        binding.dialogWebIvReadLaterIcon.imageTintList = ColorStateList.valueOf(tintColor)
        binding.dialogWebTvReadLater.setTextColor(tintColor)
    }
    
    private fun renderCollectState(collected: Boolean, animate: Boolean) {
        binding.dialogWebBtnCollect.setBackgroundResource(
            if (collected) R.drawable.bg_web_dialog_fav_active else R.drawable.bg_web_dialog_pill_idle,
        )
        binding.dialogWebIvCollectIcon.setImageResource(
            if (collected) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border,
        )
        binding.dialogWebTvCollect.setText(if (collected) R.string.collected else R.string.collect)
        val tintColor = if (collected) {
            FAVORITE_ROSE_COLOR
        } else {
            binding.dialogWebBtnCollect.themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant)
        }
        binding.dialogWebIvCollectIcon.imageTintList = ColorStateList.valueOf(tintColor)
        binding.dialogWebTvCollect.setTextColor(tintColor)
        
        collectPulse?.cancel()
        val icon = binding.dialogWebIvCollectIcon
        icon.scaleX = 1f
        icon.scaleY = 1f
        if (animate && collected) collectPulse = pulse(icon)
    }
    
    private fun pulse(icon: View): ValueAnimator? {
        val motion = UiMotion(icon.context)
        if (!motion.enabled || !icon.isShown) return null
        return ValueAnimator.ofFloat(1f, 1.08f, 1f).apply {
            duration = motion.medium
            interpolator = motion.standard
            addUpdateListener {
                icon.scaleX = it.animatedValue as Float
                icon.scaleY = icon.scaleX
            }
            start()
        }
    }
    
    fun interface OnPageChangedListener {
        fun onPageChanged(pos: Int, data: ArticleModel)
    }
    
    companion object {
        private const val TAG = "WebDialog"
        private val FAVORITE_ROSE_COLOR = "#BE123C".toColorInt()
        
        @JvmStatic
        fun create(context: Context, url: String): WebDialog {
            val article = ArticleModel(url = url)
            return WebDialog().apply {
                pendingHostContext = context
                topArticles = listOf(article)
                articles = null
                currPos = 0
                singleTipMode = true
            }
        }
        
        @JvmStatic
        fun create(
            context: Context,
            topArticles: List<ArticleModel>?,
            articles: List<ArticleModel>?,
            currPos: Int,
        ): WebDialog = WebDialog().apply {
            pendingHostContext = context
            this.topArticles = topArticles
            this.articles = articles
            this.currPos = currPos
            this.singleTipMode = false
        }
    }
}
