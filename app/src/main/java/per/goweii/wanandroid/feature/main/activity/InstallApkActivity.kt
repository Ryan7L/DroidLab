package per.goweii.wanandroid.feature.main.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import per.goweii.wanandroid.app.runtime.ActivityStackManager
import per.goweii.wanandroid.core.ext.installApk
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.permission.PermissionHelper
import per.goweii.wanandroid.core.theme.LauncherIconManager
import per.goweii.wanandroid.core.theme.Skin
import per.goweii.wanandroid.ui.base.BaseActivity
import java.io.File

/**
 * APK 安装中转页（负责请求未知来源安装权限并处理非默认桌面图标的还原保护）。
 */
class InstallApkActivity : BaseActivity() {
    
    override val applyDefaultBottomSystemBarInset: Boolean = false
    
    private var apkFile: File? = null
    private var hasRequestedInstall: Boolean = false
    
    override fun initView(savedInstanceState: Bundle?) {
        val apkPath = intent.getStringExtra(EXTRA_APK_PATH)
        if (apkPath.isNullOrEmpty()) {
            finish()
            return
        }
        val file = File(apkPath)
        if (!file.exists()) {
            finish()
            return
        }
        apkFile = file
    }
    
    override fun onResume() {
        super.onResume()
        val file = apkFile
        if (file == null || !file.exists()) {
            finish()
            return
        }
        if (hasRequestedInstall) return
        hasRequestedInstall = true
        PermissionHelper.requestInstallPackages(this, object : PermissionHelper.PermissionCallback {
            override fun onGranted() {
                AppLogger.d("installApk", "LauncherIconManager")
                LauncherIconManager.installationPending = true
                if (!LauncherIconManager.isDefault(applicationContext)) {
                    ActivityStackManager.finishAll()
                    LauncherIconManager.update(applicationContext, Skin.DEFAULT)
                    start(this@InstallApkActivity, file)
                } else {
                    this@InstallApkActivity.installApk(file)
                    finish()
                }
            }
            
            override fun onDenied() {
                LauncherIconManager.installationPending = false
                finish()
            }
        })
    }
    
    companion object {
        private const val EXTRA_APK_PATH = "apk_path"
        
        @JvmStatic
        fun start(context: Context, apk: File) {
            val intent = Intent(context, InstallApkActivity::class.java).apply {
                putExtra(EXTRA_APK_PATH, apk.path)
            }
            context.startActivity(intent)
        }
    }
}
