package per.goweii.wanandroid.feature.main.dialog

import android.content.Context
import android.os.Bundle
import android.view.View
import androidx.lifecycle.lifecycleScope
import androidx.viewpager.widget.ViewPager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import per.goweii.wanandroid.base.BaseBindingDialogFragment
import per.goweii.wanandroid.di.appContainer
import per.goweii.wanandroid.ext.applySystemBarsPadding
import per.goweii.wanandroid.ext.showSafely
import per.goweii.wanandroid.result.AppResult
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.DialogWebBinding
import per.goweii.wanandroid.feature.main.adapter.WebDialogPagerAdapter
import per.goweii.wanandroid.feature.main.model.ArticleBean
import per.goweii.wanandroid.utils.UserUtils
import per.goweii.wanandroid.widget.CollectView

/**
 * 站内网页快速预览弹窗（如积分规则弹窗；基于 [BaseBindingDialogFragment] + `:web-core`
 * [WebDialogPagerAdapter] + `AppContainer` 协程仓库，完整适配 Edge-to-Edge 系统栏安全区）。
 */
class WebDialog :
    BaseBindingDialogFragment<DialogWebBinding>(DialogWebBinding::inflate) {

    override val fullScreenEdgeToEdge: Boolean = true

    private var topUrls: List<ArticleBean>? = null
    private var urls: List<ArticleBean>? = null
    private var currPos: Int = 0
    private var singleTipMode: Boolean = false
    private var onPageChangedListener: OnPageChangedListener? = null
    private var pendingHostContext: Context? = null
    private var adapter: WebDialogPagerAdapter? = null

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
        if (topUrls == null && urls == null) {
            dismissAllowingStateLoss()
            return
        }
        val pagerAdapter = WebDialogPagerAdapter(requireActivity(), topUrls, urls)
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
                val data = pagerAdapter.getArticleBean(binding.dialogWebVp.currentItem)
                    ?: return@setOnClickListener
                toggleReadLater(data)
            }
            binding.dialogWebCvCollect.setOnClickListener(CollectView.OnClickListener { v ->
                val data = pagerAdapter.getArticleBean(binding.dialogWebVp.currentItem)
                    ?: return@OnClickListener
                toggleCollect(data, v, targetCollect = v.isChecked)
            })
        }

        binding.dialogWebVp.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                val data = pagerAdapter.getArticleBean(position) ?: return
                binding.dialogWebCvCollect.setChecked(data.isCollect, true)
                refreshReadLaterState(data.link)
                onPageChangedListener?.onPageChanged(position, data)
            }
        })

        pagerAdapter.setOnDoubleClickListener { data ->
            if (!singleTipMode) {
                toggleCollect(data, binding.dialogWebCvCollect, targetCollect = true)
            }
        }

        binding.dialogWebVp.adapter = pagerAdapter
        binding.dialogWebVp.currentItem = currPos
        pagerAdapter.getArticleBean(currPos)?.let { data ->
            binding.dialogWebCvCollect.setChecked(data.isCollect, false)
            refreshReadLaterState(data.link)
        }
    }

    override fun onPause() {
        super.onPause()
        adapter?.pauseAllWeb()
    }

    override fun onDestroyView() {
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

    private fun toggleReadLater(data: ArticleBean) {
        val link = data.link.orEmpty()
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
                    repo.add(data.title.orEmpty(), link)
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

    private fun toggleCollect(data: ArticleBean, collectView: CollectView, targetCollect: Boolean) {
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
                    when (val r = repo.collectWebsite(data.title.orEmpty(), data.link.orEmpty())) {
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
                    data.isCollect = targetCollect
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
        fun onPageChanged(pos: Int, data: ArticleBean)
    }

    companion object {
        private const val TAG = "WebDialog"

        @JvmStatic
        fun create(context: Context, url: String): WebDialog {
            val bean = ArticleBean().apply { link = url }
            return WebDialog().apply {
                pendingHostContext = context
                topUrls = listOf(bean)
                urls = null
                currPos = 0
                singleTipMode = true
            }
        }

        @JvmStatic
        fun create(
            context: Context,
            topUrls: List<ArticleBean>?,
            urls: List<ArticleBean>?,
            currPos: Int,
        ): WebDialog = WebDialog().apply {
            pendingHostContext = context
            this.topUrls = topUrls
            this.urls = urls
            this.currPos = currPos
            this.singleTipMode = false
        }
    }
}
