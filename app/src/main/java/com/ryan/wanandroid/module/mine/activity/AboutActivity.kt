package com.ryan.wanandroid.module.mine.activity

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.permission.PermissionUtils
import com.ryan.droidlab.ui.dialog.TipDialog
import com.ryan.droidlab.ui.dialog.UpdateDialog
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.AppInfoUtils
import com.ryan.droidlab.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityAboutBinding
import com.ryan.wanandroid.module.main.dialog.CardShareDialog
import com.ryan.wanandroid.module.main.dialog.DownloadDialog
import com.ryan.wanandroid.module.main.model.UpdateBean
import com.ryan.wanandroid.module.mine.presenter.AboutPresenter
import com.ryan.wanandroid.module.mine.view.AboutView
import com.ryan.wanandroid.utils.UpdateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.widget.LogoAnimView
import per.goweii.actionbarex.common.ActionBarCommon
import per.goweii.anypermission.RuntimeRequester
import per.goweii.codex.encoder.CodeEncoder
import per.goweii.codex.processor.zxing.ZXingEncodeQRCodeProcessor

class AboutActivity : BaseActivity<AboutPresenter, ActivityAboutBinding>(), AboutView {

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

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityAboutBinding.inflate(inflater)

    override fun initPresenter() = AboutPresenter()

    override fun initView() {
        abc = binding.abc
        tv_update = binding.tvUpdate
        tv_version_name = binding.tvVersionName
        tv_web = binding.tvWeb
        tv_about = binding.tvAbout
        tv_github = binding.tvGithub
        lav = binding.lav

        binding.llUpdate.setOnClickListener(this)
        binding.llWeb.setOnClickListener(this)
        binding.llAbout.setOnClickListener(this)
        binding.llGithub.setOnClickListener(this)
        binding.llBeta.setOnClickListener(this)

        abc.setOnRightIconClickListener { presenter.update(UPDATE_TYPE_SHARE) }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            binding.root.setPadding(0, 0, 0, b)
            insets
        }
    }

    override fun loadData() {
        tv_version_name.text = "${AppInfoUtils.getVersionName()}(${AppInfoUtils.getVersionCode()})"
        presenter.update(UPDATE_TYPE_REFRESH)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        lav.randomBlink()
    }

    override fun onClick(v: View) {
        super.onClick(v)
    }

    override fun onClick2(v: View) {
        when (v.id) {
            R.id.ll_update -> presenter.update(UPDATE_TYPE_NOTICE)
            R.id.ll_web ->
                UrlOpenUtils.with("https://www.wanandroid.com")
                    .title(tv_web.text.toString())
                    .open(context)
            R.id.ll_about ->
                UrlOpenUtils.with("https://www.wanandroid.com/about")
                    .title(tv_about.text.toString())
                    .open(context)
            R.id.ll_github ->
                UrlOpenUtils.with("https://github.com/goweii/WanAndroid")
                    .title(tv_github.text.toString())
                    .open(context)
            R.id.ll_beta -> {
                val msg = getString(R.string.apply_for_a_closed_beta_msg)
                TipDialog.with(this)
                    .title(getString(R.string.apply_for_a_closed_beta))
                    .message(msg)
                    .msgCenter(false)
                    .yesText(getString(R.string.i_know))
                    .singleYesBtn()
                    .show()
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        mRuntimeRequester?.onActivityResult(requestCode)
    }

    override fun updateSuccess(code: Int, data: UpdateBean, updateType: Int) {
        if (UpdateUtils.getInstance().isNewest(data)) {
            tv_update.setTextColor(ResUtils.getThemeColor(context, R.attr.colorTextMain))
            tv_update.text = getString(R.string.discover_the_new_version_tips, data.version_name)
            when (updateType) {
                UPDATE_TYPE_NOTICE -> showUpdateDialog(data, false)
                UPDATE_TYPE_SHARE -> showShareDialog(data)
            }
        } else {
            when (updateType) {
                UPDATE_TYPE_REFRESH, UPDATE_TYPE_NOTICE -> presenter.betaUpdate(updateType)
                UPDATE_TYPE_SHARE -> showShareDialog(data)
            }
        }
    }

    override fun updateFailed(code: Int, msg: String, updateType: Int) {
        tv_update.setTextColor(ResUtils.getThemeColor(context, R.attr.colorTextThird))
        tv_update.text = getString(R.string.this_is_the_latest_version)
    }

    override fun betaUpdateSuccess(code: Int, data: UpdateBean, updateType: Int) {
        if (UpdateUtils.getInstance().isNewest(data)) {
            tv_update.setTextColor(ResUtils.getThemeColor(context, R.attr.colorTextAccent))
            tv_update.text = getString(R.string.discover_the_closed_beta_version_tips, data.version_name)
            if (updateType == UPDATE_TYPE_NOTICE) {
                showUpdateDialog(data, true)
            }
        } else {
            tv_update.setTextColor(ResUtils.getThemeColor(context, R.attr.colorTextThird))
            tv_update.text = getString(R.string.this_is_the_latest_version)
            if (updateType == UPDATE_TYPE_NOTICE) {
                ToastMaker.showShort(getString(R.string.this_is_the_latest_version))
            }
        }
    }

    override fun betaUpdateFailed(code: Int, msg: String, updateType: Int) {
        tv_update.setTextColor(ResUtils.getThemeColor(context, R.attr.colorTextThird))
        tv_update.text = getString(R.string.this_is_the_latest_version)
        if (updateType == UPDATE_TYPE_NOTICE) {
            ToastMaker.showShort(getString(R.string.this_is_the_latest_version))
        }
    }

    private fun showUpdateDialog(data: UpdateBean, isBeta: Boolean) {
        UpdateDialog.with(context)
            .setTest(isBeta)
            .setUrl(data.url)
            .setUrlBackup(data.url_backup)
            .setVersionCode(data.version_code)
            .setVersionName(data.version_name)
            .setForce(UpdateUtils.getInstance().shouldForceUpdate(data))
            .setDescription(data.desc)
            .setTime(data.time)
            .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                    download(url, urlBackup, isForce)
                }

                override fun onIgnore(versionName: String, versionCode: Int) {
                    if (isBeta) UpdateUtils.getInstance().ignoreBeta(versionName, versionCode)
                    else UpdateUtils.getInstance().ignore(versionCode)
                }
            })
            .show()
    }

    private fun download(url: String, urlBackup: String, isForce: Boolean) {
        mRuntimeRequester = PermissionUtils.request(
            object : per.goweii.anypermission.RequestListener {
                override fun onSuccess() {
                    DownloadDialog.with(activity, isForce, url, urlBackup, null)
                }
                override fun onFailed() {}
            },
            context,
            REQ_CODE_PERMISSION,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
    }

    @SuppressLint("DefaultLocale")
    private fun showShareDialog(data: UpdateBean) {
        CardShareDialog(this, R.layout.layout_app_qrcode_share) { view ->
            val tv_name = view.findViewById<TextView>(R.id.layout_app_qrcode_share_tv_name)
            val tv_version = view.findViewById<TextView>(R.id.layout_app_qrcode_share_tv_version)
            val iv_qrcode = view.findViewById<ImageView>(R.id.layout_app_qrcode_share_iv_qrcode)
            tv_name.text = AppInfoUtils.getAppName()
            tv_version.text = getString(R.string.app_version_name_code, data.version_name, data.version_code)
            CodeEncoder(ZXingEncodeQRCodeProcessor())
                .encode(
                    data.url,
                    { bitmap: Bitmap -> iv_qrcode.setImageBitmap(bitmap) },
                    { _: Exception -> }
                )
        }.show()
    }
}