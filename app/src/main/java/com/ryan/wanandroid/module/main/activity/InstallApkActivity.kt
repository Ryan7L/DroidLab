package com.ryan.wanandroid.module.main.activity

import android.content.Context
import android.content.Intent
import android.text.TextUtils
import android.view.LayoutInflater
import androidx.viewbinding.ViewBinding
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.utils.LogUtils
import com.ryan.wanandroid.common.WanApp
import com.ryan.wanandroid.utils.ThemeUtils
import per.goweii.anypermission.AnyPermission
import per.goweii.anypermission.RequestListener
import java.io.File

class InstallApkActivity : BaseActivity<BasePresenter<*>, ViewBinding>() {

    companion object {
        private const val APK_PATH = "apk_path"
        @JvmStatic
        fun start(context: Context, apk: File) {
            val intent = Intent(context, InstallApkActivity::class.java).apply {
                putExtra(APK_PATH, apk.path)
            }
            context.startActivity(intent)
        }
    }

    private lateinit var apkFile: File

    override fun initViewBinding(inflater: LayoutInflater): ViewBinding? = null

    override fun initPresenter(): BasePresenter<*>? = null

    override fun initView() {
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

    override fun loadData() {}

    override fun onResume() {
        super.onResume()
        if (!apkFile.exists()) {
            finish()
            return
        }
        AnyPermission.with(this)
            .install(apkFile)
            .request(object : RequestListener {
                override fun onSuccess() {
                    LogUtils.d("ThemeUtils", "installApk")
                    ThemeUtils.setWillInstall()
                    if (!ThemeUtils.isDefLauncher(applicationContext)) {
                        WanApp.finishAllActivity()
                        ThemeUtils.resetLauncher(applicationContext)
                        start(this@InstallApkActivity, apkFile)
                    }
                }

                override fun onFailed() {
                    ThemeUtils.setNotInstall()
                    finish()
                }
            })
    }
}