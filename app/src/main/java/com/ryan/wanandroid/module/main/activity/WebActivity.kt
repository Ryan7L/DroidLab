package com.ryan.wanandroid.module.main.activity

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.TextUtils
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.annotation.NonNull
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.CopyUtils
import com.ryan.droidlab.utils.InputMethodUtils
import com.ryan.droidlab.utils.IntentUtils
import com.ryan.droidlab.utils.LogUtils
import com.ryan.droidlab.utils.listener.OnClickListener2
import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityWebBinding
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.module.main.dialog.ArticleShareDialog
import com.ryan.wanandroid.module.main.dialog.WebGuideDialog
import com.ryan.wanandroid.module.main.dialog.WebMenuDialog
import com.ryan.wanandroid.module.main.dialog.WebQuickDialog
import com.ryan.wanandroid.module.main.model.CollectArticleEntity
import com.ryan.wanandroid.module.main.presenter.WebPresenter
import com.ryan.wanandroid.module.main.view.WebView
import com.ryan.wanandroid.utils.GuideSPUtils
import com.ryan.wanandroid.utils.router.Router
import com.ryan.wanandroid.utils.web.WebHolder
import com.ryan.wanandroid.widget.CollectView
import per.goweii.anylayer.Layer
import per.goweii.swipeback.SwipeBackAbility
import java.net.URLEncoder
import androidx.core.net.toUri
import com.ryan.wanandroid.utils.web.view.WebContainer

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
class WebActivity : BaseActivity<WebPresenter, ActivityWebBinding>(),
    WebView, SwipeBackAbility.OnlyEdge, SwipeBackAbility.ForceEdge {

    companion object {
        fun start(
            context: Context, url: String, title: String,
            articleId: Int, collectId: Int, collected: Boolean
        ) {
            val intent = Intent(context, WebActivity::class.java).apply {
                putExtra("url", url)
                putExtra("title", title)
                putExtra("articleId", articleId)
                putExtra("collectId", collectId)
                putExtra("collected", collected)
            }
            context.startActivity(intent)
        }
    }

    private var mArticleId = -1
    private var mCollectId = -1
    private var mTitle = ""
    private var mAuthor = ""
    private var mUrl = ""

    private var mWebGuideDialog: WebGuideDialog? = null
    private lateinit var mWebHolder: WebHolder
    private var mWebQuickDialog: WebQuickDialog? = null

    override fun swipeBackOnlyEdge() = true
    override fun swipeBackForceEdge() = true

    fun refreshSwipeBackOnlyEdge() {}

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityWebBinding.inflate(inflater)

    override fun initPresenter() = WebPresenter()

    override fun initView() {
        val uri = Router.getUriFrom(intent)
        if (uri != null) {
            mUrl = uri.toString()
        } else {
            mArticleId = intent.getIntExtra("articleId", -1)
            mCollectId = intent.getIntExtra("collectId", -1)
            mTitle = intent.getStringExtra("title") ?: ""
            mAuthor = intent.getStringExtra("author") ?: ""
            mUrl = intent.getStringExtra("url") ?: ""
        }

        val collected = intent.getBooleanExtra("collected", false)
        if (collected) {
            val entity = CollectArticleEntity().apply {
                setArticleId(mArticleId)
                setCollectId(mCollectId)
                setTitle(mTitle)
                setAuthor(mAuthor)
                setUrl(mUrl)
                setCollect(true)
            }
            presenter.addCollected(entity)
        }

        binding.ivMenu.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                showMenuDialog()
            }
        })

        binding.ivBack.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                if (mWebHolder.canGoBack()) {
                    mWebHolder.goBack()
                } else {
                    finish()
                }
            }
        })

        binding.ivForward.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                if (mWebHolder.canGoForward()) {
                    mWebHolder.goForward()
                }
            }
        })

        binding.wc.setOnTouchDownListener {
            binding.ab.getView<android.widget.EditText>(R.id.et_title).clearFocus()
        }

        binding.wc.setOnDoubleClickListener(WebContainer.OnDoubleClickListener { x, y -> collect() })

        binding.ab.getView<android.widget.EditText>(R.id.et_title).let { etTitle ->
            binding.ab.getView<android.widget.ImageView>(R.id.iv_into).setOnClickListener {
                val url = etTitle.text.toString()
                if (!TextUtils.isEmpty(url)) {
                    val parsedUri = url.toUri()
                    if (TextUtils.equals(parsedUri.scheme, "http") || TextUtils.equals(parsedUri.scheme, "https")) {
                        mWebHolder.loadUrl(url)
                    }
                }
                etTitle.clearFocus()
            }

            etTitle.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO) {
                    binding.ab.getView<android.widget.ImageView>(R.id.iv_into).performClick()
                    true
                } else {
                    false
                }
            }

            etTitle.setOnFocusChangeListener { _, hasFocus ->
                updateTitle()
                if (hasFocus) {
                    InputMethodUtils.show(etTitle)
                    showQuickDialog()
                } else {
                    InputMethodUtils.hide(etTitle)
                    dismissQuickDialog()
                }
            }
        }

        binding.ab.getView<CollectView>(R.id.cv_collect).setOnClickListener(object : CollectView.OnClickListener {
            override fun onClick(v: CollectView) {
                if (v.isChecked) {
                    collect()
                } else {
                    uncollect()
                }
            }
        })

        ViewCompat.setOnApplyWindowInsetsListener(binding.flBottomBar) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            binding.flBottomBar.setPadding(0, 0, 0, b)
            insets
        }
    }

    override fun loadData() {
        val etTitle = binding.ab.getView<android.widget.EditText>(R.id.et_title)
        val ivBack = binding.ivBack
        val ivForward = binding.ivForward

        mWebHolder = WebHolder.with(this, binding.wc)
            .setOnPageTitleCallback(object : WebHolder.OnPageTitleCallback {
                override fun onReceivedTitle(title: String) {
                    updateTitle()
                    presenter.updateReadRecordTitle(mWebHolder.url, title)
                }
            })
            .setOnPageLoadCallback(object : WebHolder.OnPageLoadCallback {
                override fun onPageStarted() {
                    etTitle.clearFocus()
                    presenter.addReadRecord(mWebHolder.url, mWebHolder.title, mWebHolder.percent)
                }

                override fun onPageFinished() {
                    presenter.updateReadRecordTitle(mWebHolder.url, mWebHolder.title)
                    showWebGuideDialogIfNeeded()
                    val uri = mWebHolder.url.toUri()
                    val message = uri.getQueryParameter("scrollToKeywords")
                    if (!TextUtils.isEmpty(message)) {
                        mWebHolder.scrollToKeywords(message!!.split(","))
                    }
                }
            })
            .setOnHistoryUpdateCallback(object : WebHolder.OnHistoryUpdateCallback {
                override fun onHistoryUpdate(isReload: Boolean) {
                    resetCollect()
                    if (mWebHolder.canGoBack()) {
                        ivBack.setImageResource(R.drawable.ic_back)
                    } else {
                        ivBack.setImageResource(R.drawable.ic_close)
                    }
                    switchIconEnable(ivForward, mWebHolder.canGoForward())
                }
            })
            .setOnPageProgressCallback(object : WebHolder.OnPageProgressCallback {
                override fun onShowProgress() {}
                override fun onProgressChanged(progress: Int) {}
                override fun onHideProgress() {
                    presenter.isAddedReadLater(mWebHolder.url)
                }
            })

        mWebHolder.loadUrl(mUrl)

        mWebHolder.setOnPageScrollEndListener(object : WebHolder.OnPageScrollEndListener {
            override fun onPageScrollEnd() {
                if (isReadLater()) {
                    presenter.deleteReadLater(mWebHolder.url)
                }
            }
        })

        mWebHolder.setOnPageScrollChangeListener(object : WebHolder.OnPageScrollChangeListener {
            override fun onPageScrolled(percent: Float) {
                presenter.updateReadRecordPercent(mWebHolder.url, percent)
            }
        })
    }

    private fun showWebGuideDialogIfNeeded() {
        if (GuideSPUtils.getInstance().isWebGuideShown()) return
        if (mWebGuideDialog != null) return
        mWebGuideDialog = WebGuideDialog(context).apply {
            addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                override fun onShow(layer: Layer) {}
                override fun onDismiss(layer: Layer) {
                    GuideSPUtils.getInstance().setWebGuideShown()
                    mWebGuideDialog = null
                }
            })
            show()
        }
    }

    private fun showQuickDialog() {
        if (mWebQuickDialog == null) {
            mWebQuickDialog = WebQuickDialog(binding.ab, object : WebQuickDialog.OnQuickClickListener {
                override fun onCopyLink() {
                    CopyUtils.copyText(mWebHolder.url)
                    ToastMaker.showShort(getString(R.string.copied))
                }

                override fun onBrowser() {
                    IntentUtils.openBrowser(context, mUrl)
                }

                override fun onWanPwd() {
                    val url = URLEncoder.encode(mWebHolder.url)
                    val content = getString(R.string.your_friend_shared_a_link_with_you)
                    val key = String.format(BuildConfig.WANPWD_FORMAT, BuildConfig.WANPWD_TYPE_WEB, url)
                    val s = StringBuilder().append(String.format(content, key))
                    LogUtils.d("UserPageActivity", s)
                    CopyUtils.copyText(s.toString())
                    ToastMaker.showShort(getString(R.string.copied))
                }
            }).apply {
                addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) {
                        binding.ab.getView<android.widget.EditText>(R.id.et_title).clearFocus()
                    }
                })
            }
        }
        mWebQuickDialog?.show()
    }

    private fun dismissQuickDialog() {
        mWebQuickDialog?.dismiss()
    }

    private fun showMenuDialog() {
        WebMenuDialog.show(context, mWebHolder.url, isCollect(), isReadLater(),
            object : WebMenuDialog.OnMenuClickListener {
                override fun onShareArticle() {
                    ShareArticleActivity.start(context, mWebHolder.title, mWebHolder.url)
                }

                override fun onCollect() {
                    toggleCollect()
                }

                override fun onReadLater() {
                    if (isReadLater()) {
                        presenter.deleteReadLater(mWebHolder.url)
                    } else {
                        presenter.addReadLater(mWebHolder.url, mWebHolder.title)
                    }
                }

                override fun onHome() {
                    var step = 0
                    while (mWebHolder.canGoBackOrForward(step - 1)) step--
                    mWebHolder.goBackOrForward(step)
                }

                override fun onRefresh() {
                    mWebHolder.reload()
                }

                override fun onGoTop() {
                    mWebHolder.goTop()
                }

                override fun onCloseActivity() {
                    finish()
                }

                override fun onShare() {
                    mWebHolder.getShareInfo { url, covers, title, desc ->
                        ArticleShareDialog(
                            context,
                            covers,
                            title,
                            desc,
                            url
                        ).show()
                    }
                }
            })
    }

    private fun updateTitle() {
        val etTitle = binding.ab.getView<android.widget.EditText>(R.id.et_title)
        etTitle.tag = mWebHolder.url
        if (etTitle.hasFocus()) {
            etTitle.setText(mWebHolder.url)
        } else {
            if (!TextUtils.isEmpty(mWebHolder.title)) {
                etTitle.setText(mWebHolder.title)
            } else {
                etTitle.setText(mWebHolder.url)
            }
        }
    }

    private fun resetCollect() {
        binding.ab.getView<CollectView>(R.id.cv_collect).setChecked(isCollect(), true)
    }

    private fun switchIconEnable(view: View, enable: Boolean) {
        view.isEnabled = enable
        view.alpha = if (enable) 1.0f else 0.382f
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
        mWebHolder.onDestroy(true)
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (mWebHolder.handleKeyEvent(keyCode, event)) return true
        return super.onKeyDown(keyCode, event)
    }

    private fun isCollect(): Boolean {
        return findCollected()?.isCollect ?: false
    }

    private fun isReadLater(): Boolean {
        return findReadLater() != null
    }

    private fun findCollected(): CollectArticleEntity? {
        return presenter.findCollected(mWebHolder.url)
    }

    private fun findReadLater(): ReadLaterModel? {
        return presenter.findReadLater(mWebHolder.url)
    }

    private fun newCollectArticleEntity(): CollectArticleEntity {
        return CollectArticleEntity().apply {
            setCollect(false)
            val url = mWebHolder.url
            setUrl(url)
            if (TextUtils.equals(url, mUrl)) {
                setCollectId(mCollectId)
                if (mArticleId > 0) {
                    setArticleId(mArticleId)
                } else {
                    setAuthor(mAuthor)
                    setTitle(if (TextUtils.isEmpty(mTitle)) mWebHolder.title else mTitle)
                }
            } else {
                setTitle(mWebHolder.title)
            }
        }
    }

    private fun toggleCollect() {
        if (isCollect()) uncollect() else collect()
    }

    private fun collect() {
        var entity = findCollected()
        if (entity != null) {
            if (entity.isCollect) {
                resetCollect()
                return
            }
        }
        if (entity == null) {
            entity = newCollectArticleEntity()
        }
        presenter.collect(entity)
    }

    private fun uncollect() {
        val entity = findCollected()
        if (entity == null) {
            resetCollect()
            return
        }
        if (!entity.isCollect) {
            resetCollect()
            return
        }
        presenter.uncollect(entity)
    }

    override fun collectSuccess(entity: CollectArticleEntity) {
        resetCollect()
    }

    override fun collectFailed(msg: String) {
        ToastMaker.showShort(msg)
        resetCollect()
    }

    override fun uncollectSuccess(entity: CollectArticleEntity) {
        resetCollect()
    }

    override fun uncollectFailed(msg: String) {
        ToastMaker.showShort(msg)
        resetCollect()
    }

    override fun isAddedReadLaterSuccess(data: ReadLaterModel) {
        if (TextUtils.equals(data.link, mWebHolder.url)) {
            // 原代码此处为空实现
        }
    }
}