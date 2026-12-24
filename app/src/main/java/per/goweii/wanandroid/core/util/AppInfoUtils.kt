package per.goweii.wanandroid.core.util

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.text.TextUtils
import androidx.core.content.pm.PackageInfoCompat

/**
 * 应用信息工具（原 `AppInfoUtils.java` 的 Kotlin 化，保留 Java 静态调用兼容）。
 */
object AppInfoUtils {
    @JvmStatic
    fun getAppName(): String {
        var appName = ""
        try {
            val packageInfo = Utils.getAppContext().applicationContext.packageManager
                .getPackageInfo(Utils.getAppContext().packageName, 0)
            appName = Utils.getAppContext().getString(packageInfo.applicationInfo!!.labelRes)
        } catch (e: PackageManager.NameNotFoundException) {
            e.printStackTrace()
        }
        return appName
    }

    /** 获取本地软件版本号 code。 */
    @JvmStatic
    fun getVersionCode(): Int {
        var localVersion = 0
        try {
            val packageInfo = Utils.getAppContext().packageManager
                .getPackageInfo(Utils.getAppContext().packageName, 0)
            localVersion = PackageInfoCompat.getLongVersionCode(packageInfo).toInt()
        } catch (e: PackageManager.NameNotFoundException) {
            e.printStackTrace()
        }
        return localVersion
    }

    /** 获取本地软件版本号 name。 */
    @JvmStatic
    fun getVersionName(): String {
        var versionName = ""
        try {
            val packageInfo = Utils.getAppContext().applicationContext.packageManager
                .getPackageInfo(Utils.getAppContext().packageName, 0)
            versionName = packageInfo.versionName ?: ""
        } catch (e: PackageManager.NameNotFoundException) {
            e.printStackTrace()
        }
        return versionName
    }

    /** 判断应用是否已安装。 */
    @JvmStatic
    fun isAppInstalled(context: Context, packageName: String): Boolean =
        getAppInfo(context, packageName) != null

    @JvmStatic
    fun getAppInfo(context: Context, packageName: String): ApplicationInfo? {
        if (TextUtils.isEmpty(packageName)) return null
        return try {
            context.packageManager.getApplicationInfo(packageName, 0)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

    object PackageName {
        const val QQ = "com.tencent.mobileqq"
        const val WECHAT = "com.tencent.mm"
    }
}
