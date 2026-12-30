package per.goweii.wanandroid.core.ad

import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.admanager.AdManagerAdRequest
import per.goweii.wanandroid.core.log.AppLogger


class BannerAdProvider(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val adUnitId: String,
    private val adSize: AdSize = AdSize.getCurrentOrientationInlineAdaptiveBannerAdSize(context, 320)
) {
    companion object {
        private const val TAG = "BannerAdProvider"

        private const val TEST_ID = "ca-app-pub-3940256099942544/9214589741"

        fun test(context: Context, lifecycleOwner: LifecycleOwner): NativeAdProvider {
            return NativeAdProvider(
                context = context,
                lifecycleOwner = lifecycleOwner,
                adUnitID = TEST_ID,
            )
        }
    }

    private var adView: AdView? = null

    var onAdLoaded: (() -> Unit)? = null

    init {
        if (lifecycleOwner.lifecycle.currentState != Lifecycle.State.DESTROYED) {
            val adView = AdView(context)
            adView.adUnitId = adUnitId
            adView.setAdSize(adSize)

            adView.adListener = object : AdListener() {
                override fun onAdClicked() {
                    AppLogger.d("onAdClicked", TAG)
                }

                override fun onAdClosed() {
                    AppLogger.d("onAdClosed", TAG)
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    AppLogger.d(adError.toString(), TAG)
                }

                override fun onAdImpression() {
                    AppLogger.d("onAdImpression", TAG)
                }

                override fun onAdLoaded() {
                    AppLogger.d("onAdLoaded: ${adView.responseInfo}", TAG)
                    onAdLoaded?.invoke()
                }

                override fun onAdOpened() {
                    AppLogger.d("onAdOpened", TAG)
                }
            }

            this.adView = adView

            val adRequest = AdManagerAdRequest.Builder().build()
            adView.loadAd(adRequest)
            AppLogger.d("loadAd", TAG)
        }

        lifecycleOwner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                super.onDestroy(owner)
                detachFromContainer()
                adView?.destroy()
                adView = null
            }
        })
    }

    fun attachToContainer(adContainerView: FrameLayout) {
        if (adView == null) return
        detachFromContainer()
        adContainerView.removeAllViews()
        adContainerView.addView(adView!!)
    }

    private fun detachFromContainer() {
        if (adView == null) return
        val parent = adView!!.parent
        if (parent is ViewGroup) {
            parent.removeView(adView)
        }
    }
}