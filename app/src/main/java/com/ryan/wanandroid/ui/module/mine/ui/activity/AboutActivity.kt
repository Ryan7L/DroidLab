package com.ryan.wanandroid.ui.module.mine.ui.activity

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.base.mvvm.vm.onLoading
import com.ryan.droidlab.core.base.mvvm.vm.onSuccess
import com.ryan.droidlab.core.permission.PermissionUtils
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.dialog.TipDialog
import com.ryan.droidlab.ui.dialog.UpdateDialog
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.AppInfoUtils
import com.ryan.droidlab.utils.LogUtils
import com.ryan.droidlab.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityAboutBinding
import com.ryan.wanandroid.model.model.AppUpdateModel
import com.ryan.wanandroid.ui.dialog.CardShareDialog
import com.ryan.wanandroid.ui.dialog.DownloadDialog
import com.ryan.wanandroid.ui.module.mine.vm.AboutViewModel
import com.ryan.wanandroid.utils.AppVersionUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.widget.LogoAnimView
import kotlinx.coroutines.CoroutineScope
import per.goweii.actionbarex.common.ActionBarCommon
import per.goweii.anypermission.RequestListener
import per.goweii.anypermission.RuntimeRequester
import per.goweii.codex.encoder.CodeEncoder
import per.goweii.codex.processor.zxing.ZXingEncodeQRCodeProcessor

/**
 * 关于页面
 *
 */
class AboutActivity : BaseMvvmActivity() {

    override val vb: ActivityAboutBinding by viewBinding(ActivityAboutBinding::inflate)
    override val vm: AboutViewModel by viewModels()

    companion object {
        private const val UPDATE_TYPE_REFRESH = 1
        private const val UPDATE_TYPE_NOTICE = 2
        private const val UPDATE_TYPE_SHARE = 3
        private const val REQ_CODE_PERMISSION = 1

        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, AboutActivity::class.java))
        }
    }

    private lateinit var abc: ActionBarCommon
    private lateinit var tv_update: TextView
    private lateinit var tv_version_name: TextView
    private lateinit var tv_web: TextView
    private lateinit var tv_about: TextView
    private lateinit var tv_github: TextView
    private lateinit var lav: LogoAnimView

    private var mRuntimeRequester: RuntimeRequester? = null


    override fun initViews() {
        abc = vb.abc
        tv_update = vb.tvUpdate
        tv_version_name = vb.tvVersionName
        tv_web = vb.tvWeb
        tv_about = vb.tvAbout
        tv_github = vb.tvGithub
        lav = vb.lav

        vb.llUpdate.setOnClickListener(this)
        vb.llWeb.setOnClickListener(this)
        vb.llAbout.setOnClickListener(this)
        vb.llGithub.setOnClickListener(this)
        vb.llBeta.setOnClickListener(this)

        abc.setOnRightIconClickListener { vm.update(UPDATE_TYPE_SHARE) }

        ViewCompat.setOnApplyWindowInsetsListener(vb.root) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            vb.root.setPadding(0, 0, 0, b)
            insets
        }
    }

    override fun loadData() {
        tv_version_name.text = "${AppInfoUtils.getVersionName()}(${AppInfoUtils.getVersionCode()})"
        vm.update(UPDATE_TYPE_REFRESH)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        lav.randomBlink()
    }

    override fun onSingleClick(v: View?) {
        when (v?.id) {
            R.id.ll_update -> vm.update(UPDATE_TYPE_NOTICE)
            R.id.ll_web -> UrlOpenUtils.Companion.with("https://www.wanandroid.com")
                .title(tv_web.text.toString()).open(this)

            R.id.ll_about -> UrlOpenUtils.Companion.with("https://www.wanandroid.com/about")
                .title(tv_about.text.toString()).open(this)

            R.id.ll_github -> UrlOpenUtils.Companion.with("https://github.com/goweii/WanAndroid")
                .title(tv_github.text.toString()).open(this)

            R.id.ll_beta -> {
                val msg = getString(R.string.apply_for_a_closed_beta_msg)
                TipDialog.with(this).title(getString(R.string.apply_for_a_closed_beta)).message(msg)
                    .msgCenter(false).yesText(getString(R.string.i_know)).singleYesBtn().show()
            }
        }
    }


    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        mRuntimeRequester?.onActivityResult(requestCode)
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.appVersionEvent.collectIn(scope) {

//            it.onSuccess { data->
//                dismissLoadingBar()
//                data.result.onSuccess { d->
//                    updateSuccess(d,data.updateType)
//                }.onFailure {
//                    updateFailed()
//                }
//            }.onLoading {
//                showLoadingBar()
//            }
//
//        }
//        vm.batesVersionEvent.collectIn(scope) {
//
//            it.onSuccess { data->
//                dismissLoadingBar()
//                data.result.onSuccess { d->
//                    betaUpdateSuccess(d,data.updateType)
//                }.onFailure {
//                    betaUpdateFailed(data.updateType)
//                }
//            }.onLoading {
//                showLoadingBar()
//            }
        }
    }

    private fun updateSuccess(data: AppUpdateModel, updateType: Int) {
        LogUtils.i("AboutActivity", "updateSuccess")
        if (AppVersionUtils.isNewest(data)) {
            tv_update.setTextColor(ResUtils.getThemeColor(this, R.attr.colorTextMain))
            tv_update.text = getString(R.string.discover_the_new_version_tips, data.versionName)
            when (updateType) {
                UPDATE_TYPE_NOTICE -> showUpdateDialog(data, false)
                UPDATE_TYPE_SHARE -> showShareDialog(data)
            }
        } else {
            when (updateType) {
                UPDATE_TYPE_REFRESH, UPDATE_TYPE_NOTICE -> vm.betaUpdate(updateType)
                UPDATE_TYPE_SHARE -> showShareDialog(data)
            }
        }
    }

    private fun updateFailed() {
        LogUtils.i("AboutActivity", "updateFailed")
        tv_update.setTextColor(ResUtils.getThemeColor(this, R.attr.colorTextThird))
        tv_update.text = getString(R.string.this_is_the_latest_version)
    }

    private fun betaUpdateSuccess(data: AppUpdateModel, updateType: Int) {
        LogUtils.i("AboutActivity", "betaUpdateSuccess")
        if (AppVersionUtils.isNewest(data)) {
            tv_update.setTextColor(ResUtils.getThemeColor(this, R.attr.colorTextAccent))
            tv_update.text =
                getString(R.string.discover_the_closed_beta_version_tips, data.versionName)
            if (updateType == UPDATE_TYPE_NOTICE) {
                showUpdateDialog(data, true)
            }
        } else {
            tv_update.setTextColor(ResUtils.getThemeColor(this, R.attr.colorTextThird))
            tv_update.text = getString(R.string.this_is_the_latest_version)
            if (updateType == UPDATE_TYPE_NOTICE) {
                ToastMaker.showShort(getString(R.string.this_is_the_latest_version))
            }
        }
    }

    private fun betaUpdateFailed(updateType: Int) {
        LogUtils.i("AboutActivity", "betaUpdateFailed")
        tv_update.setTextColor(ResUtils.getThemeColor(this, R.attr.colorTextThird))
        tv_update.text = getString(R.string.this_is_the_latest_version)
        if (updateType == UPDATE_TYPE_NOTICE) {
            ToastMaker.showShort(getString(R.string.this_is_the_latest_version))
        }
    }

    private fun showUpdateDialog(data: AppUpdateModel, isBeta: Boolean) {
        UpdateDialog.with(this).setTest(isBeta).setUrl(data.url).setUrlBackup(data.urlBackup)
            .setVersionCode(data.versionCode).setVersionName(data.versionName)
            .setForce(AppVersionUtils.shouldForceUpdate(data)).setDescription(data.description)
            .setTime(data.publishTime).setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                    download(url, urlBackup, isForce)
                }

                override fun onIgnore(versionName: String, versionCode: Int) {
                    if (isBeta) AppVersionUtils.ignoreBeta(versionName, versionCode)
                    else AppVersionUtils.ignore(versionCode)
                }
            }).show()
    }

    private fun download(url: String, urlBackup: String, isForce: Boolean) {
        mRuntimeRequester = PermissionUtils.request(
            object : RequestListener {
                override fun onSuccess() {
                    DownloadDialog.with(this@AboutActivity, isForce, url, urlBackup, null)
                }

                override fun onFailed() {}
            },
            this,
            REQ_CODE_PERMISSION,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
    }

    @SuppressLint("DefaultLocale")
    private fun showShareDialog(data: AppUpdateModel) {
        CardShareDialog(this, R.layout.layout_app_qrcode_share) { view ->
            val tv_name = view.findViewById<TextView>(R.id.layout_app_qrcode_share_tv_name)
            val tv_version = view.findViewById<TextView>(R.id.layout_app_qrcode_share_tv_version)
            val iv_qrcode = view.findViewById<ImageView>(R.id.layout_app_qrcode_share_iv_qrcode)
            tv_name.text = AppInfoUtils.getAppName()
            tv_version.text =
                getString(R.string.app_version_name_code, data.versionName, data.versionCode)
            CodeEncoder(ZXingEncodeQRCodeProcessor()).encode(
                data.url,
                { bitmap: Bitmap -> iv_qrcode.setImageBitmap(bitmap) },
                { _: Exception -> })
        }.show()
    }
}