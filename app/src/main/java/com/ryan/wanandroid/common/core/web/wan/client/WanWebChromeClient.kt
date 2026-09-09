package com.ryan.wanandroid.common.core.web.wan.client

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.ProgressBar
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ryan.wanandroid.common.core.web.core.WebViewCallbackManager
import per.goweii.anylayer.DecorLayer
import per.goweii.anylayer.ext.NullAnimatorCreator

/**
 * WebChromeClient 实现：处理标题、进度条及全屏视频播放。
 *
 * 从 [com.ryan.wanandroid.common.core.web.WebViewWrapper] 中提取为独立类。
 * 通过 [Host] 接口与 WebViewWrapper 通信，避免直接持有其引用。
 */
class WanWebChromeClient(
    private val activity: Activity,
    private val progressBar: ProgressBar,
    private val callbacks: WebViewCallbackManager,
    private val host: Host,
) : WebChromeClient() {

    /** 供 WanWebChromeClient 访问 WebViewWrapper 状态的接口。 */
    interface Host {
        var isProgressShown: Boolean
        var isPageScrollEnd: Boolean
        fun updateCurrentTitle(url: String, title: String): Boolean
    }

    private var customViewLayer: DecorLayer? = null
    private var customViewCallback: CustomViewCallback? = null
    private var oldActivityOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

    override fun onReceivedTitle(view: WebView, title: String) {
        super.onReceivedTitle(view, title)
        if (view.url?.let { host.updateCurrentTitle(it, title) } == true) {
            callbacks.onPageTitleCallback?.onReceivedTitle(title)
        }
    }

    override fun onProgressChanged(view: WebView, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        host.isPageScrollEnd = false

        if (newProgress < 30) {
            if (!host.isProgressShown) {
                host.isProgressShown = true
                onShowProgress()
            }
            triggerProgressChanged(newProgress)
        } else if (newProgress > 80) {
            triggerProgressChanged(newProgress)
            if (host.isProgressShown) {
                host.isProgressShown = false
                onHideProgress()
            }
        } else {
            triggerProgressChanged(newProgress)
        }
    }

    private fun onShowProgress() {
        showProgressUI()
        callbacks.onPageProgressCallback?.onShowProgress()
    }

    private fun triggerProgressChanged(progress: Int) {
        setProgressUI(progress)
        callbacks.onPageProgressCallback?.onProgressChanged(progress)
    }

    private fun onHideProgress() {
        hideProgressUI()
        callbacks.onPageProgressCallback?.onHideProgress()
    }

    private fun setProgressUI(progress: Int) {
        progressBar.setProgress(progress, true)
    }

    private fun showProgressUI() {
        progressBar.animate().alpha(1f).setDuration(200)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationStart(animation: Animator) {
                    progressBar.visibility = View.VISIBLE
                    setProgressUI(0)
                }
            }).start()
    }

    private fun hideProgressUI() {
        progressBar.animate().alpha(0f).setDuration(200)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    setProgressUI(100)
                    progressBar.visibility = View.GONE
                }
            }).start()
    }

    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
        customViewLayer?.dismiss()
        customViewCallback?.onCustomViewHidden()

        customViewCallback = callback
        customViewLayer = DecorLayer(activity).apply {
            setLevel(Int.MAX_VALUE)
            setAnimator(NullAnimatorCreator())
            view.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            child = view
            show()
        }

        oldActivityOrientation = activity.requestedOrientation
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        val insetsController =
            WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onHideCustomView() {
        customViewLayer?.dismiss()
        customViewLayer = null

        customViewCallback?.onCustomViewHidden()
        customViewCallback = null

        activity.requestedOrientation = oldActivityOrientation
        val insetsController =
            WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        insetsController.show(WindowInsetsCompat.Type.systemBars())
    }
}
