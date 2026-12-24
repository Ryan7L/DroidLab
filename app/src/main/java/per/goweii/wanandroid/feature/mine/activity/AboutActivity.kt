package per.goweii.wanandroid.feature.mine.activity

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.viewModels
import per.goweii.codex.encoder.CodeEncoder
import per.goweii.codex.processor.zxing.ZXingEncodeQRCodeProcessor
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.data.remote.dto.developer.AppVersionDto
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.permission.PermissionUtils
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.ui.dialog.LoadingDialog
import per.goweii.wanandroid.ui.dialog.TipDialog
import per.goweii.wanandroid.ui.dialog.UpdateDialog
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.AppInfoUtils
import per.goweii.wanandroid.databinding.ActivityAboutBinding
import per.goweii.wanandroid.feature.main.dialog.CardShareDialog
import per.goweii.wanandroid.feature.main.dialog.DownloadDialog
import per.goweii.wanandroid.feature.mine.viewmodel.AboutUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.AboutViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.UpdateCheckTrigger
import per.goweii.wanandroid.feature.mine.viewmodel.UpdateStatus
import per.goweii.wanandroid.core.config.UpdateUtils
import per.goweii.wanandroid.core.router.UrlOpenUtils

/**
 * 关于我们页面（Kotlin + MVVM + [per.goweii.wanandroid.data.repository.DeveloperConfigRepository]）。
 */
class AboutActivity :
    BaseBindingActivity<ActivityAboutBinding>(ActivityAboutBinding::inflate) {

    private val viewModel by viewModels<AboutViewModel> {
        viewModelFactory {
            AboutViewModel(
                developerConfigRepository = appContainer.developerConfigRepository,
                isNewerVersion = { code, name -> UpdateUtils.getInstance().isNewest(code, name) },
            )
        }
    }

    private var loadingDialog: LoadingDialog? = null

    override fun initView(savedInstanceState: Bundle?) {
        binding.tvVersionName.text = "${AppInfoUtils.getVersionName()}(${AppInfoUtils.getVersionCode()})"

        binding.llUpdate.setOnClickListener { viewModel.checkUpdate(UpdateCheckTrigger.NOTICE) }
        binding.llWeb.setOnClickListener {
            UrlOpenUtils.with("https://wanandroid.com")
                .title(binding.tvWeb.text.toString())
                .open(this)
        }
        binding.llAbout.setOnClickListener {
            UrlOpenUtils.with("https://wanandroid.com/about")
                .title(binding.tvAbout.text.toString())
                .open(this)
        }
        binding.llGithub.setOnClickListener {
            UrlOpenUtils.with("https://github.com/goweii/WanAndroid")
                .title(binding.tvGithub.text.toString())
                .open(this)
        }
        binding.llBeta.setOnClickListener {
            TipDialog.with(this)
                .title(getString(R.string.apply_for_a_closed_beta))
                .message(getString(R.string.apply_for_a_closed_beta_msg))
                .msgCenter(false)
                .yesText(getString(R.string.i_know))
                .singleYesBtn()
                .show()
        }
        binding.abc.rightView.setOnClickListener {
            viewModel.checkUpdate(UpdateCheckTrigger.SHARE)
        }

        viewModel.checkUpdate(UpdateCheckTrigger.REFRESH)
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            if (state.isChecking) {
                showLoadingDialog()
            } else {
                dismissLoadingDialog()
            }
            when (val status = state.updateStatus) {
                UpdateStatus.Idle -> Unit
                UpdateStatus.Latest -> {
                    binding.tvUpdate.setTextColor(themeColor(R.attr.colorTextTertiary))
                    binding.tvUpdate.setText(R.string.this_is_the_latest_version)
                }

                is UpdateStatus.StableAvailable -> {
                    binding.tvUpdate.setTextColor(themeColor(R.attr.colorTextBrand))
                    binding.tvUpdate.text =
                        getString(R.string.discover_the_new_version_tips, status.version.versionName)
                }

                is UpdateStatus.BetaAvailable -> {
                    binding.tvUpdate.setTextColor(themeColor(R.attr.colorEmphasis))
                    binding.tvUpdate.text =
                        getString(R.string.discover_the_closed_beta_version_tips, status.version.versionName)
                }
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is AboutUiEvent.ShowUpdateDialog -> showUpdateDialog(event.version, event.isBeta)
                is AboutUiEvent.ShowShareDialog -> showShareDialog(event.version)
                AboutUiEvent.ShowLatestToast -> ToastMaker.showShort(getString(R.string.this_is_the_latest_version))
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        binding.lav.randomBlink()
    }

    override fun onDestroy() {
        dismissLoadingDialog()
        super.onDestroy()
    }

    private fun showUpdateDialog(data: AppVersionDto, isBeta: Boolean) {
        val force = UpdateUtils.getInstance().shouldForceUpdate(
            data.forceUpdate,
            data.versionCode,
            data.versionName,
            data.lastForcedCode,
            data.lastForcedName,
        )
        UpdateDialog.with(this)
            .setTest(isBeta)
            .setUrl(data.downloadUrl)
            .setUrlBackup(data.backupUrl)
            .setVersionCode(data.versionCode)
            .setVersionName(data.versionName)
            .setForce(force)
            .setDescription(data.description)
            .setTime(data.releaseDate)
            .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                    download(url, urlBackup, isForce)
                }

                override fun onIgnore(versionName: String, versionCode: Int) {
                    if (isBeta) {
                        UpdateUtils.getInstance().ignoreBeta(versionName, versionCode)
                    } else {
                        UpdateUtils.getInstance().ignore(versionCode)
                    }
                }
            })
            .show()
    }

    private fun download(url: String, urlBackup: String, isForce: Boolean) {
        PermissionUtils.requestStorage(this, object : PermissionUtils.PermissionCallback {
            override fun onGranted() {
                DownloadDialog.with(this@AboutActivity, isForce, url, urlBackup, null)
            }

            override fun onDenied() = Unit
        })
    }

    @SuppressLint("DefaultLocale")
    private fun showShareDialog(data: AppVersionDto) {
        CardShareDialog.show(this, R.layout.layout_app_qrcode_share) { view ->
            val tvName = view.findViewById<TextView>(R.id.layout_app_qrcode_share_tv_name)
            val tvVersion = view.findViewById<TextView>(R.id.layout_app_qrcode_share_tv_version)
            val ivQrcode = view.findViewById<ImageView>(R.id.layout_app_qrcode_share_iv_qrcode)
            tvName.text = AppInfoUtils.getAppName()
            tvVersion.text = getString(R.string.app_version_name_code, data.versionName, data.versionCode)
            CodeEncoder(ZXingEncodeQRCodeProcessor()).encode(
                data.downloadUrl,
                { bitmap -> ivQrcode.setImageBitmap(bitmap) },
                { },
            )
        }
    }

    private fun showLoadingDialog() {
        if (loadingDialog == null) {
            loadingDialog = LoadingDialog.with(this)
        }
        loadingDialog?.show()
    }

    private fun dismissLoadingDialog() {
        loadingDialog?.clear()
        loadingDialog = null
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, AboutActivity::class.java))
        }
    }
}
