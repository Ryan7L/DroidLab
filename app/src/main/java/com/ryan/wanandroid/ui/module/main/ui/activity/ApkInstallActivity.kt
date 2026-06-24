package com.ryan.wanandroid.ui.module.main.ui.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PersistableBundle
import android.text.TextUtils
import androidx.appcompat.app.AppCompatActivity
import com.ryan.devdroid.common.manager.ActivityStackManager
import com.ryan.wanandroid.utils.ThemeUtils
import com.ryan.wanandroid.utils.utils.LogUtils
import per.goweii.anypermission.AnyPermission
import per.goweii.anypermission.RequestListener
import java.io.File

/**
 * 应用安装页面
 *
 */
class ApkInstallActivity : AppCompatActivity() {
    
    companion object {
        private const val APK_PATH = "apk_path"
        
        @JvmStatic
        fun start(context: Context, apk: File) {
            val intent = Intent(context, ApkInstallActivity::class.java).apply {
                putExtra(APK_PATH, apk.path)
            }
            context.startActivity(intent)
        }
    }
    
    private lateinit var apkFile: File
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val apkPath = intent.getStringExtra(APK_PATH)
        if (TextUtils.isEmpty(apkPath)) {
            finish()
            return
        }
        apkFile = File(apkPath!!)
        if (!apkFile.exists()) {
            finish()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?, persistentState: PersistableBundle?) {
        super.onCreate(savedInstanceState, persistentState)
        val apkPath = intent.getStringExtra(APK_PATH)
        if (TextUtils.isEmpty(apkPath)) {
            finish()
            return
        }
        apkFile = File(apkPath!!)
        if (!apkFile.exists()) {
            finish()
        }
    }
    
    override fun onResume() {
        super.onResume()
        if (!apkFile.exists()) {
            finish()
            return
        }
        AnyPermission.with(this).install(apkFile).request(object : RequestListener {
                override fun onSuccess() {
                    LogUtils.d("ThemeUtils", "installApk")
                    ThemeUtils.setWillInstall()
                    if (!ThemeUtils.isDefLauncher(applicationContext)) {
                        ActivityStackManager.finishAll()
                        ThemeUtils.resetLauncher(applicationContext)
                        start(this@ApkInstallActivity, apkFile)
                    }
                }
                
                override fun onFailed() {
                    ThemeUtils.setNotInstall()
                    finish()
                }
            })
    }
}