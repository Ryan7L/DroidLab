package com.ryan.wanandroid.ui.module.main.ui.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import androidx.activity.viewModels
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.BuildConfig
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityWebBinding
import com.ryan.wanandroid.model.entity.BookmarkEntity
import com.ryan.wanandroid.model.model.CollectArticleEntity
import com.ryan.wanandroid.model.model.WebModel
import com.ryan.wanandroid.ui.dialog.ArticleShareDialog
import com.ryan.wanandroid.ui.dialog.WebGuideDialog
import com.ryan.wanandroid.ui.dialog.WebMenuDialog
import com.ryan.wanandroid.ui.dialog.WebQuickDialog
import com.ryan.wanandroid.ui.module.main.vm.WebViewModel
import com.ryan.wanandroid.utils.GuideSPUtils
import com.ryan.wanandroid.utils.router.Router
import com.ryan.wanandroid.utils.utils.CopyUtils
import com.ryan.wanandroid.utils.utils.InputMethodUtils
import com.ryan.wanandroid.utils.utils.IntentUtils
import com.ryan.wanandroid.utils.utils.listener.OnClickListener2
import com.ryan.wanandroid.utils.web.WebHolder
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.CoroutineScope
import per.goweii.anylayer.Layer
import per.goweii.swipeback.SwipeBackAbility
import java.net.URLEncoder

/**
 * 网页界面
 *
 */
class WebActivity : BaseMvvmActivity(), SwipeBackAbility.OnlyEdge, SwipeBackAbility.ForceEdge {
    
    override val vb: ActivityWebBinding by viewBinding(ActivityWebBinding::inflate)
    override val vm: WebViewModel by viewModels {
        WebViewModel.Factory
    }
    
    companion object {
        fun start(
            context: Context, webModel: WebModel
        ) {
            val intent = Intent(context, WebActivity::class.java).apply {
                putExtra("webModel", webModel)
                
            }
            context.startActivity(intent)
        }
    }
    
    private lateinit var webModel: WebModel
    
    private var webGuideDialog: WebGuideDialog? = null
    private lateinit var webHolder: WebHolder
    private var webQuickDialog: WebQuickDialog? = null
    
    override fun swipeBackOnlyEdge() = true
    override fun swipeBackForceEdge() = true
    
    
    override fun initViews() {
        val uri = Router.getUriFrom(intent)
        if (uri != null) {
            webModel.url = uri.toString()
        } else {
            webModel = intent.getParcelableExtra("webModel") ?: WebModel()
        }
        
        val collected = webModel.collected
        if (collected) {
            val entity = CollectArticleEntity().apply {
                articleId = webModel.articleId
                collectId = webModel.collectId
                title = webModel.title
                author = webModel.author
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
                if (webHolder.canGoBack()) {
                    webHolder.goBack()
                } else {
                    finish()
                }
            }
        })
        
        vb.ivForward.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                if (webHolder.canGoForward()) {
                    webHolder.goForward()
                }
            }
        })
        
        vb.wc.setOnTouchDownListener {
            vb.ab.getView<EditText>(R.id.et_title).clearFocus()
        }
        
        vb.wc.setOnDoubleClickListener { _, _ -> collect() }
        
        vb.ab.getView<EditText>(R.id.et_title).let { etTitle ->
            vb.ab.getView<ImageView>(R.id.iv_into).setOnClickListener {
                val url = etTitle.text.toString()
                if (!TextUtils.isEmpty(url)) {
                    val parsedUri = url.toUri()
                    if (TextUtils.equals(
                            parsedUri.scheme, "http"
                        ) || TextUtils.equals(parsedUri.scheme, "https")
                    ) {
                        webHolder.loadUrl(url)
                    }
                }
                etTitle.clearFocus()
            }
            
            etTitle.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO) {
                    vb.ab.getView<ImageView>(R.id.iv_into).performClick()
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
        
        vb.ab.getView<CollectView>(R.id.cv_collect)
            .setOnClickListener(CollectView.OnClickListener { v ->
                if (v.isChecked) {
                    collect()
                } else {
                    uncollect()
                }
            })
        
        ViewCompat.setOnApplyWindowInsetsListener(vb.flBottomBar) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            vb.flBottomBar.setPadding(0, 0, 0, b)
            insets
        }
    }
    
    override fun loadData() {
        val etTitle = vb.ab.getView<EditText>(R.id.et_title)
        val ivBack = vb.ivBack
        val ivForward = vb.ivForward
        
        webHolder = WebHolder.with(this, vb.wc).setOnPageTitleCallback { title ->
            updateTitle()
            vm.updateReadRecordTitle(webHolder.url, title)
        }.setOnPageLoadCallback(object : WebHolder.OnPageLoadCallback {
            override fun onPageStarted() {
                etTitle.clearFocus()
                vm.addReadRecord(webHolder.url, webHolder.title, webHolder.percent)
            }
            
            override fun onPageFinished() {
                vm.updateReadRecordTitle(webHolder.url, webHolder.title)
                showWebGuideDialogIfNeeded()
                val uri = webHolder.url.toUri()
                val message = uri.getQueryParameter("scrollToKeywords")
                if (!TextUtils.isEmpty(message)) {
                    webHolder.scrollToKeywords(message!!.split(","))
                }
            }
        }).setOnHistoryUpdateCallback {
            resetCollect()
            if (webHolder.canGoBack()) {
                ivBack.setImageResource(R.drawable.ic_back)
            } else {
                ivBack.setImageResource(R.drawable.ic_close)
            }
            switchIconEnable(ivForward, webHolder.canGoForward())
        }.setOnPageProgressCallback(object : WebHolder.OnPageProgressCallback {
            override fun onShowProgress() {}
            override fun onProgressChanged(progress: Int) {}
            override fun onHideProgress() {
                vm.isAddedReadLater(webHolder.url)
            }
        })
        
        webHolder.loadUrl(webModel.url)
        
        webHolder.setOnPageScrollEndListener {
            if (isReadLater()) {
                vm.deleteReadLater(webHolder.url)
            }
        }
        
        webHolder.setOnPageScrollChangeListener { percent ->
            vm.updateReadRecordPercent(
                webHolder.url, percent
            )
        }
    }
    
    private fun showWebGuideDialogIfNeeded() {
        if (GuideSPUtils.isWebGuideShown) return
        if (webGuideDialog != null) return
        webGuideDialog = WebGuideDialog(this).apply {
            addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                override fun onShow(layer: Layer) {}
                override fun onDismiss(layer: Layer) {
                    GuideSPUtils.isWebGuideShown = true
                    webGuideDialog = null
                }
            })
            show()
        }
    }
    
    private fun showQuickDialog() {
        if (webQuickDialog == null) {
            
            webQuickDialog = WebQuickDialog(vb.ab).onBrowser {
                IntentUtils.openBrowser(this@WebActivity, webModel.url)
            }.onWanPwd {
                val url = URLEncoder.encode(webHolder.url)
                val key = String.Companion.format(
                    BuildConfig.WANPWD_FORMAT, BuildConfig.WANPWD_TYPE_WEB, url
                )
                val text = getString(R.string.your_friend_shared_a_link_with_you, key)
                CopyUtils.copyText(text)
                ToastMaker.showShort(getString(R.string.copied))
            }.onCopyLink {
                CopyUtils.copyText(webHolder.url)
                ToastMaker.showShort(getString(R.string.copied))
            }.apply {
                addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) {
                        vb.ab.getView<EditText>(R.id.et_title).clearFocus()
                    }
                })
            }
        }
        webQuickDialog?.show()
    }
    
    private fun dismissQuickDialog() {
        webQuickDialog?.dismiss()
    }
    
    private fun showMenuDialog() {
        WebMenuDialog.show(
            this,
            webHolder.url,
            isCollect(),
            isReadLater(),
            object : WebMenuDialog.OnMenuClickListener {
                override fun onShareArticle() {
                    ExternalArticleShareActivity.start(
                        this@WebActivity, webHolder.title, webHolder.url
                    )
                }
                
                override fun onCollect() {
                    toggleCollect()
                }
                
                override fun onReadLater() {
                    if (isReadLater()) {
                        vm.deleteReadLater(webHolder.url)
                    } else {
                        vm.addReadLater(webHolder.url, webHolder.title)
                    }
                }
                
                override fun onHome() {
                    var step = 0
                    while (webHolder.canGoBackOrForward(step - 1)) step--
                    webHolder.goBackOrForward(step)
                }
                
                override fun onRefresh() {
                    webHolder.reload()
                }
                
                override fun onGoTop() {
                    webHolder.goTop()
                }
                
                override fun onCloseActivity() {
                    finish()
                }
                
                override fun onShare() {
                    webHolder.getShareInfo { url, covers, title, desc ->
                        ArticleShareDialog(
                            this@WebActivity, covers, title, desc, url
                        ).show()
                    }
                }
            })
    }
    
    private fun updateTitle() {
        val etTitle = vb.ab.getView<EditText>(R.id.et_title)
        etTitle.tag = webHolder.url
        if (etTitle.hasFocus()) {
            etTitle.setText(webHolder.url)
        } else {
            if (!TextUtils.isEmpty(webHolder.title)) {
                etTitle.setText(webHolder.title)
            } else {
                etTitle.setText(webHolder.url)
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
        webHolder.onPause()
        super.onPause()
    }
    
    override fun onResume() {
        webHolder.onResume()
        super.onResume()
    }
    
    override fun onDestroy() {
        webHolder.onDestroy(true)
        super.onDestroy()
    }
    
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (webHolder.handleKeyEvent(keyCode, event)) return true
        return super.onKeyDown(keyCode, event)
    }
    
    private fun isCollect(): Boolean {
        return findCollected()?.isCollect ?: false
    }
    
    private fun isReadLater(): Boolean {
        return findReadLater() != null
    }
    
    private fun findCollected(): CollectArticleEntity? {
        return vm.findCollected(webHolder.url)
    }
    
    private fun findReadLater(): BookmarkEntity? {
        return vm.findReadLater(webHolder.url)
    }
    
    private fun newCollectArticleEntity(): CollectArticleEntity {
        return CollectArticleEntity().apply {
            isCollect = false
            val url = webHolder.url
            setUrl(url)
            if (TextUtils.equals(url, webModel.url)) {
                collectId = webModel.collectId
                if (webModel.articleId > 0) {
                    articleId = webModel.articleId
                } else {
                    author = webModel.author
                    title =
                        if (TextUtils.isEmpty(webModel.title)) webHolder.title else webModel.title
                }
            } else {
                title = webHolder.title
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
        vm.unCollect(entity)
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        
        vm.bookmarkEvent.collectIn(scope) {
            val msgId = if (it.isAdd) {
                if (it.result.isSuccess) R.string.added_to_my_bookmarks else R.string.failed_to_add_my_bookmarks
            } else {
                if (it.result.isSuccess) R.string.moved_out_of_my_bookmarks else R.string.failed_to_move_out_of_my_bookmarks
            }
            ToastMaker.showShort(getString(msgId))
        }
        
        vm.isAddReadLaterEvent.collectIn(scope) {
            isAddedReadLaterSuccess(it)
        }
        vm.collectEvent.collectIn(scope) { result ->
            result.data.onSuccess {
                if (result.isCollected) {
                    collectSuccess()
                } else {
                    uncollectSuccess()
                }
            }.onFailure {
                if (result.isCollected) {
                    collectFailed(it.message ?: "")
                } else {
                    uncollectFailed(it.message ?: "")
                }
            }
        }
    }
    
    private fun collectSuccess() {
        resetCollect()
    }
    
    private fun collectFailed(msg: String) {
        ToastMaker.showShort(msg)
        resetCollect()
    }
    
    private fun uncollectSuccess() {
        resetCollect()
    }
    
    private fun uncollectFailed(msg: String) {
        ToastMaker.showShort(msg)
        resetCollect()
    }
    
    private fun isAddedReadLaterSuccess(data: BookmarkEntity) {
        if (TextUtils.equals(data.link, webHolder.url)) {
            // 原代码此处为空实现
        }
    }
}