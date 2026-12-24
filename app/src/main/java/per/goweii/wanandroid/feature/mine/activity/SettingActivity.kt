package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.isVisible
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.web.policy.HostInterceptUtils
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Constant
import per.goweii.wanandroid.core.ai.AiProvider
import per.goweii.wanandroid.core.l10n.L10nManager
import per.goweii.wanandroid.core.theme.recreate.RecreateAnimation
import per.goweii.wanandroid.core.theme.Skin
import per.goweii.wanandroid.core.theme.SkinManager
import per.goweii.wanandroid.core.theme.ThemeModeManager
import per.goweii.wanandroid.ui.dialog.ListDialog
import per.goweii.wanandroid.ui.dialog.LoadingDialog
import per.goweii.wanandroid.ui.dialog.TipDialog
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.ActivitySettingBinding
import per.goweii.wanandroid.feature.mine.viewmodel.SettingUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.SettingViewModel
import per.goweii.wanandroid.core.config.SettingUtils
import per.goweii.wanandroid.core.router.UrlOpenUtils

/**
 * 系统设置页（Kotlin + MVVM + [per.goweii.wanandroid.core.auth.AuthManager.logout]）。
 */
class SettingActivity :
    BaseBindingActivity<ActivitySettingBinding>(ActivitySettingBinding::inflate) {

    private val viewModel by viewModels<SettingViewModel> {
        viewModelFactory { SettingViewModel(appContainer.authManager) }
    }

    private var initialShowQA: Boolean = false
    private var initialShowBanner: Boolean = false
    private var initialShowTop: Boolean = false
    private var initialUrlIntercept: Int = 0
    private var loadingDialog: LoadingDialog? = null

    override fun initView(savedInstanceState: Bundle?) {
        val settingUtils = SettingUtils.getInstance()
        updateLanguageUi()
        updateThemeModeUi()
        updateSkinUi()

        initialShowQA = settingUtils.isShowQA
        binding.scShowQa.isChecked = initialShowQA
        initialShowTop = settingUtils.isShowTop
        binding.scShowTop.isChecked = initialShowTop
        initialShowBanner = settingUtils.isShowBanner
        binding.scShowBanner.isChecked = initialShowBanner
        binding.scShowReadLaterNotification.isChecked = settingUtils.isShowReadLaterNotification
        initialUrlIntercept = settingUtils.urlInterceptType
        binding.tvInterceptHost.text = HostInterceptUtils.getName(initialUrlIntercept)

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

        binding.llLanguage.setOnClickListener { LanguageActivity.start(this) }
        binding.llThemeMode.setOnClickListener { showThemeModeDialog() }
        binding.llSkin.setOnClickListener { showSkinDialog() }
        binding.rlInterceptHost.setOnClickListener { showInterceptHostDialog() }
        binding.rlInterceptHost.setOnLongClickListener {
            HostInterruptActivity.start(this)
            true
        }
        binding.llAi.setOnClickListener { AiSettingActivity.start(this) }
        binding.llCache.setOnClickListener {
            TipDialog.with(this)
                .message(R.string.are_you_sure_you_want_to_clear_your_cache)
                .onYes { viewModel.clearCache() }
                .show()
        }
        binding.llAbout.setOnClickListener { AboutActivity.start(this) }
        binding.llPrivacyPolicy.setOnClickListener {
            UrlOpenUtils.with(Constant.PRIVACY_POLICY_URL).open(this)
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
                is SettingUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val settingUtils = SettingUtils.getInstance()
        if (settingUtils.isAiEnabled) {
            val aiProvider = AiProvider.getProvider(settingUtils.aiProvider)
            val aiModel = aiProvider.getModel(settingUtils.aiModel)
            binding.tvAi.text = "${aiModel.name} (${aiProvider.name})"
        } else {
            binding.tvAi.setText(R.string.disabled)
        }
    }

    override fun onDestroy() {
        dismissLoadingDialog()
        postSettingChangedEvent()
        super.onDestroy()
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
        val resId = when (SettingUtils.getInstance().themeMode) {
            SettingUtils.ThemeMode.FOLLOW_SYSTEM -> R.string.follow_the_system
            SettingUtils.ThemeMode.LIGHT -> R.string.light_mode
            SettingUtils.ThemeMode.DARK -> R.string.dark_mode
        }
        binding.tvThemeMode.setText(resId)
    }

    private fun updateSkinUi() {
        binding.tvSkin.setText(SkinManager.current().labelRes)
    }

    private fun showThemeModeDialog() {
        val themeModes = SettingUtils.ThemeMode.entries
        val names = themeModes.map { mode ->
            when (mode) {
                SettingUtils.ThemeMode.FOLLOW_SYSTEM -> getString(R.string.follow_the_system)
                SettingUtils.ThemeMode.LIGHT -> getString(R.string.light_mode)
                SettingUtils.ThemeMode.DARK -> getString(R.string.dark_mode)
            }
        }
        val selectedMode = SettingUtils.getInstance().themeMode
        val selectedPos = themeModes.indexOf(selectedMode)

        ListDialog.with(this)
            .cancelable(true)
            .title(getString(R.string.theme_mode))
            .datas(names)
            .currSelectPos(selectedPos)
            .onItemSelectedListener { _, pos ->
                if (selectedPos != pos) {
                    SettingUtils.getInstance().themeMode = themeModes[pos]
                }
            }
            .onDismissListener(object : ListDialog.OnDismissListener {
                override fun onPreDismiss(data: String?, pos: Int) = Unit

                override fun onPostDismiss(data: String?, pos: Int) {
                    if (selectedMode == SettingUtils.getInstance().themeMode) return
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
        val selectedSkin = SkinManager.current()
        val selectedPos = skins.indexOf(selectedSkin)

        ListDialog.with(this)
            .cancelable(true)
            .title(getString(R.string.skin))
            .datas(names)
            .currSelectPos(selectedPos)
            .onItemSelectedListener { _, pos ->
                if (selectedPos != pos) {
                    SkinManager.select(skins[pos])
                }
            }
            .onDismissListener(object : ListDialog.OnDismissListener {
                override fun onPreDismiss(data: String?, pos: Int) = Unit

                override fun onPostDismiss(data: String?, pos: Int) {
                    if (selectedSkin == SkinManager.current()) return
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
                HostInterceptUtils.getName(HostInterceptUtils.TYPE_NOTHING),
                HostInterceptUtils.getName(HostInterceptUtils.TYPE_ONLY_WHITE),
                HostInterceptUtils.getName(HostInterceptUtils.TYPE_INTERCEPT_BLACK),
            )
            .currSelectPos(SettingUtils.getInstance().urlInterceptType)
            .onItemSelectedListener { _, pos ->
                binding.tvInterceptHost.text = HostInterceptUtils.getName(pos)
                SettingUtils.getInstance().urlInterceptType = pos
            }
            .show()
    }

    private fun postSettingChangedEvent() {
        val settingUtils = SettingUtils.getInstance()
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
