package per.goweii.wanandroid.feature.main.dialog

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.content.Context
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import androidx.viewpager.widget.ViewPager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import per.goweii.anylayer.dialog.DialogLayer
import per.goweii.anylayer.utils.AnimatorHelper
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.result.AppResult
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.display.DisplayInfoUtils
import per.goweii.wanandroid.feature.main.adapter.WebDialogPagerAdapter
import per.goweii.wanandroid.feature.main.model.ArticleBean
import per.goweii.wanandroid.utils.UserUtils
import per.goweii.wanandroid.widget.CollectView

/**
 * 站内网页快速预览弹窗（如积分规则弹窗；基于 `:web-core` [WebDialogPagerAdapter] + `AppContainer` 协程仓库，
 * 已移除旧 `WebDialogPresenter` / `ReadLaterExecutor` 依赖）。
 */
class WebDialog private constructor(
    context: Context,
    topUrls: List<ArticleBean>?,
    urls: List<ArticleBean>?,
    private val currPos: Int,
    private val singleTipMode: Boolean,
) : DialogLayer(context) {

    private var onPageChangedListener: OnPageChangedListener? = null
    private val adapter: WebDialogPagerAdapter
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        setContentView(R.layout.dialog_web)
        setBackgroundDimDefault()
        setCancelableOnTouchOutside(true)
        setCancelableOnClickKeyBack(true)
        addOnClickToDismissListener(R.id.dialog_web_iv_close)
        setContentAnimator(object : AnimatorCreator {
            override fun createInAnimator(target: View): Animator {
                val vp = requireView<ViewPager>(R.id.dialog_web_vp)
                val bar = target.findViewById<View>(R.id.dialog_web_rl_bottom_bar)
                bar.translationY = 1000f
                vp.pageMargin = DisplayInfoUtils.getInstance().dp2px(12f).toInt()
                val vpMargin = ValueAnimator.ofInt(vp.pageMargin, 0).apply {
                    interpolator = DecelerateInterpolator()
                    addUpdateListener { animation ->
                        vp.pageMargin = animation.animatedValue as Int
                    }
                    startDelay = 150L
                    duration = 300L
                }
                val barAnim = AnimatorHelper.createBottomInAnim(bar).apply {
                    duration = 300L
                    startDelay = 150L
                }
                val vpAlpha = AnimatorHelper.createBottomInAnim(vp).apply {
                    startDelay = 0L
                    duration = 300L
                }
                return AnimatorSet().apply {
                    playTogether(vpMargin, vpAlpha, barAnim)
                }
            }

            override fun createOutAnimator(target: View): Animator {
                val vp = requireView<ViewPager>(R.id.dialog_web_vp)
                val bar = target.findViewById<View>(R.id.dialog_web_rl_bottom_bar)
                val vpMargin = ValueAnimator.ofInt(vp.pageMargin, vp.pageMargin).apply {
                    interpolator = AccelerateInterpolator()
                    addUpdateListener { animation ->
                        vp.pageMargin = animation.animatedValue as Int
                    }
                    startDelay = 0L
                    duration = 300L
                }
                val barAnim = AnimatorHelper.createBottomOutAnim(bar).apply {
                    duration = 300L
                    startDelay = 0L
                }
                val vpAlpha = AnimatorHelper.createBottomOutAnim(vp).apply {
                    startDelay = 150L
                    duration = 300L
                }
                return AnimatorSet().apply {
                    playTogether(vpMargin, vpAlpha, barAnim)
                }
            }
        })
        adapter = WebDialogPagerAdapter(activity, topUrls, urls)
    }

    fun notifyDataSetChanged() {
        adapter.notifyDataSetChanged()
    }

    fun setOnPageChangedListener(listener: OnPageChangedListener?) {
        onPageChangedListener = listener
    }

    override fun onAttach() {
        super.onAttach()
        val vp = requireView<ViewPager>(R.id.dialog_web_vp)
        val ivReadLater = requireView<ImageView>(R.id.dialog_web_iv_read_later)
        val cvCollect = requireView<CollectView>(R.id.dialog_web_cv_collect)

        if (singleTipMode) {
            ivReadLater.visibility = View.GONE
            cvCollect.visibility = View.GONE
        } else {
            ivReadLater.visibility = View.VISIBLE
            cvCollect.visibility = View.VISIBLE
            ivReadLater.setOnClickListener {
                val data = adapter.getArticleBean(vp.currentItem) ?: return@setOnClickListener
                toggleReadLater(data)
            }
            cvCollect.setOnClickListener(CollectView.OnClickListener { v ->
                val data = adapter.getArticleBean(vp.currentItem) ?: return@OnClickListener
                toggleCollect(data, v, targetCollect = v.isChecked)
            })
        }

        vp.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                val data = adapter.getArticleBean(position) ?: return
                cvCollect.setChecked(data.isCollect, true)
                refreshReadLaterState(data.link)
                onPageChangedListener?.onPageChanged(position, data)
            }
        })

        adapter.setOnDoubleClickListener { data ->
            if (!singleTipMode) {
                toggleCollect(data, cvCollect, targetCollect = true)
            }
        }

        vp.adapter = adapter
        vp.currentItem = currPos
        adapter.getArticleBean(currPos)?.let { data ->
            cvCollect.setChecked(data.isCollect, false)
            refreshReadLaterState(data.link)
        }
    }

    override fun onPreDismiss() {
        super.onPreDismiss()
        adapter.pauseAllWeb()
    }

    override fun onDetach() {
        scope.cancel()
        adapter.destroyAllWeb()
        super.onDetach()
    }

    private fun refreshReadLaterState(link: String?) {
        if (singleTipMode || link.isNullOrBlank()) return
        scope.launch {
            val exists = try {
                activity.appContainer.readLaterRepository.exists(link)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                false
            }
            switchIvReadLaterState(exists)
        }
    }

    private fun toggleReadLater(data: ArticleBean) {
        val link = data.link.orEmpty()
        if (link.isBlank()) return
        val repo = activity.appContainer.readLaterRepository
        scope.launch {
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
                switchIvReadLaterState(false)
            } else {
                try {
                    repo.add(data.title.orEmpty(), link)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                }
                switchIvReadLaterState(true)
            }
        }
    }

    private fun toggleCollect(data: ArticleBean, collectView: CollectView, targetCollect: Boolean) {
        if (!UserUtils.getInstance().doIfLogin(activity)) {
            collectView.setChecked(data.isCollect, false)
            return
        }
        val repo = activity.appContainer.articleRepository
        scope.launch {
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
        val ivReadLater = requireView<ImageView>(R.id.dialog_web_iv_read_later)
        val attr = if (checked) R.attr.colorIconBrand else R.attr.colorHeaderContent
        ivReadLater.setColorFilter(ivReadLater.themeColor(attr))
    }

    fun interface OnPageChangedListener {
        fun onPageChanged(pos: Int, data: ArticleBean)
    }

    companion object {
        @JvmStatic
        fun create(context: Context, url: String): WebDialog {
            val bean = ArticleBean().apply { link = url }
            return WebDialog(context, listOf(bean), null, 0, true)
        }

        @JvmStatic
        fun create(
            context: Context,
            topUrls: List<ArticleBean>?,
            urls: List<ArticleBean>?,
            currPos: Int,
        ): WebDialog = WebDialog(context, topUrls, urls, currPos, false)
    }
}
