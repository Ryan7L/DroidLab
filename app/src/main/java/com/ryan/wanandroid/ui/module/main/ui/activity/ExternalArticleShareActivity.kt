package com.ryan.wanandroid.ui.module.main.ui.activity

import android.content.Context
import android.content.Intent
import android.text.Editable
import android.text.TextUtils
import android.view.View
import androidx.activity.viewModels
import androidx.annotation.NonNull
import androidx.core.net.toUri
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.base.mvvm.vm.onError
import com.ryan.droidlab.core.base.mvvm.vm.onLoading
import com.ryan.droidlab.core.base.mvvm.vm.onSuccess
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.InputMethodUtils
import com.ryan.droidlab.utils.LogUtils
import com.ryan.droidlab.utils.listener.OnClickListener2
import com.ryan.droidlab.utils.listener.SimpleTextWatcher
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityShareArticleBinding
import com.ryan.wanandroid.ui.module.main.vm.ShareArticleViewModel
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.UserUtils
import com.ryan.wanandroid.utils.web.WebHolder
import kotlinx.coroutines.CoroutineScope

/**
 * 外部文章分享界面
 *
 *
 */
class ExternalArticleShareActivity : BaseMvvmActivity() {

    override val vb: ActivityShareArticleBinding by viewBinding(ActivityShareArticleBinding::inflate)

    override val vm: ShareArticleViewModel by viewModels()

    companion object {
        private val TAG = ExternalArticleShareActivity::class.java.simpleName

        @JvmStatic
        fun start(context: Context) {
            start(context, "")
        }

        @JvmStatic
        fun start(context: Context, link: String) {
            start(context, "", link)
        }

        @JvmStatic
        fun start(context: Context, title: String, link: String) {
            if (!UserUtils.getInstance().doIfLogin(context)) return
            val intent = Intent(context, ExternalArticleShareActivity::class.java).apply {
                putExtra("title", title)
                putExtra("link", link)
            }
            context.startActivity(intent)
        }
    }

    private var mWebHolder: WebHolder? = null


    override fun initViews() {
        vb.tvOpen.setOnClickListener(this)
        vb.tvRefresh.setOnClickListener(this)
        vb.tvShare.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                val title = vb.etTitle.text.toString()
                if (TextUtils.isEmpty(title)) {
                    vb.etTitle.requestFocus()
                    return
                }
                val link = vb.etLink.text.toString()
                if (TextUtils.isEmpty(link)) {
                    vb.etLink.requestFocus()
                    return

                }
                InputMethodUtils.hide(vb.etLink)
                vm.shareArticle(title, link)
            }
        })

        val link = intent.getStringExtra("link")
        if (!TextUtils.isEmpty(link)) {
            vb.etLink.setText(link)
        }
        val title = intent.getStringExtra("title")
        if (TextUtils.isEmpty(title)) {
            refreshTitle(link)
        } else {
            resetTitle(title!!)
        }

        vb.etLink.addTextChangedListener(object : SimpleTextWatcher() {
            override fun afterTextChanged(s: Editable) {
                refreshTitle(s.toString())
            }
        })
    }

    override fun loadData() {}

    override fun onResume() {
        super.onResume()
        mWebHolder?.onResume()
    }

    override fun onPause() {
        super.onPause()
        mWebHolder?.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        mWebHolder?.onDestroy(true)
    }

    private fun isCorrectUrl(url: String?): Boolean {
        if (TextUtils.isEmpty(url)) return false
        val uri = url?.toUri() ?: return false
        val scheme = uri.scheme
        if (!TextUtils.equals(scheme, "https") && !TextUtils.equals(scheme, "http")) return false
        return !TextUtils.isEmpty(uri.host)
    }

    private fun refreshTitle(url: String?) {
        LogUtils.i(TAG, "refreshTitle=$url")
        mWebHolder?.stopLoading()
        if (!isCorrectUrl(url)) {
            resetTitle("")
            return
        }
        if (mWebHolder == null) {
            mWebHolder = WebHolder.with(this, vb.wc)
                .setOnPageTitleCallback(object : WebHolder.OnPageTitleCallback {
                    override fun onReceivedTitle(@NonNull title: String) {
                        resetTitle(title)
                    }
                }).loadUrl(url)
        } else {
            mWebHolder?.loadUrl(url)
        }
    }

    private fun resetTitle(title: String) {
        if (TextUtils.equals(vb.etTitle.text.toString(), title)) return
        vb.etTitle.setText(title)
        vb.etTitle.setSelection(title.length)
    }


    override fun onSingleClick(v: View?) {
        super.onSingleClick(v)
        when (v?.id) {
            R.id.tv_refresh -> refreshTitle(vb.etLink.text.toString())
            R.id.tv_open -> {
                UrlOpenUtils.with(vb.etLink.text.toString()).title(vb.etTitle.text.toString())
                    .open(this)
            }
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
//        vm.event.collectIn(scope) {
//            it.onLoading {
//                showLoadingDialog()
//            }.onSuccess {
//                dismissLoadingDialog()
//                finish()
//            }.onError {e->
//                ToastMaker.showShort(e.message ?: "未知错误")
//            }
//        }
        vm.event.collectIn(scope) {
            it.onSuccess {
                dismissLoadingDialog()
                finish()
            }.onFailure {e->
                ToastMaker.showShort(e.message ?: "未知错误")
            }
        }
    }
}