package per.goweii.wanandroid.feature.mine.activity

import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.config.SettingStore
import per.goweii.wanandroid.feature.mine.viewmodel.SettingViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.SettingUiEvent
import per.goweii.wanandroid.databinding.ActivitySettingBinding
import per.goweii.wanandroid.core.theme.recreate.RecreateAnimation
import per.goweii.wanandroid.core.ai.AiProvider
import per.goweii.wanandroid.app.Constant
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.web.policy.HostInterceptPolicy
import android.annotation.SuppressLint
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.isVisible
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.l10n.L10nManager
import per.goweii.wanandroid.core.theme.Skin
import per.goweii.wanandroid.core.theme.SkinManager
import per.goweii.wanandroid.core.theme.ThemeModeManager
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.ui.dialog.ListDialog
import per.goweii.wanandroid.ui.dialog.LoadingDialog
import per.goweii.wanandroid.ui.dialog.TipDialog
import android.widget.Toast

/**
 * 系统设置页（M3 视觉重构版：4 组圆角设置卡、MaterialSwitch 整行可点、Android 12+ Material You 动态取色开关与 5 套皮肤切换）。
 */
class SettingActivity :
    BaseBindingActivity<ActivitySettingBinding>(ActivitySettingBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private val viewModel by viewModels<SettingViewModel> {
        viewModelFactory { SettingViewModel(appContainer.authManager) }
    }

    private var initialShowQA: Boolean = false
    private var initialShowBanner: Boolean = false
    private var initialShowTop: Boolean = false
    private var initialUrlIntercept: Int = 0
    private var loadingDialog: LoadingDialog? = null
    private var suppressDynamicColorListener: Boolean = false

    override fun initView(savedInstanceState: Bundle?) {
        EdgeToEdgeUtils.applyContentInsets(binding.nsvSetting)

        val settingUtils = SettingStore.getInstance()

        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }

        updateLanguageUi()
        updateThemeModeUi()
        setupDynamicColorRow()
        updateSkinUi()
        binding.tvCurrVersion.text = "v${AppManager.versionName}"

        // 首页与阅读偏好开关（整行点击同步切换 MaterialSwitch）
        initialShowQA = settingUtils.isShowQA
        binding.scShowQa.isChecked = initialShowQA
        initialShowTop = settingUtils.isShowTop
        binding.scShowTop.isChecked = initialShowTop
        initialShowBanner = settingUtils.isShowBanner
        binding.scShowBanner.isChecked = initialShowBanner
        binding.scShowReadLaterNotification.isChecked = settingUtils.isShowReadLaterNotification

        initialUrlIntercept = settingUtils.urlInterceptType
        binding.tvInterceptHost.text = HostInterceptPolicy.getName(initialUrlIntercept)

        binding.scShowQa.setOnCheckedChangeListener { _, isChecked ->
            settingUtils.isShowQA = isChecked
        }
        binding.scShowTop.setOnCheckedChangeListener { _, isChecked ->
            settingUtils.isShowTop = isChecked
        }
        binding.scShowBanner.setOnCheckedChangeListener { _, isChecked ->
            settingUtils.isShowBanner = isChecked
        }
        binding.scShowReadLaterNotification.setOnCheckedChangeListener { _, isChecked ->
            settingUtils.isShowReadLaterNotification = isChecked
        }

        binding.llReadLaterNotification.setOnClickListener { binding.scShowReadLaterNotification.toggle() }
        binding.llShowQa.setOnClickListener { binding.scShowQa.toggle() }
        binding.llShowBanner.setOnClickListener { binding.scShowBanner.toggle() }
        binding.llShowTop.setOnClickListener { binding.scShowTop.toggle() }

        // 页面跳转与弹窗入口
        binding.llLanguage.setOnClickListener { LanguageActivity.start(this) }
        binding.llThemeMode.setOnClickListener { showThemeModeDialog() }
        binding.llSkin.setOnClickListener { showSkinDialog() }
        binding.rlInterceptHost.setOnClickListener { showInterceptHostDialog() }
        binding.rlInterceptHost.setOnLongClickListener {
            HostInterceptActivity.start(this)
            true
        }
        binding.llAi.setOnClickListener { AiSettingActivity.start(this) }
        binding.llCache.setOnClickListener {
            TipDialog.with(this)
                .message(R.string.are_you_sure_you_want_to_clear_your_cache)
                .onYes { viewModel.clearCache() }
                .show()
        }
        binding.llAbout.setOnClickListener { AboutAppActivity.start(this) }
        binding.llPrivacyPolicy.setOnClickListener {
            UrlOpener.with(Constant.PRIVACY_POLICY_URL).forceWeb().open(this)
        }
        binding.llLogout.setOnClickListener {
            TipDialog.with(this)
                .message(R.string.are_you_sure_you_want_to_log_out)
                .onYes { viewModel.logout() }
                .show()
        }

        viewModel.loadCacheSize()
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            binding.llLogout.isVisible = state.isLoggedIn
            if (state.cacheSize.isNotEmpty()) {
                binding.tvCache.text = state.cacheSize
            }
            if (state.isBusy) {
                showLoadingDialog()
            } else {
                dismissLoadingDialog()
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                SettingUiEvent.LogoutSuccess -> finish()
                SettingUiEvent.LogoutLocalOnly -> {
                    Toast.makeText(this, R.string.logout_local_only, Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateLanguageUi()
        updateThemeModeUi()
        updateSkinUi()
        updateAiUi()
    }

    override fun onDestroy() {
        dismissLoadingDialog()
        postSettingChangedEvent()
        super.onDestroy()
    }

    private fun setupDynamicColorRow() {
        val available = SkinManager.isDynamicColorAvailable()
        binding.dividerDynamicColor.isVisible = available
        binding.llDynamicColor.isVisible = available
        if (!available) {
            binding.llDynamicPalette.isVisible = false
            return
        }

        val enabled = SkinManager.isDynamicColorEnabled()
        suppressDynamicColorListener = true
        binding.scDynamicColor.isChecked = enabled
        suppressDynamicColorListener = false
        binding.llDynamicPalette.isVisible = enabled

        binding.llDynamicColor.setOnClickListener { binding.scDynamicColor.toggle() }
        binding.scDynamicColor.setOnCheckedChangeListener { _, isChecked ->
            if (suppressDynamicColorListener) return@setOnCheckedChangeListener
            if (SkinManager.isDynamicColorEnabled() == isChecked) return@setOnCheckedChangeListener
            SkinManager.setDynamicColorEnabled(isChecked)
            RecreateAnimation(this@SettingActivity) {
                SkinManager.recreateActivities()
            }.start()
        }
    }

    private fun updateLanguageUi() {
        val locale = L10nManager.getApplicationLocale()
        if (locale != null) {
            binding.tvLanguage.text = L10nManager.getDisplayName(locale)
        } else {
            binding.tvLanguage.setText(R.string.follow_the_system)
        }
    }

    private fun updateThemeModeUi() {
        val resId = when (SettingStore.getInstance().themeMode) {
            SettingStore.ThemeMode.FOLLOW_SYSTEM -> R.string.follow_the_system
            SettingStore.ThemeMode.LIGHT -> R.string.light_mode
            SettingStore.ThemeMode.DARK -> R.string.dark_mode
        }
        binding.tvThemeMode.setText(resId)
    }

    private fun updateSkinUi() {
        val dynamicEnabled = SkinManager.isDynamicColorEnabled()
        binding.llDynamicPalette.isVisible = dynamicEnabled
        if (dynamicEnabled) {
            binding.tvSkin.setText(R.string.setting_skin_follow_wallpaper)
        } else {
            binding.tvSkin.setText(SkinManager.current().labelRes)
        }
    }

    @SuppressLint("SetTextI18n")
    private fun updateAiUi() {
        val settingUtils = SettingStore.getInstance()
        if (settingUtils.isAiEnabled) {
            val aiProvider = AiProvider.getProvider(settingUtils.aiProvider)
            val aiModel = aiProvider.getModel(settingUtils.aiModel)
            binding.tvAi.text = "${aiModel.name} (${aiProvider.name})"
        } else {
            binding.tvAi.setText(R.string.disabled)
        }
    }

    private fun showThemeModeDialog() {
        val themeModes = SettingStore.ThemeMode.entries
        val names = themeModes.map { mode ->
            when (mode) {
                SettingStore.ThemeMode.FOLLOW_SYSTEM -> getString(R.string.follow_the_system)
                SettingStore.ThemeMode.LIGHT -> getString(R.string.light_mode)
                SettingStore.ThemeMode.DARK -> getString(R.string.dark_mode)
            }
        }
        val selectedMode = SettingStore.getInstance().themeMode
        val selectedPos = themeModes.indexOf(selectedMode)

        ListDialog.with(this)
            .cancelable(true)
            .title(getString(R.string.theme_mode))
            .datas(names)
            .currSelectPos(selectedPos)
            .onItemSelectedListener { _, pos ->
                if (selectedPos != pos) {
                    SettingStore.getInstance().themeMode = themeModes[pos]
                }
            }
            .onDismissListener(object : ListDialog.OnDismissListener {
                override fun onPreDismiss(data: String?, pos: Int) = Unit

                override fun onPostDismiss(data: String?, pos: Int) {
                    if (selectedMode == SettingStore.getInstance().themeMode) return
                    RecreateAnimation(this@SettingActivity) {
                        ThemeModeManager.applyMode(this@SettingActivity)
                    }.start()
                }
            })
            .show()
    }

    private fun showSkinDialog() {
        val skins = Skin.entries
        val names = skins.map { getString(it.labelRes) }
        val wasDynamicEnabled = SkinManager.isDynamicColorEnabled()
        val selectedSkin = SkinManager.current()
        val selectedPos = if (wasDynamicEnabled) -1 else skins.indexOf(selectedSkin)

        ListDialog.with(this)
            .cancelable(true)
            .title(getString(R.string.skin))
            .datas(names)
            .currSelectPos(selectedPos)
            .onItemSelectedListener { _, pos ->
                if (wasDynamicEnabled) {
                    SkinManager.setDynamicColorEnabled(false)
                }
                if (selectedSkin != skins[pos] || wasDynamicEnabled) {
                    SkinManager.select(skins[pos])
                }
            }
            .onDismissListener(object : ListDialog.OnDismissListener {
                override fun onPreDismiss(data: String?, pos: Int) = Unit

                override fun onPostDismiss(data: String?, pos: Int) {
                    val changed = selectedSkin != SkinManager.current() ||
                        wasDynamicEnabled != SkinManager.isDynamicColorEnabled()
                    if (!changed) return
                    RecreateAnimation(this@SettingActivity) {
                        SkinManager.recreateActivities()
                    }.start()
                }
            })
            .show()
    }

    private fun showInterceptHostDialog() {
        ListDialog.with(this)
            .cancelable(true)
            .title(getString(R.string.web_blocking))
            .datas(
                HostInterceptPolicy.getName(HostInterceptPolicy.TYPE_NOTHING),
                HostInterceptPolicy.getName(HostInterceptPolicy.TYPE_ONLY_WHITE),
                HostInterceptPolicy.getName(HostInterceptPolicy.TYPE_INTERCEPT_BLACK),
            )
            .currSelectPos(SettingStore.getInstance().urlInterceptType)
            .onItemSelectedListener { _, pos ->
                binding.tvInterceptHost.text = HostInterceptPolicy.getName(pos)
                SettingStore.getInstance().urlInterceptType = pos
            }
            .show()
    }

    private fun postSettingChangedEvent() {
        val settingUtils = SettingStore.getInstance()
        val showQaChanged = initialShowQA != settingUtils.isShowQA
        val showTopChanged = initialShowTop != settingUtils.isShowTop
        val showBannerChanged = initialShowBanner != settingUtils.isShowBanner
        if (showQaChanged || showTopChanged || showBannerChanged) {
            AppEventBus.tryPost(
                AppEvent.HomeSettingChanged(
                    showTopChanged = showTopChanged,
                    showBannerChanged = showBannerChanged,
                    showQaChanged = showQaChanged,
                ),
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
            context.startActivity(Intent(context, SettingActivity::class.java))
        }
    }
}
