package per.goweii.wanandroid.utils

import per.goweii.wanandroid.core.util.SPUtils
import per.goweii.wanandroid.feature.main.model.AdvertBean
import java.util.Calendar

/**
 * 广告展示频次控制（原 `ADUtils.java` 的 Kotlin 化）。
 */
class ADUtils private constructor() {

    private val spUtils = SPUtils.newInstance(SP_NAME)

    fun shouldShowAD(advertBean: AdvertBean): Boolean {
        val showMode = AdvertBean.ShowMode.from(advertBean.showMode)
        var shouldShow = false
        when (showMode) {
            AdvertBean.ShowMode.DO_NOT_SHOW -> shouldShow = false
            AdvertBean.ShowMode.ONCE_OF_DAY -> shouldShow = !isADShownToday()
            AdvertBean.ShowMode.EVERY_TIME -> shouldShow = true
        }
        if (shouldShow) {
            shouldShow = advertBean.shouldShowAtNow()
        }
        return shouldShow
    }

    fun isADShownToday(): Boolean {
        val showTime = spUtils.get(KEY_AD, 0L)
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
        spUtils.save(KEY_AD, System.currentTimeMillis())
    }

    companion object {
        private const val SP_NAME = "ad"
        private const val KEY_AD = "KEY_AD"

        private val INSTANCE = ADUtils()

        @JvmStatic
        fun getInstance(): ADUtils = INSTANCE
    }
}
