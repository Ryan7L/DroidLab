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
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Constant
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.config.UpdateStore
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.permission.PermissionHelper
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.data.remote.dto.developer.AppVersionDto
import per.goweii.wanandroid.databinding.ActivityAboutAppBinding
import per.goweii.wanandroid.feature.main.dialog.CardShareDialog
import per.goweii.wanandroid.feature.main.dialog.DownloadDialog
import per.goweii.wanandroid.feature.mine.viewmodel.AboutAppUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.AboutAppViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.UpdateCheckTrigger
import per.goweii.wanandroid.feature.mine.viewmodel.UpdateStatus
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.dialog.LoadingDialog
import per.goweii.wanandroid.ui.dialog.TipDialog
import per.goweii.wanandroid.ui.dialog.UpdateDialog
import per.goweii.wanandroid.ui.toast.ToastMaker

/**
 * 关于软件页面（M3 设计对齐版：品牌 Hero 卡 + 开发者信息直达 AboutAuthorActivity + 开源许可 + 检查更新 + 隐私政策 + 眨眼 Logo 与二维码分享）。
 */
class AboutAppActivity :
    BaseBindingActivity<ActivityAboutAppBinding>(ActivityAboutAppBinding::inflate) {
    
    override val applyDefaultBottomSystemBarInset: Boolean = false
    
    private val viewModel by viewModels<AboutAppViewModel> {
        viewModelFactory {
            AboutAppViewModel(
                developerConfigRepository = appContainer.developerConfigRepository,
                isNewerVersion = { code, name -> UpdateStore.getInstance().isNewest(code, name) },
            )
        }
    }
    
    private var loadingDialog: LoadingDialog? = null
    
    @SuppressLint("SetTextI18n")
    override fun initView(savedInstanceState: Bundle?) {
        EdgeToEdgeUtils.applyContentInsets(binding.nsv)
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.btnShare.setOnClickListener { viewModel.checkUpdate(UpdateCheckTrigger.SHARE) }
        
        binding.tvAppName.text = AppManager.appName
        binding.tvVersionName.text = getString(
            R.string.about_version_badge_fmt,
            AppManager.versionName,
        )
        
        binding.llDeveloper.setOnClickListener { AboutAuthorActivity.start(this) }
        binding.llGithub.setOnClickListener {
            UrlOpener.with("https://github.com/goweii/WanAndroid")
                .title(binding.tvGithub.text.toString())
                .forceWeb()
                .open(this)
        }
        binding.llWeb.setOnClickListener {
            UrlOpener.with("https://wanandroid.com")
                .title(binding.tvWeb.text.toString())
                .forceWeb()
                .open(this)
        }
        binding.llLicense.setOnClickListener { OpenSourceActivity.start(this) }
        
        binding.llUpdate.setOnClickListener { viewModel.checkUpdate(UpdateCheckTrigger.NOTICE) }
        binding.llBeta.setOnClickListener {
            TipDialog.with(this)
                .title(getString(R.string.apply_for_a_closed_beta))
                .message(getString(R.string.apply_for_a_closed_beta_msg))
                .msgCenter(false)
                .yesText(getString(R.string.i_know))
                .singleYesBtn()
                .show()
        }
        binding.llPrivacy.setOnClickListener {
            UrlOpener.with(Constant.PRIVACY_POLICY_URL)
                .title(binding.tvPrivacy.text.toString())
                .forceWeb()
                .open(this)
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
                UpdateStatus.Failed -> {
                    binding.tvUpdate.setTextColor(themeColor(androidx.appcompat.R.attr.colorError))
                    binding.tvUpdate.setText(R.string.update_check_failed)
                }
                
                UpdateStatus.Latest -> {
                    binding.tvUpdate.setTextColor(
                        themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant),
                    )
                    binding.tvUpdate.setText(R.string.this_is_the_latest_version)
                }
                
                is UpdateStatus.StableAvailable -> {
                    binding.tvUpdate.setTextColor(
                        themeColor(androidx.appcompat.R.attr.colorPrimary),
                    )
                    binding.tvUpdate.text =
                        getString(
                            R.string.discover_the_new_version_tips,
                            status.version.versionName
                        )
                }
                
                is UpdateStatus.BetaAvailable -> {
                    binding.tvUpdate.setTextColor(
                        themeColor(com.google.android.material.R.attr.colorTertiary),
                    )
                    binding.tvUpdate.text =
                        getString(
                            R.string.discover_the_closed_beta_version_tips,
                            status.version.versionName
                        )
                }
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is AboutAppUiEvent.ShowUpdateDialog -> showUpdateDialog(event.version, event.isBeta)
                is AboutAppUiEvent.ShowShareDialog -> showShareDialog(event.version)
                AboutAppUiEvent.ShowLatestToast -> ToastMaker.showShort(getString(R.string.this_is_the_latest_version))
                is AboutAppUiEvent.Error -> ToastMaker.showShort(event.message.ifBlank { getString(R.string.update_check_failed) })
            }
        }
    }
    
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            binding.lav.randomBlink()
        }
    }
    
    override fun onDestroy() {
        dismissLoadingDialog()
        super.onDestroy()
    }
    
    private fun showUpdateDialog(data: AppVersionDto, isBeta: Boolean) {
        val force = UpdateStore.getInstance().shouldForceUpdate(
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
                        UpdateStore.getInstance().ignoreBeta(versionName, versionCode)
                    } else {
                        UpdateStore.getInstance().ignore(versionCode)
                    }
                }
            })
            .show()
    }
    
    private fun download(url: String, urlBackup: String, isForce: Boolean) {
        PermissionHelper.requestStorage(this, object : PermissionHelper.PermissionCallback {
            override fun onGranted() {
                DownloadDialog.with(this@AboutAppActivity, isForce, url, urlBackup, null)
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
            tvName.text = AppManager.appName
            tvVersion.text =
                getString(R.string.app_version_name_code, data.versionName, data.versionCode)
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
            context.startActivity(Intent(context, AboutAppActivity::class.java))
        }
    }
}
