package per.goweii.wanandroid.feature.main.dialog

import android.content.Context
import android.os.Bundle
import android.view.View
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.base.BaseBindingDialogFragment
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.DialogWebBinding
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.core.ext.applySystemBarsPadding
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.core.ext.showSafely
import per.goweii.wanandroid.feature.main.adapter.WebDialogPagerAdapter
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.auth.UserUtils
import per.goweii.wanandroid.ui.widget.CollectView

/**
 * 站内网页快速预览弹窗（如积分规则弹窗；基于 [BaseBindingDialogFragment] + `:web-core`
 * [WebDialogPagerAdapter] + `AppContainer` 协程仓库，完整适配 Edge-to-Edge 系统栏安全区）。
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
        binding.dialogWebVp.applySystemBarsPadding(left = true, top = true, right = true, bottom = true)
        binding.dialogWebRlBottomBar.applySystemBarsPadding(left = true, right = true, bottom = true)
    }

    override fun initView(savedInstanceState: Bundle?) {
        if (topArticles == null && articles == null) {
            dismissAllowingStateLoss()
            return
        }
        val pagerAdapter = WebDialogPagerAdapter(requireActivity(), topArticles, articles)
        adapter = pagerAdapter

        binding.dialogWebIvClose.setOnClickListener {
            dismissAllowingStateLoss()
        }

        if (singleTipMode) {
            binding.dialogWebIvReadLater.visibility = View.GONE
            binding.dialogWebCvCollect.visibility = View.GONE
        } else {
            binding.dialogWebIvReadLater.visibility = View.VISIBLE
            binding.dialogWebCvCollect.visibility = View.VISIBLE
            binding.dialogWebIvReadLater.setOnClickListener {
                val data = pagerAdapter.getArticle(binding.dialogWebVp.currentItem)
                    ?: return@setOnClickListener
                toggleReadLater(data)
            }
            binding.dialogWebCvCollect.setOnClickListener(CollectView.OnClickListener { v ->
                val pos = binding.dialogWebVp.currentItem
                val data = pagerAdapter.getArticle(pos) ?: return@OnClickListener
                toggleCollect(pos, data, v, targetCollect = v.isChecked)
            })
        }

        binding.dialogWebVp.configureStandard()
        (binding.dialogWebVp.getChildAt(0) as? RecyclerView)?.apply {
            clipToPadding = false
            clipChildren = false
        }

        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val data = pagerAdapter.getArticle(position) ?: return
                binding.dialogWebCvCollect.setChecked(data.isCollect, true)
                refreshReadLaterState(data.url)
                onPageChangedListener?.onPageChanged(position, data)
            }
        }
        pageChangeCallback = callback
        binding.dialogWebVp.registerOnPageChangeCallback(callback)

        pagerAdapter.setOnDoubleClickListener { pos, data ->
            if (!singleTipMode) {
                toggleCollect(pos, data, binding.dialogWebCvCollect, targetCollect = true)
            }
        }

        binding.dialogWebVp.adapter = pagerAdapter
        binding.dialogWebVp.setCurrentItem(currPos, false)
        pagerAdapter.getArticle(currPos)?.let { data ->
            binding.dialogWebCvCollect.setChecked(data.isCollect, false)
            refreshReadLaterState(data.url)
        }
    }

    override fun onPause() {
        super.onPause()
        adapter?.pauseAllWeb()
    }

    override fun onDestroyView() {
        pageChangeCallback?.let { binding.dialogWebVp.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        adapter?.destroyAllWeb()
        adapter = null
        super.onDestroyView()
    }

    private fun refreshReadLaterState(link: String?) {
        if (singleTipMode || link.isNullOrBlank()) return
        val hostContext = context ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val exists = try {
                hostContext.appContainer.readLaterRepository.exists(link)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                false
            }
            if (view != null) {
                switchIvReadLaterState(exists)
            }
        }
    }

    private fun toggleReadLater(data: ArticleModel) {
        val link = data.url
        if (link.isBlank()) return
        val hostContext = context ?: return
        val repo = hostContext.appContainer.readLaterRepository
        viewLifecycleOwner.lifecycleScope.launch {
            val exists = try {
                repo.exists(link)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                false
            }
            if (exists) {
                try {
                    repo.remove(link)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                }
                if (view != null) {
                    switchIvReadLaterState(false)
                }
            } else {
                try {
                    repo.add(data.title, link)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                }
                if (view != null) {
                    switchIvReadLaterState(true)
                }
            }
        }
    }

    private fun toggleCollect(pos: Int, data: ArticleModel, collectView: CollectView, targetCollect: Boolean) {
        val hostActivity = activity ?: return
        if (!UserUtils.getInstance().doIfLogin(hostActivity)) {
            collectView.setChecked(data.isCollect, false)
            return
        }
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
            when (result) {
                is AppResult.Success -> {
                    adapter?.updateCollect(pos, targetCollect)
                    collectView.setChecked(targetCollect, true)
                }

                is AppResult.Error -> {
                    collectView.setChecked(data.isCollect, true)
                    ToastMaker.showShort(result.message)
                }
            }
        }
    }

    private fun switchIvReadLaterState(checked: Boolean) {
        val attr = if (checked) R.attr.colorIconBrand else R.attr.colorHeaderContent
        binding.dialogWebIvReadLater.setColorFilter(binding.dialogWebIvReadLater.themeColor(attr))
    }

    fun interface OnPageChangedListener {
        fun onPageChanged(pos: Int, data: ArticleModel)
    }

    companion object {
        private const val TAG = "WebDialog"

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
