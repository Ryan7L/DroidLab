package com.ryan.wanandroid.module.main.activity

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.Editable
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import androidx.annotation.NonNull
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.InputMethodUtils
import com.ryan.droidlab.utils.LogUtils
import com.ryan.droidlab.utils.listener.OnClickListener2
import com.ryan.droidlab.utils.listener.SimpleTextWatcher
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityShareArticleBinding
import com.ryan.wanandroid.module.main.presenter.ShareArticlePresenter
import com.ryan.wanandroid.module.main.view.ShareArticleView
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.UserUtils
import com.ryan.wanandroid.utils.web.WebHolder
import per.goweii.rxhttp.request.base.BaseBean
import androidx.core.net.toUri

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class ShareArticleActivity : BaseActivity<ShareArticlePresenter, ActivityShareArticleBinding>(), ShareArticleView {

    companion object {
        private val TAG = ShareArticleActivity::class.java.simpleName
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
            val intent = Intent(context, ShareArticleActivity::class.java).apply {
                putExtra("title", title)
                putExtra("link", link)
            }
            context.startActivity(intent)
        }
    }

    private var mWebHolder: WebHolder? = null

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityShareArticleBinding.inflate(inflater)

    override fun initPresenter() = ShareArticlePresenter()

    override fun initView() {
        binding.tvOpen.setOnClickListener(this)
        binding.tvRefresh.setOnClickListener(this)
        binding.tvShare.setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                val title = binding.etTitle.text.toString()
                if (TextUtils.isEmpty(title)) {
                    binding.etTitle.requestFocus()
                    return
                }
                val link = binding.etLink.text.toString()
                if (TextUtils.isEmpty(link)) {
                    binding.etLink.requestFocus()
                    return
                }
                InputMethodUtils.hide(binding.etLink)
                presenter.shareArticle(title, link)
            }
        })

        val link = intent.getStringExtra("link")
        if (!TextUtils.isEmpty(link)) {
            binding.etLink.setText(link)
        }
        val title = intent.getStringExtra("title")
        if (TextUtils.isEmpty(title)) {
            refreshTitle(link)
        } else {
            resetTitle(title!!)
        }

        binding.etLink.addTextChangedListener(object : SimpleTextWatcher() {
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
            mWebHolder = WebHolder.with(this, binding.wc)
                .setOnPageTitleCallback(object : WebHolder.OnPageTitleCallback {
                    override fun onReceivedTitle(@NonNull title: String) {
                        resetTitle(title)
                    }
                })
                .loadUrl(url)
        } else {
            mWebHolder?.loadUrl(url)
        }
    }

    private fun resetTitle(title: String) {
        if (TextUtils.equals(binding.etTitle.text.toString(), title)) return
        binding.etTitle.setText(title)
        binding.etTitle.setSelection(title.length)
    }

    override fun onClick(v: View) {
        super.onClick(v)
    }

    override fun onClick2(v: View) {
        when (v.id) {
            R.id.tv_refresh -> refreshTitle(binding.etLink.text.toString())
            R.id.tv_open -> {
                UrlOpenUtils.with(binding.etLink.text.toString())
                    .title(binding.etTitle.text.toString())
                    .open(context)
            }
        }
    }

    override fun shareArticleSuccess(code: Int, data: BaseBean) {
        finish()
    }

    override fun shareArticleFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
    }
}