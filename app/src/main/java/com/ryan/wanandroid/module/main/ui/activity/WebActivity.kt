package com.ryan.wanandroid.module.main.ui.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ryan.wanandroid.common.core.router.Router
import com.ryan.wanandroid.common.core.web.core.WebViewCallbackManager
import com.ryan.wanandroid.common.core.web.core.WebViewPool
import com.ryan.wanandroid.common.core.web.core.view.WebContainer
import com.ryan.wanandroid.common.core.web.wan.WebViewWrapper
import com.ryan.wanandroid.common.core.web.wan.network.HostInterceptUtils
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.copy
import com.ryan.wanandroid.common.ext.hideKeyboard
import com.ryan.wanandroid.common.ext.openBrowser
import com.ryan.wanandroid.common.ext.showKeyboard
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.widget.CollectView
import com.ryan.wanandroid.domain.model.BookmarkModel
import com.ryan.wanandroid.domain.model.WebModel
import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityWebBinding
import com.ryan.wanandroid.model.CollectArticleEntity
import com.ryan.wanandroid.module.main.dialog.ArticleShareDialog
import com.ryan.wanandroid.module.main.dialog.ImagePreviewDialog
import com.ryan.wanandroid.module.main.dialog.WebGuideDialog
import com.ryan.wanandroid.module.main.dialog.WebMenuDialog
import com.ryan.wanandroid.module.main.dialog.WebQuickDialog
import com.ryan.wanandroid.module.main.vm.WebViewModel
import com.ryan.wanandroid.utils.GuideSPUtils
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.listener.OnClickListener2
import kotlinx.coroutines.CoroutineScope
import per.goweii.anylayer.Layer
import per.goweii.swipeback.SwipeBackAbility
import java.net.URLEncoder

/**
 * @author CuiZhen
 * @date 2019/5/15
 * GitHub: https://github.com/goweii
 */
class WebActivity : BaseMvvmActivity(), SwipeBackAbility.OnlyEdge, SwipeBackAbility.ForceEdge {
    
    override val vb: ActivityWebBinding by viewBinding(ActivityWebBinding::inflate)
    override val vm: WebViewModel by viewModels()
    
    companion object {
        fun start(
            context: Context,
            webModel: WebModel
        ) {
            val intent = Intent(context, WebActivity::class.java).apply {
                putExtra("webModel", webModel)
            }
            context.startActivity(intent)
        }
    }
    
    private var webModel: WebModel = WebModel()
    
    private var mWebGuideDialog: WebGuideDialog? = null
    private lateinit var mWebViewWrapper: WebViewWrapper
    private var mWebQuickDialog: WebQuickDialog? = null
    
    override fun swipeBackOnlyEdge() = true
    override fun swipeBackForceEdge() = true
    
    fun refreshSwipeBackOnlyEdge() {}
    
    
    override fun initViews() {
        val uri = Router.getUriFrom(intent)
        if (uri != null) {
            webModel = webModel.copy(url = uri.toString())
        } else {
            webModel = intent.getParcelableExtra<WebModel>("webModel") ?: WebModel()
        }
        
        val collected = intent.getBooleanExtra("collected", false)
        if (collected) {
            val entity = CollectArticleEntity().apply {
                articleId = webModel.id
                collectId = webModel.favoriteId
                title = webModel.title
                author = webModel.authorName
                url = webModel.url
                isCollect = true
            }
            vm.addCollected(entity)
        }
        
        vb.ivMenu.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                showMenuDialog()
            }
        })
        
        vb.ivBack.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                if (mWebViewWrapper.canGoBack) {
                    mWebViewWrapper.goBack()
                } else {
                    finish()
                }
            }
        })
        
        vb.ivForward.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                if (mWebViewWrapper.canGoForward) {
                    mWebViewWrapper.goForward()
                }
            }
        })
        
        vb.wc.setOnTouchDownListener {
            vb.ab.getView<android.widget.EditText>(R.id.et_title).clearFocus()
        }
        
        vb.wc.setOnDoubleClickListener(WebContainer.OnDoubleClickListener { x, y -> collect() })
        
        vb.ab.getView<android.widget.EditText>(R.id.et_title).let { etTitle ->
            vb.ab.getView<android.widget.ImageView>(R.id.iv_into).setOnClickListener {
                val url = etTitle.text.toString()
                if (!TextUtils.isEmpty(url)) {
                    val parsedUri = url.toUri()
                    if (TextUtils.equals(
                            parsedUri.scheme, "http"
                        ) || TextUtils.equals(parsedUri.scheme, "https")
                    ) {
                        mWebViewWrapper.loadUrl(url)
                    }
                }
                etTitle.clearFocus()
            }
            
            etTitle.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO) {
                    vb.ab.getView<android.widget.ImageView>(R.id.iv_into).performClick()
                    true
                } else {
                    false
                }
            }
            
            etTitle.setOnFocusChangeListener { _, hasFocus ->
                updateTitle()
                if (hasFocus) {
                    etTitle.showKeyboard()
                    showQuickDialog()
                } else {
                    etTitle.hideKeyboard()
                    dismissQuickDialog()
                }
            }
        }
        
        vb.ab.getView<CollectView>(R.id.cv_collect)
            .setOnClickListener(object : CollectView.OnClickListener {
                override fun onClick(v: CollectView) {
                    if (v.isChecked) {
                        collect()
                    } else {
                        uncollect()
                    }
                }
            })
        
        ViewCompat.setOnApplyWindowInsetsListener(vb.flBottomBar) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            vb.flBottomBar.setPadding(0, 0, 0, b)
            insets
        }
    }
    
    override fun loadData() {
        val etTitle = vb.ab.getView<android.widget.EditText>(R.id.et_title)
        val ivBack = vb.ivBack
        val ivForward = vb.ivForward
        
        mWebViewWrapper = WebViewPool.instance.obtainHolder(this,vb.wc)
            .setOnImageLongClick { imageUrl -> ImagePreviewDialog(this, imageUrl).show() }
            .setUrlHostPolicy { host ->
                when (SettingUtils.getInstance().urlInterceptType) {
                    HostInterceptUtils.TYPE_ONLY_WHITE -> !HostInterceptUtils.isWhiteHost(host)
                    HostInterceptUtils.TYPE_INTERCEPT_BLACK -> HostInterceptUtils.isBlackHost(host)
                    else -> false
                }
            }
            .setOnPageTitleCallback { title ->
                updateTitle()
                vm.updateReadRecordTitle(mWebViewWrapper.url, title)
            }.setOnPageLoadCallback(object : WebViewCallbackManager.OnPageLoadCallback {
                override fun onPageStarted() {
                    etTitle.clearFocus()
                    vm.addReadRecord(mWebViewWrapper.url, mWebViewWrapper.title, mWebViewWrapper.percent)
                }
                
                override fun onPageFinished() {
                    vm.updateReadRecordTitle(mWebViewWrapper.url, mWebViewWrapper.title)
                    showWebGuideDialogIfNeeded()
                    val uri = mWebViewWrapper.url.toUri()
                    val message = uri.getQueryParameter("scrollToKeywords")
                    if (!TextUtils.isEmpty(message)) {
                        mWebViewWrapper.scrollToKeywords(message!!.split(","))
                    }
                }
            }).setOnHistoryUpdateCallback {
                resetCollect()
                if (mWebViewWrapper.canGoBack) {
                    ivBack.setImageResource(R.drawable.ic_back)
                } else {
                    ivBack.setImageResource(R.drawable.ic_close)
                }
                switchIconEnable(ivForward, mWebViewWrapper.canGoForward)
            }.setOnPageProgressCallback(object : WebViewCallbackManager.OnPageProgressCallback {
                override fun onShowProgress() {}
                override fun onProgressChanged(progress: Int) {}
                override fun onHideProgress() {
                    vm.isAddedReadLater(mWebViewWrapper.url)
                }
            })
        
        mWebViewWrapper.loadUrl(webModel.url)
        
        mWebViewWrapper.setOnPageScrollEndListener {
            if (isReadLater()) {
                vm.deleteReadLater(mWebViewWrapper.url)
            }
        }
        
        mWebViewWrapper.setOnPageScrollChangeListener { percent ->
            vm.updateReadRecordPercent(
                mWebViewWrapper.url,
                percent
            )
        }
    }
    
    private fun showWebGuideDialogIfNeeded() {
        if (GuideSPUtils.getInstance().isWebGuideShown()) return
        if (mWebGuideDialog != null) return
        mWebGuideDialog = WebGuideDialog(this).apply {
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
            mWebQuickDialog = WebQuickDialog(vb.ab, object : WebQuickDialog.OnQuickClickListener {
                override fun onCopyLink() {
                    mWebViewWrapper.url.copy()
                    ToastMaker.showShort(getString(R.string.copied))
                }
                
                override fun onBrowser() {
                    this@WebActivity.openBrowser(webModel.url)
                }
                
                override fun onWanPwd() {
                    val url = URLEncoder.encode(mWebViewWrapper.url)
                    val content = getString(R.string.your_friend_shared_a_link_with_you)
                    val key = String.format(
                        BuildConfig.WANPWD_FORMAT, BuildConfig.WANPWD_TYPE_WEB, url
                    )
                    val s = StringBuilder().append(String.format(content, key))
//                    LogUtils.d("UserPageActivity", s)
                    s.toString().copy()
                    ToastMaker.showShort(getString(R.string.copied))
                }
            }).apply {
                addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) {
                        vb.ab.getView<android.widget.EditText>(R.id.et_title).clearFocus()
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
        WebMenuDialog.show(
            this,
            mWebViewWrapper.url,
            isCollect(),
            isReadLater(),
            object : WebMenuDialog.OnMenuClickListener {
                override fun onShareArticle() {
                    ShareArticleActivity.start(this@WebActivity, mWebViewWrapper.title, mWebViewWrapper.url)
                }
                
                override fun onCollect() {
                    toggleCollect()
                }
                
                override fun onReadLater() {
                    if (isReadLater()) {
                        vm.deleteReadLater(mWebViewWrapper.url)
                    } else {
                        vm.addReadLater(mWebViewWrapper.url, mWebViewWrapper.title)
                    }
                }
                
                override fun onHome() {
                    var step = 0
                    while (mWebViewWrapper.canGoBackOrForward(step - 1)) step--
                    mWebViewWrapper.goBackOrForward(step)
                }
                
                override fun onRefresh() {
                    mWebViewWrapper.reload()
                }
                
                override fun onGoTop() {
                    mWebViewWrapper.goTop()
                }
                
                override fun onCloseActivity() {
                    finish()
                }
                
                override fun onShare() {
                    mWebViewWrapper.getShareInfo { url, covers, title, desc ->
                        ArticleShareDialog(
                            this@WebActivity, covers, title, desc, url
                        ).show()
                    }
                }
            })
    }
    
    private fun updateTitle() {
        val etTitle = vb.ab.getView<android.widget.EditText>(R.id.et_title)
        etTitle.tag = mWebViewWrapper.url
        if (etTitle.hasFocus()) {
            etTitle.setText(mWebViewWrapper.url)
        } else {
            if (!TextUtils.isEmpty(mWebViewWrapper.title)) {
                etTitle.setText(mWebViewWrapper.title)
            } else {
                etTitle.setText(mWebViewWrapper.url)
            }
        }
    }
    
    private fun resetCollect() {
        vb.ab.getView<CollectView>(R.id.cv_collect).setChecked(isCollect(), true)
    }
    
    private fun switchIconEnable(view: View, enable: Boolean) {
        view.isEnabled = enable
        view.alpha = if (enable) 1.0f else 0.382f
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
        WebViewPool.instance.releaseHolder(mWebViewWrapper,true)
        super.onDestroy()
    }
    
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (mWebViewWrapper.handleKeyEvent(keyCode, event)) return true
        return super.onKeyDown(keyCode, event)
    }
    
    private fun isCollect(): Boolean {
        return findCollected()?.isCollect ?: false
    }
    
    private fun isReadLater(): Boolean {
        return findReadLater() != null
    }
    
    private fun findCollected(): CollectArticleEntity? {
        return vm.findCollected(mWebViewWrapper.url)
    }
    
    private fun findReadLater(): BookmarkModel? {
        return vm.findReadLater(mWebViewWrapper.url)
    }
    
    private fun newCollectArticleEntity(): CollectArticleEntity {
        return CollectArticleEntity().apply {
            setCollect(false)
            val url = mWebViewWrapper.url
            setUrl(url)
            if (TextUtils.equals(url, webModel.url)) {
                setCollectId(webModel.favoriteId)
                if (webModel.id > 0) {
                    setArticleId(webModel.id)
                } else {
                    setAuthor(webModel.authorName)
                    setTitle(if (TextUtils.isEmpty(webModel.title)) webModel.title else webModel.title)
                }
            } else {
                setTitle(mWebViewWrapper.title)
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
        vm.collect(entity)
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
        vm.uncollect(entity)
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.addReadLaterEvent.collectIn(scope) {
            it.onSuccess {
                ToastMaker.showShort(getString(R.string.added_to_my_bookmarks))
            }.onFailure {
                ToastMaker.showShort(getString(R.string.failed_to_add_my_bookmarks))
            }
        }
        vm.deleteReadLaterEvent.collectIn(scope) {
            it.onSuccess {
                ToastMaker.showShort(getString(R.string.moved_out_of_my_bookmarks))
                
            }.onFailure {
                ToastMaker.showShort(getString(R.string.failed_to_move_out_of_my_bookmarks))
                
            }
        }
        vm.isAddReadLaterEvent.collectIn(scope) {
            isAddedReadLaterSuccess(it)
        }
        vm.collectEvent.collectIn(scope) {
            it.onSuccess { data ->
                collectSuccess(data)
            }.onFailure { e ->
                collectFailed(e.message ?: "")
                
            }
        }
        vm.unCollectEvent.collectIn(scope) {
            it.onSuccess { data ->
                uncollectSuccess(data)
                
            }.onFailure { e ->
                uncollectFailed(e.message ?: "")
            }
        }
    }
    
    private fun collectSuccess(entity: CollectArticleEntity) {
        resetCollect()
    }
    
    private fun collectFailed(msg: String) {
        ToastMaker.showShort(msg)
        resetCollect()
    }
    
    private fun uncollectSuccess(entity: CollectArticleEntity) {
        resetCollect()
    }
    
    private fun uncollectFailed(msg: String) {
        ToastMaker.showShort(msg)
        resetCollect()
    }
    
    private fun isAddedReadLaterSuccess(data: BookmarkModel) {
        if (TextUtils.equals(data.url, mWebViewWrapper.url)) {
            // 原代码此处为空实现
        }
    }
}