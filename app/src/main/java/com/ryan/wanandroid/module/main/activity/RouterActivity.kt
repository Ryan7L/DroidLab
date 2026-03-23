package com.ryan.wanandroid.module.main.activity

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.LayoutInflater
import androidx.viewbinding.ViewBinding
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.core.mvp.MvpPresenter
import com.ryan.droidlab.utils.LogUtils
import com.ryan.wanandroid.common.WanApp
import com.ryan.wanandroid.utils.UrlOpenUtils
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection

/**
 * @author CuiZhen
 * @date 2019/5/7
 * GitHub: https://github.com/goweii
 */
class RouterActivity : BaseActivity<BasePresenter<*>, ViewBinding>(), SwipeBackAbility.Direction, Runnable {

    companion object {
        private val TAG = RouterActivity::class.java.simpleName
    }

    private var mHandler: Handler? = null

    @SwipeBackDirection
    override fun swipeBackDirection() = 0

    override fun initViewBinding(inflater: LayoutInflater): ViewBinding? = null

    override fun initPresenter(): BasePresenter<*>? = null

    override fun initView() {}

    override fun loadData() {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ma: Activity? = WanApp.findActivity(MainActivity::class.java)
        LogUtils.i(TAG, "findActivity=$ma")
        if (ma == null) {
            LogUtils.i(TAG, "start MainActivity")
            MainActivity.start(context)
            afterMainActivityStarted()
        } else {
            parseIntent(intent)
            finish()
        }
    }

    override fun onDestroy() {
        mHandler?.removeCallbacks(this)
        super.onDestroy()
    }

    private fun afterMainActivityStarted() {
        mHandler = Handler(Looper.getMainLooper())
        mHandler?.postDelayed(this, 100)
    }

    override fun run() {
        val ma: Activity? = WanApp.findActivity(MainActivity::class.java)
        LogUtils.i(TAG, "findActivity=$ma")
        if (ma == null) {
            mHandler?.postDelayed(this, 100)
        } else {
            parseIntent(intent)
            finish()
        }
    }

    private fun parseIntent(intent: Intent) {
        val action = intent.action
        LogUtils.d(TAG, "action=${intent.action}")
        if (action == null) return
        when (action) {
            Intent.ACTION_VIEW -> handleOpenUrl(intent.data)
            Intent.ACTION_SEND -> handleShareText(intent.getStringExtra(Intent.EXTRA_TEXT))
        }
    }

    private fun handleOpenUrl(data: Uri?) {
        LogUtils.d(TAG, "data=$data")
        if (data == null) return
        val scheme = data.scheme
        if (!TextUtils.equals(scheme, "http") && !TextUtils.equals(scheme, "https")) return
        UrlOpenUtils.with(data.toString()).open(context)
    }

    private fun handleShareText(sharedText: String?) {
        try {
            LogUtils.d(TAG, "sharedText=$sharedText")
            if (TextUtils.isEmpty(sharedText)) return
            var urlStartIndex = sharedText!!.indexOf("https://")
            if (urlStartIndex < 0) {
                urlStartIndex = sharedText.indexOf("http://")
            }
            if (urlStartIndex < 0) return
            val msg = if (urlStartIndex > 0) sharedText.substring(0, urlStartIndex - 1) else ""
            LogUtils.d(TAG, "sharedMsg=$msg")
            val urlBuilder = StringBuilder()
            for (i in urlStartIndex until sharedText.length) {
                val c = sharedText[i]
                if (c == ' ') break
                urlBuilder.append(c)
            }
            val url = urlBuilder.toString()
            LogUtils.d(TAG, "sharedUrl=$url")
            ShareArticleActivity.start(context, msg, url)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}