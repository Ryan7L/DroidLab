package per.goweii.wanandroid.utils

import per.goweii.wanandroid.BuildConfig
import per.goweii.wanandroid.core.util.AppInfoUtils
import per.goweii.wanandroid.core.util.SPUtils
import per.goweii.wanandroid.feature.main.model.UpdateBean
import java.util.Calendar

/**
 * 应用更新检测（原 `UpdateUtils.java` 的 Kotlin 化）。
 */
class UpdateUtils private constructor() {

    private val spUtils = SPUtils.newInstance(SP_NAME)

    fun isEnabled(): Boolean = BuildConfig.ENABLE_IN_APP_UPDATE

    fun ignore(versionCode: Int) {
        spUtils.save(KEY_VERSION_CODE, versionCode)
        spUtils.save(KEY_TIME, System.currentTimeMillis())
    }

    fun shouldUpdate(updateBean: UpdateBean): Boolean {
        if (!isEnabled()) return false
        return shouldUpdate(updateBean.version_code, updateBean.version_name)
    }

    fun shouldUpdate(versionCode: Int, versionName: String): Boolean {
        if (!isEnabled()) return false
        if (!isNewest(versionCode, versionName)) return false
        val ignoreCode = spUtils.get(KEY_VERSION_CODE, 0)
        if (versionCode > ignoreCode) return true
        val currTime = System.currentTimeMillis()
        val ignoreTime = spUtils.get(KEY_TIME, 0L)
        val duration = SettingUtils.getInstance().updateIgnoreDuration
        return currTime - ignoreTime > duration
    }

    fun shouldForceUpdate(updateBean: UpdateBean): Boolean {
        if (!isEnabled()) return false
        return shouldForceUpdate(
            updateBean.isForce,
            updateBean.version_code, updateBean.version_name,
            updateBean.last_force_version_code, updateBean.last_force_version_name,
        )
    }

    fun shouldForceUpdate(
        netCurrIsForce: Boolean,
        netCurrVersionCode: Int, netCurrVersionName: String,
        netLastForceVersionCode: Int, netLastForceVersionName: String,
    ): Boolean {
        if (!isEnabled()) return false
        val isLastForceNewest = isNewest(netLastForceVersionCode, netLastForceVersionName)
        if (isLastForceNewest) return true
        val isCurrNewest = isNewest(netCurrVersionCode, netCurrVersionName)
        if (isCurrNewest) return netCurrIsForce
        return false
    }

    fun ignoreBeta(versionName: String, versionCode: Int) {
        spUtils.save(KEY_BETA_VERSION_NAME, versionName)
        spUtils.save(KEY_BETA_VERSION_CODE, versionCode)
        spUtils.save(KEY_BETA_TIME, System.currentTimeMillis())
    }

    fun shouldUpdateBeta(updateBean: UpdateBean): Boolean {
        if (!isEnabled()) return false
        return shouldUpdateBeta(updateBean.version_code, updateBean.version_name)
    }

    fun shouldUpdateBeta(versionCode: Int, versionName: String): Boolean {
        if (!isEnabled()) return false
        if (!isNewest(versionCode, versionName)) return false
        val ignoreCode = spUtils.get(KEY_BETA_VERSION_CODE, 0)
        if (versionCode > ignoreCode) return true
        val ignoreName = spUtils.get(KEY_BETA_VERSION_NAME, "")
        val ignoreBetaCode = getBetaCode(ignoreName)
        val betaCode = getBetaCode(versionName)
        if (betaCode > ignoreBetaCode) return true
        val currTime = System.currentTimeMillis()
        val ignoreTime = spUtils.get(KEY_BETA_TIME, 0L)
        val duration = SettingUtils.getInstance().updateIgnoreDuration
        return currTime - ignoreTime > duration
    }

    fun isNewest(updateBean: UpdateBean): Boolean {
        val localCode = AppInfoUtils.getVersionCode()
        val localName = AppInfoUtils.getVersionName()
        return isNewest(localCode, localName, updateBean.version_code, updateBean.version_name)
    }

    fun isNewest(netCode: Int, netName: String): Boolean {
        val localCode = AppInfoUtils.getVersionCode()
        val localName = AppInfoUtils.getVersionName()
        return isNewest(localCode, localName, netCode, netName)
    }

    fun isNewest(oldCode: Int, oldName: String, newCode: Int, newName: String): Boolean {
        if (newCode > oldCode) return true
        if (newCode < oldCode) return false
        val localBeta = oldName.contains(BETA)
        val netBeta = newName.contains(BETA)
        if (!localBeta) return false
        if (!netBeta) return true
        val localBetaCode = getBetaCode(oldName)
        val netBetaCode = getBetaCode(newName)
        return netBetaCode > localBetaCode
    }

    private fun getBetaCode(versionName: String): Int {
        var betaCode = 0
        if (versionName.contains(BETA)) {
            val betaSub = versionName.split(BETA)
            if (betaSub.size == 2) {
                try {
                    betaCode = betaSub[1].toInt()
                } catch (ignore: Exception) {
                }
            }
        }
        return betaCode
    }

    fun isTodayChecked(): Boolean {
        val last = spUtils.get(KEY_LAST_CHECK_TIME, 0L)
        val curr = System.currentTimeMillis()
        spUtils.save(KEY_LAST_CHECK_TIME, curr)
        val lastCal = Calendar.getInstance()
        lastCal.timeInMillis = last
        val currCal = Calendar.getInstance()
        currCal.timeInMillis = curr
        return lastCal.get(Calendar.YEAR) == currCal.get(Calendar.YEAR) &&
            lastCal.get(Calendar.MONTH) == currCal.get(Calendar.MONTH) &&
            lastCal.get(Calendar.DAY_OF_MONTH) == currCal.get(Calendar.DAY_OF_MONTH)
    }

    companion object {
        private const val SP_NAME = "update"
        private const val KEY_LAST_CHECK_TIME = "KEY_LAST_CHECK_TIME"
        private const val KEY_VERSION_CODE = "KEY_VERSION_CODE"
        private const val KEY_TIME = "KEY_TIME"
        private const val KEY_BETA_VERSION_CODE = "KEY_BETA_VERSION_CODE"
        private const val KEY_BETA_VERSION_NAME = "KEY_BETA_VERSION_NAME"
        private const val KEY_BETA_TIME = "KEY_TEST_TIME"
        private const val BETA = "beta"

        @Volatile
        private var INSTANCE: UpdateUtils? = null

        @JvmStatic
        fun getInstance(): UpdateUtils {
            if (INSTANCE == null) {
                synchronized(UpdateUtils::class.java) {
                    if (INSTANCE == null) INSTANCE = UpdateUtils()
                }
            }
            return INSTANCE!!
        }
    }
}
