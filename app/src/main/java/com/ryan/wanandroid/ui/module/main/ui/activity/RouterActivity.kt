package com.ryan.wanandroid.ui.module.main.ui.activity

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import androidx.appcompat.app.AppCompatActivity
import com.ryan.devdroid.common.manager.ActivityStackManager
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.utils.LogUtils
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection

/**
 * 路由页面
 *
 */
class RouterActivity : AppCompatActivity(), SwipeBackAbility.Direction, Runnable {
    
    companion object {
        private val TAG = RouterActivity::class.java.simpleName
    }
    
    private var mHandler: Handler? = null
    
    @SwipeBackDirection
    override fun swipeBackDirection() = 0
    
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ma: Activity? =
            ActivityStackManager.findActivity<MainActivity>()//WanApp.findActivity(MainActivity::class.java)
        LogUtils.i(TAG, "findActivity=$ma")
        if (ma == null) {
            LogUtils.i(TAG, "start MainActivity")
            MainActivity.start(this)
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
        val ma: Activity? = ActivityStackManager.findActivity<MainActivity>()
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
        UrlOpenUtils.with(data.toString()).open(this)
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
            ExternalArticleShareActivity.start(this, msg, url)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}