package per.goweii.wanandroid.core.config

import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.storage.SharedPrefsStore
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDisplayMode
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDto
import java.util.Calendar

/**
 * 广告展示频次控制。
 */
class AdvertPolicyStore private constructor() {

    private val prefs = SharedPrefsStore(AppManager.app, SP_NAME)

    fun shouldShowAD(advert: AdvertDto): Boolean {
        val shouldShow = when (advert.mode) {
            AdvertDisplayMode.DO_NOT_SHOW -> false
            AdvertDisplayMode.ONCE_OF_DAY -> !isADShownToday()
            AdvertDisplayMode.EVERY_TIME -> true
        }
        return shouldShow && advert.shouldShowAtNow()
    }

    fun isADShownToday(): Boolean {
        val showTime = prefs.getLong(KEY_AD, 0L)
        val currTime = System.currentTimeMillis()
        if (currTime - showTime > 24 * 60 * 60 * 1000L) {
            return false
        }
        val currCal = Calendar.getInstance()
        currCal.timeInMillis = currTime
        val showCal = Calendar.getInstance()
        showCal.timeInMillis = showTime
        if (currCal.get(Calendar.YEAR) != showCal.get(Calendar.YEAR)) return false
        if (currCal.get(Calendar.MONTH) != showCal.get(Calendar.MONTH)) return false
        if (currCal.get(Calendar.DAY_OF_MONTH) != showCal.get(Calendar.DAY_OF_MONTH)) return false
        return true
    }

    fun setAdShown() {
        prefs.putLong(KEY_AD, System.currentTimeMillis())
    }

    companion object {
        private const val SP_NAME = "ad"
        private const val KEY_AD = "KEY_AD"

        private val INSTANCE = AdvertPolicyStore()

        @JvmStatic
        fun getInstance(): AdvertPolicyStore = INSTANCE
    }
}
